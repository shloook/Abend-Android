import assert from "node:assert/strict";
import test from "node:test";
import { createBffApp } from "../src/app.ts";
import type { BffConfig } from "../src/config.ts";
import { BffDatabase } from "../src/db.ts";

function createTestConfig(overrides: Partial<BffConfig> = {}): BffConfig {
  return {
    port: 8787,
    nodeEnv: "test",
    dbPath: ":memory:",
    databaseUrl: undefined,
    sessionSecret: "bandpilot-test-session-secret-0123456789abcdef",
    geminiApiKey: "test-gemini-key",
    geminiModel: "gemini-2.5-flash-lite",
    googleClientId: undefined,
    googleClientSecret: undefined,
    publicOrigin: "http://127.0.0.1:8787",
    resendApiKey: undefined,
    emailFrom: "BandPilot <no-reply@bandpilot.local>",
    twilioAccountSid: undefined,
    twilioAuthToken: undefined,
    twilioFromNumber: undefined,
    allowDevLocalAuth: true,
    exposeDevOtpPreview: true,
    rateLimitMaxPerMinute: 200,
    ...overrides
  };
}

async function reqJson(
  app: ReturnType<typeof createBffApp>,
  path: string,
  options: {
    method?: string;
    token?: string;
    body?: unknown;
  } = {}
) {
  const headers: Record<string, string> = {};
  if (options.token) {
    headers.Authorization = `Bearer ${options.token}`;
  }
  if (options.body !== undefined) {
    headers["Content-Type"] = "application/json";
  }
  const res = await app.request(path, {
    method: options.method ?? "GET",
    headers,
    body: options.body !== undefined ? JSON.stringify(options.body) : undefined
  });
  const text = await res.text();
  let json: any = null;
  try {
    json = text ? JSON.parse(text) : null;
  } catch {
    json = text;
  }
  return { status: res.status, headers: res.headers, json };
}

test("unauthenticated calls to protected routes return 401", async () => {
  const db = new BffDatabase(":memory:");
  const app = createBffApp(createTestConfig(), db);

  const protectedRoutes: Array<[string, string, unknown?]> = [
    ["GET", "/api/bootstrap"],
    ["GET", "/api/prompts"],
    ["POST", "/api/sessions/grade", { module: "WRITING_TASK_2", promptId: "w_t2_01", responseText: "Test text that is long enough." }],
    ["POST", "/api/mistakes", { attemptId: 1, originalText: "a", upgradedBand8Text: "b" }],
    ["PUT", "/api/settings", { targetBand: 8.0 }]
  ];

  for (const [method, path, body] of protectedRoutes) {
    const res = await reqJson(app, path, { method, body });
    assert.equal(res.status, 401, `${method} ${path} should return 401 when unauthenticated`);
    assert.equal(res.json.errorCode, "UNAUTHENTICATED");
  }
});

test("server grading rejects requests without GEMINI_API_KEY and does not use static fallback when Gemini fails", async () => {
  const originalFetch = globalThis.fetch;
  try {
    // Verify 503 when GEMINI_API_KEY is missing
    const dbNoKey = new BffDatabase(":memory:");
    const appNoKey = createBffApp(createTestConfig({ geminiApiKey: undefined }), dbNoKey);
    const reg = await reqJson(appNoKey, "/api/auth/register", {
      method: "POST",
      body: { name: "Dana Key", email: "dana@example.com", password: "Password123!" }
    });
    const ev = await reqJson(appNoKey, "/api/auth/email/verify", {
      method: "POST",
      token: reg.json.sessionToken,
      body: { challengeId: reg.json.challenge.challengeId, code: reg.json.challenge.devPreviewCode }
    });
    const ps = await reqJson(appNoKey, "/api/auth/phone/send", {
      method: "POST",
      token: ev.json.sessionToken,
      body: { phone: "+14155550111" }
    });
    const pv = await reqJson(appNoKey, "/api/auth/phone/verify", {
      method: "POST",
      token: ev.json.sessionToken,
      body: { challengeId: ps.json.challengeId, phone: "+14155550111", code: ps.json.devPreviewCode }
    });
    const mfaToken = pv.json.sessionToken;

    const promptsRes = await reqJson(appNoKey, "/api/prompts", { token: mfaToken });
    const promptId = promptsRes.json.writingPrompts[0].id as string;

    const unconfiguredGrade = await reqJson(appNoKey, "/api/sessions/grade", {
      method: "POST",
      token: mfaToken,
      body: {
        module: "WRITING_TASK_2",
        promptId,
        responseText: "Education funding creates broad public benefits.",
        durationSeconds: 120
      }
    });
    assert.equal(unconfiguredGrade.status, 503);
    assert.equal(unconfiguredGrade.json.errorCode, "AI_PROVIDER_UNCONFIGURED");

    // Verify 502 (no static fallback) when upstream Gemini fails
    globalThis.fetch = async () => new Response("upstream error", { status: 500 });
    const dbWithKey = new BffDatabase(":memory:");
    const appWithKey = createBffApp(createTestConfig({ geminiApiKey: "live-key" }), dbWithKey);
    const r2 = await reqJson(appWithKey, "/api/auth/register", {
      method: "POST",
      body: { name: "Dana Fail", email: "danafail@example.com", password: "Password123!" }
    });
    const e2 = await reqJson(appWithKey, "/api/auth/email/verify", {
      method: "POST",
      token: r2.json.sessionToken,
      body: { challengeId: r2.json.challenge.challengeId, code: r2.json.challenge.devPreviewCode }
    });
    const upstreamFailRes = await reqJson(appWithKey, "/api/sessions/grade", {
      method: "POST",
      token: e2.json.sessionToken,
      body: {
        module: "WRITING_TASK_2",
        promptId,
        responseText: "Education funding creates broad public benefits.",
        durationSeconds: 120
      }
    });
    assert.equal(upstreamFailRes.status, 502);
    assert.equal(upstreamFailRes.json.errorCode, "AI_UPSTREAM_ERROR");
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test("full MFA lifecycle, dynamic DB prompts/Gemini grading, and persistent Auth UID restoration across Email, Phone OTP, and Google", async (t) => {
  const originalFetch = globalThis.fetch;
  globalThis.fetch = async (input) => {
    const url = typeof input === "string" ? input : input instanceof URL ? input.toString() : input.url;
    if (url.includes("generativelanguage.googleapis.com")) {
      return new Response(
        JSON.stringify({
          candidates: [
            {
              content: {
                parts: [
                  {
                    text: JSON.stringify({
                      overall_band: 7.5,
                      criteria: {
                        task_response: { score: 7.5, feedback: "Addresses both views thoroughly." },
                        coherence_cohesion: { score: 7.5, feedback: "Smooth logical progression." },
                        lexical_resource: { score: 7.0, feedback: "Precise academic vocabulary." },
                        grammar_accuracy: { score: 7.5, feedback: "Controlled complex clauses." }
                      },
                      top_3_weaknesses: [
                        "Expand statistical evidence in body paragraph two.",
                        "Vary concessive transition stems.",
                        "Use tighter hedging in the conclusion."
                      ],
                      sentence_upgrades: [
                        {
                          original: "play a crucial role",
                          upgraded_band_8: "serve an indispensable function",
                          reason: "More precise academic collocation"
                        }
                      ],
                      examiner_summary: "Strong Band 7.5 trajectory; sharpen empirical examples."
                    })
                  }
                ]
              }
            }
          ]
        }),
        { status: 200, headers: { "Content-Type": "application/json" } }
      );
    }
    throw new Error(`Unexpected external fetch to ${url}`);
  };
  t.after(() => {
    globalThis.fetch = originalFetch;
  });

  const db = new BffDatabase(":memory:");
  const app = createBffApp(createTestConfig(), db);

  // 1. Register account with Email + Password
  const registerRes = await reqJson(app, "/api/auth/register", {
    method: "POST",
    body: {
      name: "Alex Mercer",
      email: "alex.mercer@example.com",
      password: "Password123!"
    }
  });
  assert.equal(registerRes.status, 201);
  assert.equal(registerRes.json.mfaVerified, false);
  assert.equal(registerRes.json.nextStep, "VERIFY_EMAIL");
  const authUid = registerRes.json.user.authUid as string;
  assert.ok(authUid.startsWith("usr_"));
  const emailCode = registerRes.json.challenge?.devPreviewCode as string;
  assert.equal(emailCode?.length, 6);
  let token = registerRes.json.sessionToken as string;

  // 2. Verify partial pre-auth token cannot access protected endpoints (403 MFA_REQUIRED)
  for (const [method, path, body] of [
    ["GET", "/api/bootstrap"],
    ["GET", "/api/prompts"],
    ["POST", "/api/sessions/grade", { module: "WRITING_TASK_2", promptId: "wt2_01", responseText: "Test essay response with enough characters." }],
    ["POST", "/api/mistakes", { attemptId: 1, originalText: "good", upgradedBand8Text: "beneficial" }],
    ["PUT", "/api/settings", { targetBand: 8.0 }]
  ] as Array<[string, string, unknown?]>) {
    const res = await reqJson(app, path, { method, token, body });
    assert.equal(res.status, 403, `${method} ${path} should block pre-MFA token with 403`);
    assert.equal(res.json.errorCode, "MFA_REQUIRED");
  }

  // Wrong password rejected
  const wrongPwRes = await reqJson(app, "/api/auth/login/email", {
    method: "POST",
    body: { email: "alex.mercer@example.com", password: "WrongPassword" }
  });
  assert.equal(wrongPwRes.status, 401);

  // 3. Verify Email factor -> immediately unlocks session (single auth method needed)
  const emailVerifyRes = await reqJson(app, "/api/auth/email/verify", {
    method: "POST",
    token,
    body: {
      challengeId: registerRes.json.challenge.challengeId,
      code: emailCode
    }
  });
  assert.equal(emailVerifyRes.status, 200);
  assert.equal(emailVerifyRes.json.mfaVerified, true);
  assert.equal(emailVerifyRes.json.nextStep, "NONE");
  assert.equal(emailVerifyRes.json.user.emailVerified, true);
  assert.equal(emailVerifyRes.json.user.phoneVerified, false);
  const staleEmailPreToken = token;
  token = emailVerifyRes.json.sessionToken;

  const staleCheck = await reqJson(app, "/api/auth/me", { token: staleEmailPreToken });
  assert.equal(staleCheck.status, 401, "Superseded pre-auth token must be rejected");

  // 4. Optional post-sign-in account enrichment: link Phone SMS OTP onto same Auth UID
  const phoneSendRes = await reqJson(app, "/api/auth/phone/send", {
    method: "POST",
    token,
    body: { phone: "+14155550199" }
  });
  assert.equal(phoneSendRes.status, 200);
  assert.equal(phoneSendRes.json.devPreviewCode?.length, 6);

  const phoneVerifyRes = await reqJson(app, "/api/auth/phone/verify", {
    method: "POST",
    token,
    body: {
      challengeId: phoneSendRes.json.challengeId,
      phone: "+14155550199",
      code: phoneSendRes.json.devPreviewCode
    }
  });
  assert.equal(phoneVerifyRes.status, 200);
  assert.equal(phoneVerifyRes.json.mfaVerified, true);
  assert.equal(phoneVerifyRes.json.nextStep, "NONE");
  assert.equal(phoneVerifyRes.json.user.emailVerified, true);
  assert.equal(phoneVerifyRes.json.user.phoneVerified, true);
  assert.equal(phoneVerifyRes.json.user.authUid, authUid);
  token = phoneVerifyRes.json.sessionToken;

  // Verify initial empty bootstrap has zero calibration mock scores
  const initialBoot = await reqJson(app, "/api/bootstrap", { token });
  assert.equal(initialBoot.status, 200);
  assert.equal(initialBoot.json.dashboard.criteriaSummary.hasEvaluatedData, false);
  assert.equal(initialBoot.json.dashboard.criteriaSummary.taskResponse, null);
  assert.equal(initialBoot.json.dashboard.estimatedBand, null);

  // 5. Fetch Prompts (15 Writing + 15 Speaking) dynamically from BFF DB
  const promptsRes = await reqJson(app, "/api/prompts", { token });
  assert.equal(promptsRes.status, 200);
  assert.equal(promptsRes.json.writingPrompts.length, 15);
  assert.equal(promptsRes.json.speakingPrompts.length, 15);
  const firstWritingPromptId = promptsRes.json.writingPrompts[0].id as string;

  // 6. Grade a session on BFF via Gemini -> persists attempt + unlocks awards + updates criteriaSummary
  const essay =
    "Universities play a crucial role in both intellectual discovery and workforce readiness. " +
    "Although vocational skills offer immediate employment advantages, critical thinking, " +
    "research methodology, and ethical reasoning equip graduates to adapt across shifting " +
    "industries. Therefore, balanced higher education curricula deliver the strongest long-term value.";

  const gradeRes = await reqJson(app, "/api/sessions/grade", {
    method: "POST",
    token,
    body: {
      module: "WRITING_TASK_2",
      promptId: firstWritingPromptId,
      responseText: essay,
      durationSeconds: 185
    }
  });
  assert.equal(gradeRes.status, 200);
  assert.equal(gradeRes.json.gradingSource, "gemini");
  assert.ok(gradeRes.json.attempt.id > 0);
  assert.equal(gradeRes.json.attempt.authUid, authUid);
  assert.equal(gradeRes.json.bootstrap.dashboard.criteriaSummary.hasEvaluatedData, true);
  assert.equal(gradeRes.json.bootstrap.dashboard.criteriaSummary.taskResponse, 7.5);
  assert.ok(gradeRes.json.bootstrap.dashboard.rewardsState.unlockedCount >= 1);
  assert.equal(gradeRes.json.bootstrap.entitlement.paywallEnabled, false);
  assert.equal(gradeRes.json.bootstrap.entitlement.allSessionsUnlocked, true);

  // 7. Save mistake log & user settings
  const bulkMistakeRes = await reqJson(app, "/api/mistakes/bulk", {
    method: "POST",
    token,
    body: {
      attemptId: gradeRes.json.attempt.id,
      module: "WRITING_TASK_2",
      upgrades: [
        {
          original: "play a crucial role",
          upgraded_band_8: "serve an indispensable function",
          reason: "More precise academic collocation"
        }
      ]
    }
  });
  assert.equal(bulkMistakeRes.status, 200);
  assert.equal(bulkMistakeRes.json.insertedCount, 1);
  assert.equal(bulkMistakeRes.json.bootstrap.mistakes.length, 1);

  const settingsRes = await reqJson(app, "/api/settings", {
    method: "PUT",
    token,
    body: { targetBand: 8.0, isDarkTheme: false, soundEffectsEnabled: false }
  });
  assert.equal(settingsRes.status, 200);
  assert.equal(settingsRes.json.settings.targetBand, 8.0);
  assert.equal(settingsRes.json.settings.isDarkTheme, false);

  // 8. Logout & verify session token revocation
  const logoutRes = await reqJson(app, "/api/auth/logout", { method: "POST", token });
  assert.equal(logoutRes.status, 200);
  const afterLogout = await reqJson(app, "/api/bootstrap", { token });
  assert.equal(afterLogout.status, 401);

  // 9a. Re-login via Email alone -> immediately unlocked with same authUid & restored data
  const emailLoginRes = await reqJson(app, "/api/auth/login/email", {
    method: "POST",
    body: { email: "alex.mercer@example.com", password: "Password123!" }
  });
  assert.equal(emailLoginRes.status, 200);
  assert.equal(emailLoginRes.json.mfaVerified, true);
  assert.equal(emailLoginRes.json.nextStep, "NONE");
  assert.equal(emailLoginRes.json.user.authUid, authUid);

  const restoredEmailBoot = await reqJson(app, "/api/bootstrap", {
    token: emailLoginRes.json.sessionToken
  });
  assert.equal(restoredEmailBoot.status, 200);
  assert.equal(restoredEmailBoot.json.attempts.length, 1);
  assert.equal(restoredEmailBoot.json.mistakes.length, 1);
  assert.equal(restoredEmailBoot.json.settings.targetBand, 8.0);
  await reqJson(app, "/api/auth/logout", { method: "POST", token: emailLoginRes.json.sessionToken });

  // 9b. Re-login via Phone OTP alone -> immediately unlocked with same authUid & restored data
  const phoneLoginStart = await reqJson(app, "/api/auth/login/phone/start", {
    method: "POST",
    body: { phone: "+14155550199" }
  });
  assert.equal(phoneLoginStart.status, 200);
  const phoneLoginVerify = await reqJson(app, "/api/auth/login/phone/verify", {
    method: "POST",
    body: {
      challengeId: phoneLoginStart.json.challengeId,
      phone: "+14155550199",
      code: phoneLoginStart.json.devPreviewCode
    }
  });
  assert.equal(phoneLoginVerify.status, 200);
  assert.equal(phoneLoginVerify.json.mfaVerified, true);
  assert.equal(phoneLoginVerify.json.nextStep, "NONE");
  assert.equal(phoneLoginVerify.json.user.authUid, authUid);

  const restoredPhoneBoot = await reqJson(app, "/api/bootstrap", {
    token: phoneLoginVerify.json.sessionToken
  });
  assert.equal(restoredPhoneBoot.status, 200);
  assert.equal(restoredPhoneBoot.json.attempts.length, 1);
  assert.equal(restoredPhoneBoot.json.settings.targetBand, 8.0);
  await reqJson(app, "/api/auth/logout", { method: "POST", token: phoneLoginVerify.json.sessionToken });

  // 9c. Re-login via Google BFF dev OAuth callback -> immediately unlocked with same authUid
  const oauthStart = await app.request(
    "/api/auth/google/dev-complete?name=Alex%20Mercer&email=alex.mercer%40example.com"
  );
  assert.equal(oauthStart.status, 302);
  const location = oauthStart.headers.get("location") || "";
  assert.ok(location.startsWith("bandpilot://auth/callback?ticket="));
  const ticket = new URL(location).searchParams.get("ticket");
  assert.ok(ticket);

  const googleExchange = await reqJson(app, "/api/auth/google/exchange", {
    method: "POST",
    body: { ticket }
  });
  assert.equal(googleExchange.status, 200);
  assert.equal(googleExchange.json.mfaVerified, true);
  assert.equal(googleExchange.json.nextStep, "NONE");
  assert.equal(googleExchange.json.user.authUid, authUid);
  assert.equal(googleExchange.json.user.googleLinked, true);

  const restoredGoogleBoot = await reqJson(app, "/api/bootstrap", {
    token: googleExchange.json.sessionToken
  });
  assert.equal(restoredGoogleBoot.status, 200);
  assert.equal(restoredGoogleBoot.json.attempts.length, 1);
  assert.equal(restoredGoogleBoot.json.mistakes.length, 1);
  assert.equal(restoredGoogleBoot.json.settings.targetBand, 8.0);

  // 10. Verify distinct standalone Phone-only user signup + post-sign-in Email & Google recovery linking
  const phoneOnlyStart = await reqJson(app, "/api/auth/login/phone/start", {
    method: "POST",
    body: { phone: "+14155550188" }
  });
  assert.equal(phoneOnlyStart.status, 200);
  const phoneOnlyVerify = await reqJson(app, "/api/auth/login/phone/verify", {
    method: "POST",
    body: {
      challengeId: phoneOnlyStart.json.challengeId,
      phone: "+14155550188",
      code: phoneOnlyStart.json.devPreviewCode
    }
  });
  assert.equal(phoneOnlyVerify.status, 200);
  assert.equal(phoneOnlyVerify.json.mfaVerified, true);
  assert.equal(phoneOnlyVerify.json.user.phoneVerified, true);
  assert.equal(phoneOnlyVerify.json.user.emailVerified, false);
  const u2Uid = phoneOnlyVerify.json.user.authUid as string;
  assert.notEqual(u2Uid, authUid);

  // Link secondary Email + verify onto Phone-only user
  const u2LinkEmailSend = await reqJson(app, "/api/auth/email/send", {
    method: "POST",
    token: phoneOnlyVerify.json.sessionToken,
    body: { email: "jordan.lee@example.com" }
  });
  assert.equal(u2LinkEmailSend.status, 200);
  const u2LinkEmailVerify = await reqJson(app, "/api/auth/email/verify", {
    method: "POST",
    token: phoneOnlyVerify.json.sessionToken,
    body: { challengeId: u2LinkEmailSend.json.challengeId, code: u2LinkEmailSend.json.devPreviewCode }
  });
  assert.equal(u2LinkEmailVerify.status, 200);
  assert.equal(u2LinkEmailVerify.json.user.emailVerified, true);
  assert.equal(u2LinkEmailVerify.json.user.email, "jordan.lee@example.com");

  // 1-tap Link Google onto the same Phone+Email user via link-start
  const linkStartRes = await reqJson(app, "/api/auth/google/link-start", {
    method: "POST",
    token: u2LinkEmailVerify.json.sessionToken
  });
  assert.equal(linkStartRes.status, 200);
  const linkToken = new URL(linkStartRes.json.authorizeUrl).searchParams.get("link_token");
  assert.ok(linkToken);

  const linkedOAuthRes = await app.request(
    `/api/auth/google/dev-complete?name=Jordan%20Lee&email=jordan.gmail%40gmail.com&link_token=${encodeURIComponent(
      linkToken!
    )}`
  );
  assert.equal(linkedOAuthRes.status, 302);
  const linkedTicket = new URL(linkedOAuthRes.headers.get("location")!).searchParams.get("ticket")!;
  const linkedExchangeRes = await reqJson(app, "/api/auth/google/exchange", {
    method: "POST",
    body: { ticket: linkedTicket }
  });
  assert.equal(linkedExchangeRes.status, 200);
  assert.equal(linkedExchangeRes.json.user.authUid, u2Uid);
  assert.equal(linkedExchangeRes.json.user.googleLinked, true);

  const u2Boot = await reqJson(app, "/api/bootstrap", { token: linkedExchangeRes.json.sessionToken });
  assert.equal(u2Boot.status, 200);
  assert.equal(u2Boot.json.attempts.length, 0);
  assert.equal(u2Boot.json.mistakes.length, 0);
  assert.equal(u2Boot.json.settings.targetBand, 7.5);
  assert.equal(u2Boot.json.dashboard.criteriaSummary.hasEvaluatedData, false);
});
