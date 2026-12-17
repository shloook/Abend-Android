import type { BffConfig } from "../config.ts";
import type { BffDatabase } from "../db.ts";
import { buildServerSpeakingPromptText, buildServerWritingPromptText } from "./prompts.ts";

export type ExamModule = "WRITING_TASK_1" | "WRITING_TASK_2" | "SPEAKING";

export interface CriterionScoreDto {
  score: number;
  feedback: string;
}

export interface CriteriaBreakdownDto {
  task_response: CriterionScoreDto;
  coherence_cohesion: CriterionScoreDto;
  lexical_resource: CriterionScoreDto;
  grammar_accuracy: CriterionScoreDto;
}

export interface SentenceUpgradeDto {
  original: string;
  upgraded_band_8: string;
  reason: string;
}

export interface GradeResponseDto {
  overall_band: number;
  criteria: CriteriaBreakdownDto;
  top_3_weaknesses: [string, string, string];
  sentence_upgrades: SentenceUpgradeDto[];
  examiner_summary: string;
}

const GRADE_RESPONSE_JSON_SCHEMA = {
  type: "object",
  additionalProperties: false,
  required: ["overall_band", "criteria", "top_3_weaknesses", "sentence_upgrades", "examiner_summary"],
  properties: {
    overall_band: { type: "number" },
    criteria: {
      type: "object",
      additionalProperties: false,
      required: ["task_response", "coherence_cohesion", "lexical_resource", "grammar_accuracy"],
      properties: {
        task_response: {
          type: "object",
          additionalProperties: false,
          required: ["score", "feedback"],
          properties: { score: { type: "number" }, feedback: { type: "string" } }
        },
        coherence_cohesion: {
          type: "object",
          additionalProperties: false,
          required: ["score", "feedback"],
          properties: { score: { type: "number" }, feedback: { type: "string" } }
        },
        lexical_resource: {
          type: "object",
          additionalProperties: false,
          required: ["score", "feedback"],
          properties: { score: { type: "number" }, feedback: { type: "string" } }
        },
        grammar_accuracy: {
          type: "object",
          additionalProperties: false,
          required: ["score", "feedback"],
          properties: { score: { type: "number" }, feedback: { type: "string" } }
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
      minItems: 1,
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
    examiner_summary: { type: "string" }
  }
};

export function roundToHalfBand(value: unknown): number {
  const numeric = typeof value === "number" && Number.isFinite(value) ? value : 0.0;
  const clamped = Math.min(9.0, Math.max(0.0, numeric));
  return Math.round(clamped * 2) / 2;
}

export function countWords(text: string): number {
  const trimmed = text.trim();
  if (!trimmed) return 0;
  return trimmed.split(/\s+/).length;
}

function resolveServerPrompt(
  db: BffDatabase,
  module: ExamModule,
  promptId: string
): { title: string; promptText: string } | null {
  if (module === "SPEAKING") {
    const set = db.findSpeakingPrompt(promptId);
    if (!set) return null;
    return { title: set.title, promptText: buildServerSpeakingPromptText(set) };
  }
  const wp = db.findWritingPrompt(promptId);
  if (!wp) return null;
  return { title: wp.title, promptText: buildServerWritingPromptText(wp) };
}

function buildExaminerPrompt(
  module: ExamModule,
  promptText: string,
  response: string,
  wordCount: number,
  durationSeconds: number
): string {
  const moduleGuidance =
    module === "WRITING_TASK_1"
      ? "IELTS Academic Writing Task 1 (150-word minimum). Evaluate task_response as Task Achievement."
      : module === "WRITING_TASK_2"
        ? "IELTS Academic Writing Task 2 (250-word minimum). Evaluate task_response as Task Response."
        : "IELTS Speaking (Parts 1, 2 Cue Card, and 3 transcript). Evaluate task_response as Fluency & Pronunciation clarity.";

  return [
    "You are a strict, calibrated senior IELTS examiner.",
    moduleGuidance,
    "Score fairly using official 0.0 to 9.0 IELTS band descriptors in 0.5 increments. Avoid inflating weak answers.",
    "Give concise 2-sentence feedback per criterion, exactly 3 actionable top weaknesses, and 2 to 4 concrete sentence upgrades quoting directly from the candidate's response.",
    `Word count: ${wordCount}. Duration: ${durationSeconds}s.`,
    "",
    "PROMPT:",
    promptText,
    "",
    "CANDIDATE RESPONSE:",
    response.trim()
  ].join("\n");
}

function normalizeGradeResponse(raw: unknown): GradeResponseDto {
  const obj = (raw ?? {}) as Record<string, unknown>;
  const rawCriteria = (obj.criteria ?? {}) as Record<string, unknown>;

  const norm = (key: string): CriterionScoreDto => {
    const item = (rawCriteria[key] ?? {}) as Record<string, unknown>;
    if (typeof item.score !== "number" || typeof item.feedback !== "string" || !item.feedback.trim()) {
      throw new Error("AI_UPSTREAM_INVALID_SCHEMA");
    }
    return { score: roundToHalfBand(item.score), feedback: item.feedback.trim() };
  };

  const taskResponse = norm("task_response");
  const coherence = norm("coherence_cohesion");
  const lexical = norm("lexical_resource");
  const grammar = norm("grammar_accuracy");
  const avg = roundToHalfBand((taskResponse.score + coherence.score + lexical.score + grammar.score) / 4);

  const weaknesses = Array.isArray(obj.top_3_weaknesses)
    ? obj.top_3_weaknesses.filter((w): w is string => typeof w === "string" && w.trim().length > 0).map((w) => w.trim())
    : [];
  if (weaknesses.length < 3) {
    throw new Error("AI_UPSTREAM_INVALID_SCHEMA");
  }

  const upgrades: SentenceUpgradeDto[] = Array.isArray(obj.sentence_upgrades)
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
          reason: typeof u.reason === "string" ? u.reason.trim() : ""
        }))
    : [];

  if (typeof obj.examiner_summary !== "string" || !obj.examiner_summary.trim()) {
    throw new Error("AI_UPSTREAM_INVALID_SCHEMA");
  }

  return {
    overall_band: typeof obj.overall_band === "number" ? roundToHalfBand(obj.overall_band) : avg,
    criteria: {
      task_response: taskResponse,
      coherence_cohesion: coherence,
      lexical_resource: lexical,
      grammar_accuracy: grammar
    },
    top_3_weaknesses: [weaknesses[0], weaknesses[1], weaknesses[2]],
    sentence_upgrades: upgrades,
    examiner_summary: obj.examiner_summary.trim()
  };
}

export async function gradeSessionOnServer(
  config: BffConfig,
  db: BffDatabase,
  module: ExamModule,
  promptId: string,
  responseText: string,
  durationSeconds: number
): Promise<{ promptTitle: string; wordCount: number; grade: GradeResponseDto; source: "gemini" }> {
  const prompt = resolveServerPrompt(db, module, promptId);
  if (!prompt) {
    throw new Error("INVALID_PROMPT");
  }
  if (!config.geminiApiKey) {
    throw new Error("AI_PROVIDER_UNCONFIGURED");
  }

  const wordCount = countWords(responseText);
  const url = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(
    config.geminiModel
  )}:generateContent`;

  let geminiRes: Response;
  try {
    geminiRes = await fetch(url, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "x-goog-api-key": config.geminiApiKey
      },
      body: JSON.stringify({
        contents: [
          {
            role: "user",
            parts: [{ text: buildExaminerPrompt(module, prompt.promptText, responseText, wordCount, durationSeconds) }]
          }
        ],
        generationConfig: {
          temperature: 0.2,
          responseMimeType: "application/json",
          responseJsonSchema: GRADE_RESPONSE_JSON_SCHEMA
        }
      })
    });
  } catch {
    throw new Error("AI_UPSTREAM_UNREACHABLE");
  }

  if (geminiRes.status === 429) {
    throw new Error("AI_UPSTREAM_RATE_LIMITED");
  }
  if (!geminiRes.ok) {
    throw new Error("AI_UPSTREAM_ERROR");
  }

  const payload = (await geminiRes.json().catch(() => null)) as {
    candidates?: Array<{ content?: { parts?: Array<{ text?: string }> } }>;
  } | null;
  const rawText = payload?.candidates?.[0]?.content?.parts?.[0]?.text;
  if (!rawText) {
    throw new Error("AI_UPSTREAM_INVALID_SCHEMA");
  }

  const parsed = JSON.parse(rawText);
  return {
    promptTitle: prompt.title,
    wordCount,
    grade: normalizeGradeResponse(parsed),
    source: "gemini"
  };
}
