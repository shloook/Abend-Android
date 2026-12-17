export interface Env {
  GEMINI_API_KEY?: string;
  GEMINI_MODEL?: string;
  APP_HEADER_PREFIX?: string;
  RATE_LIMIT_MAX_PER_MINUTE?: string;
}

type ExamModule = "WRITING_TASK_1" | "WRITING_TASK_2" | "SPEAKING";

interface GradeRequestBody {
  module: ExamModule;
  prompt: string;
  response: string;
  word_count?: number;
  duration_seconds?: number;
}

interface CriterionScore {
  score: number;
  feedback: string;
}

interface SentenceUpgrade {
  original: string;
  upgraded_band_8: string;
  reason: string;
}

export interface GradeResponseBody {
  overall_band: number;
  criteria: {
    task_response: CriterionScore;
    coherence_cohesion: CriterionScore;
    lexical_resource: CriterionScore;
    grammar_accuracy: CriterionScore;
  };
  top_3_weaknesses: [string, string, string];
  sentence_upgrades: SentenceUpgrade[];
  examiner_summary: string;
}

const RATE_WINDOW_MS = 60_000;
const ipRequests = new Map<string, number[]>();

const GRADE_RESPONSE_JSON_SCHEMA = {
  type: "object",
  additionalProperties: false,
  required: [
    "overall_band",
    "criteria",
    "top_3_weaknesses",
    "sentence_upgrades",
    "examiner_summary"
  ],
  properties: {
    overall_band: {
      type: "number",
      description: "Overall IELTS band score between 0.0 and 9.0 in 0.5 increments."
    },
    criteria: {
      type: "object",
      additionalProperties: false,
      required: [
        "task_response",
        "coherence_cohesion",
        "lexical_resource",
        "grammar_accuracy"
      ],
      properties: {
        task_response: {
          type: "object",
          additionalProperties: false,
          required: ["score", "feedback"],
          properties: {
            score: { type: "number" },
            feedback: { type: "string" }
          }
        },
        coherence_cohesion: {
          type: "object",
          additionalProperties: false,
          required: ["score", "feedback"],
          properties: {
            score: { type: "number" },
            feedback: { type: "string" }
          }
        },
        lexical_resource: {
          type: "object",
          additionalProperties: false,
          required: ["score", "feedback"],
          properties: {
            score: { type: "number" },
            feedback: { type: "string" }
          }
        },
        grammar_accuracy: {
          type: "object",
          additionalProperties: false,
          required: ["score", "feedback"],
          properties: {
            score: { type: "number" },
            feedback: { type: "string" }
          }
        }
      }
    },
    top_3_weaknesses: {
      type: "array",
      minItems: 3,
      maxItems: 3,
      items: { type: "string" }
    },
    sentence_upgrades: {
      type: "array",
      minItems: 2,
      maxItems: 5,
      items: {
        type: "object",
        additionalProperties: false,
        required: ["original", "upgraded_band_8", "reason"],
        properties: {
          original: { type: "string" },
          upgraded_band_8: { type: "string" },
          reason: { type: "string" }
        }
      }
    },
    examiner_summary: {
      type: "string"
    }
  }
};

function jsonResponse(payload: unknown, status = 200): Response {
  return new Response(JSON.stringify(payload), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store"
    }
  });
}

function roundToHalfBand(value: unknown): number {
  const numeric = typeof value === "number" && Number.isFinite(value) ? value : 5.0;
  const clamped = Math.min(9.0, Math.max(0.0, numeric));
  return Math.round(clamped * 2) / 2;
}

function checkRateLimit(clientKey: string, maxPerMinute: number): { allowed: boolean; retryAfterSec: number } {
  const now = Date.now();
  const cutoff = now - RATE_WINDOW_MS;
  const recent = (ipRequests.get(clientKey) ?? []).filter((ts) => ts > cutoff);

  if (recent.length >= maxPerMinute) {
    const oldest = recent[0] ?? now;
    const retryAfterSec = Math.max(1, Math.ceil((oldest + RATE_WINDOW_MS - now) / 1000));
    ipRequests.set(clientKey, recent);
    return { allowed: false, retryAfterSec };
  }

  recent.push(now);
  ipRequests.set(clientKey, recent);

  if (ipRequests.size > 500) {
    for (const [key, timestamps] of ipRequests.entries()) {
      if (timestamps.every((ts) => ts <= cutoff)) {
        ipRequests.delete(key);
      }
    }
  }

  return { allowed: true, retryAfterSec: 0 };
}

function buildExaminerPrompt(body: GradeRequestBody): string {
  const moduleGuidance =
    body.module === "WRITING_TASK_1"
      ? "IELTS Academic Writing Task 1 (150-word minimum). Evaluate task_response as Task Achievement (overview clarity, accurate data comparisons, no unsupported speculation)."
      : body.module === "WRITING_TASK_2"
        ? "IELTS Academic Writing Task 2 (250-word minimum). Evaluate task_response as Task Response (clear position, fully developed arguments, relevant examples)."
        : "IELTS Speaking (Parts 1, 2 Cue Card, and 3 combined transcript). Evaluate task_response as Fluency & Coherence / Pronunciation clarity inferred from spoken phrasing, fillers, and natural discourse markers.";

  const wordInfo = typeof body.word_count === "number" ? `Word count: ${body.word_count}.` : "";
  const durationInfo = typeof body.duration_seconds === "number" ? `Duration: ${body.duration_seconds}s.` : "";

  return [
    "You are a strict, calibrated senior IELTS examiner.",
    moduleGuidance,
    "Score fairly using official 0.0 to 9.0 IELTS band descriptors in 0.5 increments. Avoid inflating weak or under-length answers.",
    "Give concise, concrete 2-sentence feedback per criterion, exactly 3 actionable top weaknesses, and 2 to 4 concrete sentence-by-sentence upgrades quoting directly from the candidate's response.",
    wordInfo,
    durationInfo,
    "",
    "PROMPT:",
    body.prompt.trim(),
    "",
    "CANDIDATE RESPONSE:",
    body.response.trim()
  ]
    .filter((line) => line !== "")
    .join("\n");
}

function normalizeGradeResponse(raw: unknown): GradeResponseBody {
  const obj = (raw ?? {}) as Record<string, unknown>;
  const rawCriteria = (obj.criteria ?? {}) as Record<string, unknown>;

  const normalizeCriterion = (key: string): CriterionScore => {
    const item = (rawCriteria[key] ?? {}) as Record<string, unknown>;
    const feedback = typeof item.feedback === "string" && item.feedback.trim().length > 0
      ? item.feedback.trim()
      : "No detailed criterion feedback returned.";
    return {
      score: roundToHalfBand(item.score),
      feedback
    };
  };

  const taskResponse = normalizeCriterion("task_response");
  const coherence = normalizeCriterion("coherence_cohesion");
  const lexical = normalizeCriterion("lexical_resource");
  const grammar = normalizeCriterion("grammar_accuracy");

  const avgBand = roundToHalfBand(
    (taskResponse.score + coherence.score + lexical.score + grammar.score) / 4
  );

  const rawWeaknesses = Array.isArray(obj.top_3_weaknesses)
    ? obj.top_3_weaknesses.filter((w): w is string => typeof w === "string" && w.trim().length > 0).map((w) => w.trim())
    : [];
  while (rawWeaknesses.length < 3) {
    rawWeaknesses.push("Expand task development with more precise academic vocabulary and complex clauses.");
  }

  const rawUpgrades = Array.isArray(obj.sentence_upgrades)
    ? obj.sentence_upgrades
        .map((u) => u as Record<string, unknown>)
        .filter(
          (u) =>
            typeof u?.original === "string" &&
            u.original.trim().length > 0 &&
            typeof u?.upgraded_band_8 === "string" &&
            u.upgraded_band_8.trim().length > 0
        )
        .slice(0, 5)
        .map((u) => ({
          original: (u.original as string).trim(),
          upgraded_band_8: (u.upgraded_band_8 as string).trim(),
          reason:
            typeof u.reason === "string" && u.reason.trim().length > 0
              ? u.reason.trim()
              : "Improves lexical precision and grammatical range."
        }))
    : [];

  const summary =
    typeof obj.examiner_summary === "string" && obj.examiner_summary.trim().length > 0
      ? obj.examiner_summary.trim()
      : "Focus on stronger topic sentences and higher-precision academic collocations on your next attempt.";

  return {
    overall_band: typeof obj.overall_band === "number" ? roundToHalfBand(obj.overall_band) : avgBand,
    criteria: {
      task_response: taskResponse,
      coherence_cohesion: coherence,
      lexical_resource: lexical,
      grammar_accuracy: grammar
    },
    top_3_weaknesses: [rawWeaknesses[0], rawWeaknesses[1], rawWeaknesses[2]],
    sentence_upgrades: rawUpgrades,
    examiner_summary: summary
  };
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url);

    if (request.method === "GET" && url.pathname === "/health") {
      return jsonResponse({
        ok: true,
        service: "bandpilot-grading-worker",
        model: env.GEMINI_MODEL || "gemini-3.5-flash-lite"
      });
    }

    if (url.pathname !== "/api/grade") {
      return jsonResponse({ error: "Not found" }, 404);
    }

    if (request.method !== "POST") {
      return jsonResponse({ error: "Method not allowed" }, 405);
    }

    const expectedPrefix = env.APP_HEADER_PREFIX || "bandpilot-android/";
    const appHeader = request.headers.get("X-BandPilot-App") || "";
    if (!appHeader.startsWith(expectedPrefix)) {
      return jsonResponse({ error: "Missing or invalid X-BandPilot-App header" }, 401);
    }

    const clientIp =
      request.headers.get("CF-Connecting-IP") ||
      request.headers.get("X-Forwarded-For")?.split(",")[0]?.trim() ||
      "local-dev";
    const maxPerMinute = Math.max(1, Number.parseInt(env.RATE_LIMIT_MAX_PER_MINUTE || "15", 10) || 15);
    const rate = checkRateLimit(clientIp, maxPerMinute);
    if (!rate.allowed) {
      return new Response(JSON.stringify({ error: "Rate limit exceeded. Please wait before grading again." }), {
        status: 429,
        headers: {
          "Content-Type": "application/json; charset=utf-8",
          "Retry-After": String(rate.retryAfterSec)
        }
      });
    }

    let body: GradeRequestBody;
    try {
      body = (await request.json()) as GradeRequestBody;
    } catch {
      return jsonResponse({ error: "Invalid JSON payload" }, 400);
    }

    if (
      body.module !== "WRITING_TASK_1" &&
      body.module !== "WRITING_TASK_2" &&
      body.module !== "SPEAKING"
    ) {
      return jsonResponse({ error: "Invalid module. Expected WRITING_TASK_1, WRITING_TASK_2, or SPEAKING." }, 400);
    }

    if (typeof body.prompt !== "string" || body.prompt.trim().length < 10) {
      return jsonResponse({ error: "Prompt text is required." }, 400);
    }

    if (typeof body.response !== "string" || body.response.trim().length < 15) {
      return jsonResponse({ error: "Response is too short to grade reliably (minimum 15 characters)." }, 400);
    }

    if (body.response.length > 12_000) {
      return jsonResponse({ error: "Response exceeds 12,000 character limit." }, 400);
    }

    if (!env.GEMINI_API_KEY) {
      return jsonResponse(
        { error: "GEMINI_API_KEY secret is not configured on the worker." },
        503
      );
    }

    const model = env.GEMINI_MODEL || "gemini-3.5-flash-lite";
    const geminiUrl = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(
      model
    )}:generateContent`;

    const geminiPayload = {
      contents: [
        {
          role: "user",
          parts: [{ text: buildExaminerPrompt(body) }]
        }
      ],
      generationConfig: {
        temperature: 0.2,
        responseMimeType: "application/json",
        responseJsonSchema: GRADE_RESPONSE_JSON_SCHEMA
      }
    };

    const geminiRes = await fetch(geminiUrl, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "x-goog-api-key": env.GEMINI_API_KEY
      },
      body: JSON.stringify(geminiPayload)
    });

    if (!geminiRes.ok) {
      const errText = await geminiRes.text().catch(() => "");
      return jsonResponse(
        {
          error: `Upstream Gemini API error (${geminiRes.status})`,
          detail: errText.slice(0, 300)
        },
        502
      );
    }

    const geminiJson = (await geminiRes.json()) as {
      candidates?: Array<{
        content?: {
          parts?: Array<{ text?: string }>;
        };
      }>;
    };

    const rawText = geminiJson.candidates?.[0]?.content?.parts?.[0]?.text;
    if (!rawText) {
      return jsonResponse({ error: "Empty grading payload returned by Gemini." }, 502);
    }

    try {
      const parsed = JSON.parse(rawText);
      const normalized = normalizeGradeResponse(parsed);
      return jsonResponse(normalized, 200);
    } catch {
      return jsonResponse({ error: "Failed to parse structured JSON from Gemini." }, 502);
    }
  }
};
