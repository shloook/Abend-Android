import { Hono } from "hono";
import type { Context, Next } from "hono";
import type { BffConfig } from "./config.ts";
import { BffDatabase, type SessionRow, type UserRow } from "./db.ts";
import { gradeSessionOnServer, type ExamModule } from "./domain/grader.ts";
import {
  dispatchEmailVerificationCode,
  dispatchPhoneSmsOtp,
  exchangeGoogleAuthCodeOnServer,
  verifyGoogleIdTokenOnServer
} from "./domain/providers.ts";
import { buildDashboardSummary } from "./domain/rewards.ts";
import {
  generateAuthUid,
  generateId,
  generateOpaqueToken,
  generateOtpCode,
  hashOtpCode,
  hashPassword,
  isValidEmail,
  normalizeEmail,
  normalizePhoneE164,
  sha256Hex,
  signSessionJwt,
  verifyPassword,
  verifySessionJwt
} from "./security.ts";

export type NextAuthStep =
  | "NONE"
  | "VERIFY_EMAIL"
  | "VERIFY_EMAIL_MFA"
  | "ENROLL_PHONE_OTP"
  | "VERIFY_PHONE_OTP";

interface AppVariables {
  authUser: UserRow;
  authSession: SessionRow;
}

const SESSION_TTL_MS = 30 * 24 * 60 * 60 * 1000;
const CHALLENGE_TTL_MS = 10 * 60 * 1000;

function maskEmail(email: string | null): string | null {
  if (!email) return null;
  const [local, domain] = email.split("@");
  if (!domain) return email;
  const prefix = local.slice(0, Math.min(2, local.length));
  return `${prefix}•••@${domain}`;
}

function maskPhone(phone: string | null): string | null {
  if (!phone) return null;
  if (phone.length <= 4) return phone;
  return `${phone.slice(0, 3)}••••${phone.slice(-3)}`;
}

function computeNextStep(user: UserRow, session: SessionRow): NextAuthStep {
  if (session.mfaVerified && (session.emailFactorVerified || session.phoneFactorVerified)) {
    return "NONE";
  }
  if (session.authMethod === "phone_otp" && !session.phoneFactorVerified) {
    return "VERIFY_PHONE_OTP";
  }
  if (!user.emailVerified || !session.emailFactorVerified) {
    return "VERIFY_EMAIL";
  }
  return "NONE";
}

function serializeUser(user: UserRow) {
  return {
    authUid: user.authUid,
    displayName: user.displayName,
    email: user.primaryEmail,
    maskedEmail: maskEmail(user.primaryEmail),
    emailVerified: user.emailVerified,
    phoneE164: user.phoneE164,
    maskedPhone: maskPhone(user.phoneE164),
    phoneVerified: user.phoneVerified,
    googleLinked: Boolean(user.googleSub),
    avatarDataUrl: user.avatarDataUrl
  };
}

function issueSessionToken(config: BffConfig, user: UserRow, session: SessionRow): string {
  return signSessionJwt(
    {
      sub: user.authUid,
      sid: session.sessionId,
      mfa: session.mfaVerified,
      exp: Math.floor(session.expiresAtMs / 1000)
    },
    config.sessionSecret
  );
}

function buildAuthPayload(
  config: BffConfig,
  user: UserRow,
  session: SessionRow,
  token: string,
  extra: Record<string, unknown> = {}
) {
  const nextStep = computeNextStep(user, session);
  return {
    authenticated: session.mfaVerified && nextStep === "NONE",
    mfaVerified: session.mfaVerified && nextStep === "NONE",
    nextStep,
    sessionToken: token,
    authMethod: session.authMethod,
    user: serializeUser(user),
    ...extra
  };
}

export function createBffApp(config: BffConfig, db: BffDatabase): Hono<{ Variables: AppVariables }> {
  const app = new Hono<{ Variables: AppVariables }>();
  const ipBuckets = new Map<string, number[]>();

  function allowRequest(key: string): boolean {
    const now = Date.now();
    const cutoff = now - 60_000;
    const recent = (ipBuckets.get(key) ?? []).filter((ts) => ts > cutoff);
    if (recent.length >= config.rateLimitMaxPerMinute) {
      ipBuckets.set(key, recent);
      return false;
    }
    recent.push(now);
    ipBuckets.set(key, recent);
    return true;
  }

  app.use("*", async (c, next) => {
    await next();
    c.header("Cache-Control", "no-store");
    c.header("X-Content-Type-Options", "nosniff");
  });

  app.use("/api/*", async (c, next) => {
    const clientIp =
      c.req.header("CF-Connecting-IP") ||
      c.req.header("X-Forwarded-For")?.split(",")[0]?.trim() ||
      "local";
    if (!allowRequest(clientIp)) {
      return c.json(
        { error: "Too many requests. Please wait a moment and try again.", errorCode: "RATE_LIMITED" },
        429
      );
    }
    await next();
  });

  const verifyPreAuthToken = (c: Context<{ Variables: AppVariables }>) => {
    const authHeader = c.req.header("Authorization") || "";
    const rawToken = authHeader.startsWith("Bearer ") ? authHeader.slice(7).trim() : "";
    if (!rawToken) {
      return { error: c.json({ error: "Authentication required.", errorCode: "UNAUTHENTICATED" }, 401) };
    }
    const claims = verifySessionJwt(rawToken, config.sessionSecret);
    if (!claims) {
      return { error: c.json({ error: "Invalid or expired session token.", errorCode: "INVALID_TOKEN" }, 401) };
    }
    const session = db.findActiveSessionById(claims.sid);
    if (!session || session.authUid !== claims.sub || session.expiresAtMs <= Date.now()) {
      return { error: c.json({ error: "Session revoked or expired.", errorCode: "SESSION_EXPIRED" }, 401) };
    }
    const tokenDigest = sha256Hex(rawToken);
    if (session.tokenHash !== tokenDigest) {
      return { error: c.json({ error: "Superseded or invalid session token.", errorCode: "SESSION_STALE" }, 401) };
    }
    const user = db.findUserByAuthUid(claims.sub);
    if (!user) {
      return { error: c.json({ error: "User record not found.", errorCode: "USER_NOT_FOUND" }, 401) };
    }
    return { user, session };
  };

  const requirePreAuth = async (c: Context<{ Variables: AppVariables }>, next: Next) => {
    const verified = verifyPreAuthToken(c);
    if (verified.error || !verified.user || !verified.session) {
      return verified.error;
    }
    c.set("authUser", verified.user);
    c.set("authSession", verified.session);
    await next();
  };

  const requireVerifiedMfa = async (c: Context<{ Variables: AppVariables }>, next: Next) => {
    const verified = verifyPreAuthToken(c);
    if (verified.error || !verified.user || !verified.session) {
      return verified.error;
    }
    const nextStep = computeNextStep(verified.user, verified.session);
    if (!verified.session.mfaVerified || nextStep !== "NONE") {
      return c.json(
        {
          error: "Complete multi-factor verification before accessing protected modules.",
          errorCode: "MFA_REQUIRED",
          nextStep
        },
        403
      );
    }
    c.set("authUser", verified.user);
    c.set("authSession", verified.session);
    await next();
  };

  const issueEmailChallengeForUser = async (
    user: UserRow,
    targetEmail?: string,
    purpose: "verify_email" = "verify_email"
  ) => {
    const email = targetEmail || user.primaryEmail;
    if (!email) {
      throw new Error("Account has no email address for verification.");
    }
    const challengeId = generateId("chl");
    const code = generateOtpCode();
    db.createChallenge({
      challengeId,
      authUid: user.authUid,
      channel: "email",
      destination: email,
      purpose,
      codeHash: hashOtpCode(challengeId, code, config.sessionSecret),
      ttlMs: CHALLENGE_TTL_MS
    });
    const dispatched = await dispatchEmailVerificationCode(config, email, code);
    return { challengeId, destination: maskEmail(email), devPreviewCode: dispatched.devPreviewCode };
  };

  const issuePhoneChallengeForUser = async (
    authUid: string,
    phoneE164: string,
    purpose: "link_phone" | "mfa_phone_login" | "phone_signin"
  ) => {
    const challengeId = generateId("chl");
    const code = generateOtpCode();
    db.createChallenge({
      challengeId,
      authUid,
      channel: "phone_sms",
      destination: phoneE164,
      purpose,
      codeHash: hashOtpCode(challengeId, code, config.sessionSecret),
      ttlMs: CHALLENGE_TTL_MS
    });
    const dispatched = await dispatchPhoneSmsOtp(config, phoneE164, code);
    return { challengeId, destination: maskPhone(phoneE164), devPreviewCode: dispatched.devPreviewCode };
  };

  const beginSessionAfterPrimaryGoogleOrEmail = async (
    user: UserRow,
    authMethod: "google" | "email_password",
    emailFactorVerified: boolean
  ) => {
    const sessionId = generateId("ses");
    const expiresAtMs = Date.now() + SESSION_TTL_MS;
    const isVerifiedNow = authMethod === "google" || emailFactorVerified;
    const jwt = signSessionJwt(
      { sub: user.authUid, sid: sessionId, mfa: isVerifiedNow, exp: Math.floor(expiresAtMs / 1000) },
      config.sessionSecret
    );
    const session = db.createSession({
      sessionId,
      authUid: user.authUid,
      tokenHash: sha256Hex(jwt),
      authMethod,
      emailFactorVerified: isVerifiedNow,
      phoneFactorVerified: user.phoneVerified,
      expiresAtMs
    });

    const nextStep = computeNextStep(user, session);
    if (nextStep === "VERIFY_EMAIL") {
      const challenge = await issueEmailChallengeForUser(user);
      return buildAuthPayload(config, user, session, jwt, { challenge });
    }
    return buildAuthPayload(config, user, session, jwt);
  };

  // --- Public Routes ---
  app.get("/health", (c) =>
    c.json({
      ok: true,
      service: "bandpilot-bff",
      database: "sqlite",
      paywallEnabled: false
    })
  );

  app.get("/api/auth/config", (c) =>
    c.json({
      paywallEnabled: false,
      googleOAuthConfigured: Boolean(config.googleClientId && config.googleClientSecret),
      devLocalAuthEnabled: config.allowDevLocalAuth,
      mfaPolicy: "SINGLE_PRIMARY_METHOD_WITH_OPTIONAL_RECOVERY"
    })
  );

  app.post("/api/auth/register", async (c) => {
    const body = (await c.req.json().catch(() => null)) as {
      name?: string;
      email?: string;
      password?: string;
    } | null;
    const cleanName = body?.name?.trim() || "";
    const cleanEmail = body?.email ? normalizeEmail(body.email) : "";
    const password = body?.password || "";

    if (cleanName.length < 2) {
      return c.json({ error: "Full name must be at least 2 characters." }, 400);
    }
    if (!isValidEmail(cleanEmail)) {
      return c.json({ error: "Enter a valid email address." }, 400);
    }
    if (password.length < 6) {
      return c.json({ error: "Password must be at least 6 characters." }, 400);
    }
    if (db.findUserByEmail(cleanEmail)) {
      return c.json({ error: "An account with this email already exists. Sign in instead.", errorCode: "EMAIL_EXISTS" }, 409);
    }

    const user = db.createUser({
      authUid: generateAuthUid(),
      displayName: cleanName,
      primaryEmail: cleanEmail,
      emailVerified: false,
      passwordHash: hashPassword(password)
    });

    const payload = await beginSessionAfterPrimaryGoogleOrEmail(user, "email_password", false);
    return c.json(payload, 201);
  });

  app.post("/api/auth/login/email", async (c) => {
    const body = (await c.req.json().catch(() => null)) as { email?: string; password?: string } | null;
    const cleanEmail = body?.email ? normalizeEmail(body.email) : "";
    const password = body?.password || "";
    if (!isValidEmail(cleanEmail) || !password) {
      return c.json({ error: "Valid email and password are required." }, 400);
    }
    const user = db.findUserByEmail(cleanEmail);
    if (!user || !user.passwordHash || !verifyPassword(password, user.passwordHash)) {
      return c.json({ error: "Invalid email or password.", errorCode: "INVALID_CREDENTIALS" }, 401);
    }

    const payload = await beginSessionAfterPrimaryGoogleOrEmail(user, "email_password", user.emailVerified);
    return c.json(payload);
  });

  // Google Sign-In via ID Token (if client uses Google ID) or BFF OAuth PKCE ticket exchange
  app.post("/api/auth/login/google", async (c) => {
    const body = (await c.req.json().catch(() => null)) as { idToken?: string } | null;
    if (!body?.idToken) {
      return c.json({ error: "Google idToken is required." }, 400);
    }
    let profile;
    try {
      profile = await verifyGoogleIdTokenOnServer(config, body.idToken);
    } catch (err) {
      return c.json({ error: (err as Error).message, errorCode: "GOOGLE_AUTH_FAILED" }, 401);
    }

    let user = db.findUserByGoogleSub(profile.googleSub) ?? db.findUserByEmail(profile.email);
    if (!user) {
      user = db.createUser({
        authUid: generateAuthUid(),
        displayName: profile.displayName,
        primaryEmail: profile.email,
        emailVerified: true,
        googleSub: profile.googleSub,
        avatarDataUrl: profile.avatarUrl
      });
    } else {
      user = db.attachGoogleIdentity(user.authUid, profile.googleSub, profile.displayName, profile.avatarUrl);
    }

    const payload = await beginSessionAfterPrimaryGoogleOrEmail(user, "google", true);
    return c.json(payload);
  });

  app.get("/api/auth/google/start", (c) => {
    const redirectUri = c.req.query("redirect_uri") || "bandpilot://auth/callback";
    const linkToken = c.req.query("link_token")?.trim() || "";
    if (!redirectUri.startsWith("bandpilot://auth/callback")) {
      return c.json({ error: "Invalid redirect_uri." }, 400);
    }
    const origin = config.publicOrigin || new URL(c.req.url).origin;
    const serverCallbackUrl = `${origin}/api/auth/google/callback`;

    if (config.googleClientId && config.googleClientSecret) {
      const statePayload = linkToken ? `link:${linkToken}` : generateOpaqueToken(16);
      const googleAuthUrl = new URL("https://accounts.google.com/o/oauth2/v2/auth");
      googleAuthUrl.searchParams.set("client_id", config.googleClientId);
      googleAuthUrl.searchParams.set("redirect_uri", serverCallbackUrl);
      googleAuthUrl.searchParams.set("response_type", "code");
      googleAuthUrl.searchParams.set("scope", "openid email profile");
      googleAuthUrl.searchParams.set("prompt", "select_account");
      googleAuthUrl.searchParams.set("state", statePayload);
      return c.redirect(googleAuthUrl.toString());
    }

    if (!config.allowDevLocalAuth) {
      return c.json({ error: "Google OAuth is not configured on this server." }, 503);
    }

    const isLinking = Boolean(linkToken);
    const heading = isLinking ? "Link Google Account" : "Google Sign-In (BFF Local OAuth)";
    const hiddenLinkField = isLinking
      ? `<input type="hidden" name="link_token" value="${linkToken.replace(/"/g, "")}" />`
      : "";
    const html = `<!doctype html>
<html>
<head>
  <meta name="viewport" content="width=device-width,initial-scale=1"/>
  <title>Abend · Google Sign-In</title>
  <style>
    body { background:#000000; color:#FFFFFF; font-family:system-ui,-apple-system,sans-serif; margin:0; padding:24px; display:flex; justify-content:center; align-items:center; min-height:100vh; box-sizing:border-box; }
    .card { width:100%; max-width:420px; background:#1F1F20; border:none; border-radius:24px; padding:24px; }
    h1 { margin:0 0 8px; font-size:20px; }
    p { margin:0 0 16px; color:#8E8E93; font-size:14px; line-height:1.45; }
    input { width:100%; box-sizing:border-box; padding:12px 14px; border-radius:14px; border:none; background:#141416; color:#FFFFFF; margin-bottom:10px; font-size:15px; outline:none; }
    button { width:100%; padding:14px; border:none; border-radius:999px; background:#000000; color:#C7FF21; font-weight:700; font-size:15px; cursor:pointer; }
  </style>
</head>
<body>
  <div class="card">
    <h1>${heading}</h1>
    <p>Hosted by your local Abend BFF because <code>GOOGLE_CLIENT_ID</code> is unset. Signs in and attaches a persistent Auth UID.</p>
    <form method="GET" action="/api/auth/google/dev-complete">
      ${hiddenLinkField}
      <input type="text" name="name" placeholder="Full Name" value="Alex Mercer" required />
      <input type="email" name="email" placeholder="Google Email" value="alex.mercer@gmail.com" required />
      <button type="submit">${isLinking ? "Link Google to Abend" : "Continue to Abend"}</button>
    </form>
  </div>
</body>
</html>`;
    return c.html(html);
  });

  app.get("/api/auth/google/dev-complete", (c) => {
    if (!config.allowDevLocalAuth) {
      return c.json({ error: "Disabled outside local dev mode." }, 403);
    }
    const email = normalizeEmail(c.req.query("email") || "");
    const displayName = (c.req.query("name") || "").trim() || email.split("@")[0] || "Learner";
    const linkToken = c.req.query("link_token")?.trim() || "";
    if (!isValidEmail(email)) {
      return c.json({ error: "Valid email required." }, 400);
    }
    const linkAuthUid = linkToken ? db.consumeOauthLinkIntent(linkToken) : null;
    if (linkToken && !linkAuthUid) {
      return c.redirect("bandpilot://auth/callback?error=expired_link_intent");
    }
    const ticket = generateOpaqueToken(24);
    db.saveOauthTicket({
      ticket,
      googleSub: `dev_google_${sha256Hex(email).slice(0, 20)}`,
      email,
      displayName,
      avatarUrl: null,
      linkAuthUid
    });
    return c.redirect(`bandpilot://auth/callback?ticket=${encodeURIComponent(ticket)}`);
  });

  app.get("/api/auth/google/callback", async (c) => {
    const code = c.req.query("code");
    const state = c.req.query("state") || "";
    if (!code) {
      return c.redirect("bandpilot://auth/callback?error=missing_code");
    }
    const origin = config.publicOrigin || new URL(c.req.url).origin;
    try {
      const profile = await exchangeGoogleAuthCodeOnServer(config, code, `${origin}/api/auth/google/callback`);
      const linkToken = state.startsWith("link:") ? state.slice(5) : "";
      const linkAuthUid = linkToken ? db.consumeOauthLinkIntent(linkToken) : null;
      if (linkToken && !linkAuthUid) {
        return c.redirect("bandpilot://auth/callback?error=expired_link_intent");
      }
      const ticket = generateOpaqueToken(24);
      db.saveOauthTicket({
        ticket,
        googleSub: profile.googleSub,
        email: profile.email,
        displayName: profile.displayName,
        avatarUrl: profile.avatarUrl,
        linkAuthUid
      });
      return c.redirect(`bandpilot://auth/callback?ticket=${encodeURIComponent(ticket)}`);
    } catch {
      return c.redirect("bandpilot://auth/callback?error=oauth_exchange_failed");
    }
  });

  app.post("/api/auth/google/exchange", async (c) => {
    const body = (await c.req.json().catch(() => null)) as { ticket?: string } | null;
    if (!body?.ticket) {
      return c.json({ error: "Missing OAuth ticket." }, 400);
    }
    const resolved = db.consumeOauthTicket(body.ticket);
    if (!resolved) {
      return c.json({ error: "Expired or invalid Google OAuth ticket." }, 401);
    }

    if (resolved.linkAuthUid) {
      const targetUser = db.findUserByAuthUid(resolved.linkAuthUid);
      if (!targetUser) {
        return c.json({ error: "Target user account not found." }, 404);
      }
      const existingGoogleOwner = db.findUserByGoogleSub(resolved.googleSub);
      if (existingGoogleOwner && existingGoogleOwner.authUid !== targetUser.authUid) {
        return c.json(
          {
            error: "This Google account is already linked to a different Abend account.",
            errorCode: "GOOGLE_ALREADY_LINKED"
          },
          409
        );
      }
      const existingEmailOwner = db.findUserByEmail(resolved.email);
      if (existingEmailOwner && existingEmailOwner.authUid !== targetUser.authUid) {
        return c.json(
          {
            error: "This Google email belongs to a different Abend account.",
            errorCode: "GOOGLE_ALREADY_LINKED"
          },
          409
        );
      }
      const updatedUser = db.attachGoogleIdentity(
        targetUser.authUid,
        resolved.googleSub,
        resolved.displayName,
        resolved.avatarUrl,
        resolved.email
      );
      const payload = await beginSessionAfterPrimaryGoogleOrEmail(updatedUser, "google", true);
      return c.json(payload);
    }

    let user = db.findUserByGoogleSub(resolved.googleSub) ?? db.findUserByEmail(resolved.email);
    if (!user) {
      user = db.createUser({
        authUid: generateAuthUid(),
        displayName: resolved.displayName,
        primaryEmail: resolved.email,
        emailVerified: true,
        googleSub: resolved.googleSub,
        avatarDataUrl: resolved.avatarUrl
      });
    } else {
      user = db.attachGoogleIdentity(
        user.authUid,
        resolved.googleSub,
        resolved.displayName,
        resolved.avatarUrl,
        resolved.email
      );
    }
    const payload = await beginSessionAfterPrimaryGoogleOrEmail(user, "google", true);
    return c.json(payload);
  });

  // Standalone Phone OTP Sign-In / Sign-Up (only 1 auth method needed)
  app.post("/api/auth/login/phone/start", async (c) => {
    const body = (await c.req.json().catch(() => null)) as { phone?: string } | null;
    const phoneE164 = body?.phone ? normalizePhoneE164(body.phone) : null;
    if (!phoneE164) {
      return c.json({ error: "Enter a valid phone number with country code (e.g. +14155552671)." }, 400);
    }
    const challengeId = generateId("chl");
    const code = generateOtpCode();
    db.createPhoneLoginChallenge({
      challengeId,
      phoneE164,
      codeHash: hashOtpCode(challengeId, code, config.sessionSecret),
      ttlMs: CHALLENGE_TTL_MS
    });
    const dispatched = await dispatchPhoneSmsOtp(config, phoneE164, code);
    return c.json({
      challengeId,
      maskedPhone: maskPhone(phoneE164),
      devPreviewCode: dispatched.devPreviewCode
    });
  });

  app.post("/api/auth/login/phone/verify", async (c) => {
    const body = (await c.req.json().catch(() => null)) as {
      challengeId?: string;
      phone?: string;
      code?: string;
    } | null;
    const phoneE164 = body?.phone ? normalizePhoneE164(body.phone) : null;
    const code = body?.code?.trim() || "";
    if (!phoneE164 || code.length !== 6) {
      return c.json({ error: "Phone number and 6-digit OTP code are required." }, 400);
    }
    const challenge = body?.challengeId
      ? db.findPhoneLoginChallengeById(body.challengeId)
      : db.findLatestPendingPhoneLoginChallenge(phoneE164);
    if (
      !challenge ||
      challenge.phoneE164 !== phoneE164 ||
      challenge.consumedAtMs !== null ||
      challenge.expiresAtMs <= Date.now()
    ) {
      return c.json({ error: "OTP challenge expired or invalid. Request a new code." }, 400);
    }
    if (challenge.attempts >= challenge.maxAttempts) {
      return c.json({ error: "Too many failed OTP attempts. Request a new code." }, 429);
    }
    db.incrementPhoneLoginChallengeAttempt(challenge.challengeId);
    if (hashOtpCode(challenge.challengeId, code, config.sessionSecret) !== challenge.codeHash) {
      return c.json({ error: "Incorrect SMS OTP code." }, 400);
    }
    db.consumePhoneLoginChallenge(challenge.challengeId);

    let user = db.findUserByPhone(phoneE164);
    if (!user) {
      user = db.createUser({
        authUid: generateAuthUid(),
        displayName: "Abend Learner",
        primaryEmail: null,
        emailVerified: false,
        phoneE164,
        phoneVerified: true
      });
    } else if (!user.phoneVerified) {
      user = db.linkVerifiedPhone(user.authUid, phoneE164);
    }

    const sessionId = generateId("ses");
    const expiresAtMs = Date.now() + SESSION_TTL_MS;
    const jwt = signSessionJwt(
      { sub: user.authUid, sid: sessionId, mfa: true, exp: Math.floor(expiresAtMs / 1000) },
      config.sessionSecret
    );
    const session = db.createSession({
      sessionId,
      authUid: user.authUid,
      tokenHash: sha256Hex(jwt),
      authMethod: "phone_otp",
      emailFactorVerified: user.emailVerified,
      phoneFactorVerified: true,
      expiresAtMs
    });
    return c.json(buildAuthPayload(config, user, session, jwt));
  });

  // --- Verification & Post-Sign-In Secondary Linking Routes ---
  app.get("/api/auth/me", requirePreAuth, (c) => {
    const user = c.get("authUser");
    const session = c.get("authSession");
    const rawToken = c.req.header("Authorization")!.slice(7).trim();
    return c.json(buildAuthPayload(config, user, session, rawToken));
  });

  app.post("/api/auth/google/link-start", requireVerifiedMfa, (c) => {
    const user = c.get("authUser");
    const linkToken = generateOpaqueToken(20);
    db.saveOauthLinkIntent(linkToken, user.authUid);
    const origin = config.publicOrigin || new URL(c.req.url).origin;
    const authorizeUrl = `${origin}/api/auth/google/start?redirect_uri=${encodeURIComponent(
      "bandpilot://auth/callback"
    )}&link_token=${encodeURIComponent(linkToken)}`;
    return c.json({ authorizeUrl });
  });

  app.post("/api/auth/email/send", requirePreAuth, async (c) => {
    const user = c.get("authUser");
    const body = (await c.req.json().catch(() => null)) as { email?: string } | null;
    const requestedEmail = body?.email ? normalizeEmail(body.email) : user.primaryEmail;
    if (!requestedEmail || !isValidEmail(requestedEmail)) {
      return c.json({ error: "Enter a valid email address." }, 400);
    }
    const existingOwner = db.findUserByEmail(requestedEmail);
    if (existingOwner && existingOwner.authUid !== user.authUid && existingOwner.emailVerified) {
      return c.json(
        {
          error: "This email address is already linked to a different Abend account.",
          errorCode: "EMAIL_ALREADY_LINKED"
        },
        409
      );
    }
    const challenge = await issueEmailChallengeForUser(user, requestedEmail);
    return c.json(challenge);
  });

  app.post("/api/auth/email/verify", requirePreAuth, async (c) => {
    const user = c.get("authUser");
    const session = c.get("authSession");
    const body = (await c.req.json().catch(() => null)) as { challengeId?: string; code?: string } | null;
    const code = body?.code?.trim() || "";
    if (code.length !== 6) {
      return c.json({ error: "Enter the 6-digit email verification code." }, 400);
    }
    const challenge = body?.challengeId
      ? db.findLatestChallengeById(body.challengeId)
      : db.findLatestPendingChallenge(user.authUid, "email");
    if (
      !challenge ||
      challenge.authUid !== user.authUid ||
      challenge.channel !== "email" ||
      challenge.consumedAtMs !== null ||
      challenge.expiresAtMs <= Date.now()
    ) {
      return c.json({ error: "Email verification code expired. Tap Resend Code." }, 400);
    }
    if (challenge.attempts >= challenge.maxAttempts) {
      return c.json({ error: "Too many incorrect codes. Request a new verification email." }, 429);
    }
    db.incrementChallengeAttempt(challenge.challengeId);
    if (hashOtpCode(challenge.challengeId, code, config.sessionSecret) !== challenge.codeHash) {
      return c.json({ error: "Incorrect email verification code." }, 400);
    }
    const existingOwner = db.findUserByEmail(challenge.destination);
    if (existingOwner && existingOwner.authUid !== user.authUid && existingOwner.emailVerified) {
      return c.json({ error: "Email address is already linked to another user." }, 409);
    }
    db.consumeChallenge(challenge.challengeId);
    const updatedUser = db.markEmailVerified(user.authUid, challenge.destination);

    const upgradedToken = signSessionJwt(
      {
        sub: updatedUser.authUid,
        sid: session.sessionId,
        mfa: true,
        exp: Math.floor(session.expiresAtMs / 1000)
      },
      config.sessionSecret
    );
    const updatedSession = db.updateSessionFactors(
      session.sessionId,
      sha256Hex(upgradedToken),
      true,
      session.phoneFactorVerified
    );

    return c.json(buildAuthPayload(config, updatedUser, updatedSession, upgradedToken));
  });

  app.post("/api/auth/phone/send", requirePreAuth, async (c) => {
    const user = c.get("authUser");
    const body = (await c.req.json().catch(() => null)) as { phone?: string } | null;
    const requestedPhone = body?.phone ? normalizePhoneE164(body.phone) : user.phoneE164;
    if (!requestedPhone) {
      return c.json({ error: "Enter a valid phone number with country code (e.g. +14155552671)." }, 400);
    }
    const existingOwner = db.findUserByPhone(requestedPhone);
    if (existingOwner && existingOwner.authUid !== user.authUid && existingOwner.phoneVerified) {
      return c.json(
        {
          error: "This phone number is already linked to a different Abend account.",
          errorCode: "PHONE_ALREADY_LINKED"
        },
        409
      );
    }
    const purpose = user.phoneVerified && user.phoneE164 === requestedPhone ? "mfa_phone_login" : "link_phone";
    const challenge = await issuePhoneChallengeForUser(user.authUid, requestedPhone, purpose);
    return c.json(challenge);
  });

  app.post("/api/auth/phone/verify", requirePreAuth, async (c) => {
    const user = c.get("authUser");
    const session = c.get("authSession");
    const body = (await c.req.json().catch(() => null)) as {
      challengeId?: string;
      phone?: string;
      code?: string;
    } | null;
    const code = body?.code?.trim() || "";
    if (code.length !== 6) {
      return c.json({ error: "Enter the 6-digit SMS OTP code." }, 400);
    }
    const challenge = body?.challengeId
      ? db.findLatestChallengeById(body.challengeId)
      : db.findLatestPendingChallenge(user.authUid, "phone_sms");
    if (
      !challenge ||
      challenge.authUid !== user.authUid ||
      challenge.channel !== "phone_sms" ||
      challenge.consumedAtMs !== null ||
      challenge.expiresAtMs <= Date.now()
    ) {
      return c.json({ error: "SMS OTP code expired or invalid. Tap Resend Code." }, 400);
    }
    if (body?.phone) {
      const normalized = normalizePhoneE164(body.phone);
      if (normalized && normalized !== challenge.destination) {
        return c.json({ error: "Phone number does not match active OTP challenge." }, 400);
      }
    }
    if (challenge.attempts >= challenge.maxAttempts) {
      return c.json({ error: "Too many failed SMS codes. Request a new OTP." }, 429);
    }
    db.incrementChallengeAttempt(challenge.challengeId);
    if (hashOtpCode(challenge.challengeId, code, config.sessionSecret) !== challenge.codeHash) {
      return c.json({ error: "Incorrect SMS OTP code." }, 400);
    }
    const existingOwner = db.findUserByPhone(challenge.destination);
    if (existingOwner && existingOwner.authUid !== user.authUid && existingOwner.phoneVerified) {
      return c.json({ error: "Phone number is already linked to another user." }, 409);
    }

    db.consumeChallenge(challenge.challengeId);
    const updatedUser = db.linkVerifiedPhone(user.authUid, challenge.destination);
    const upgradedToken = signSessionJwt(
      {
        sub: updatedUser.authUid,
        sid: session.sessionId,
        mfa: true,
        exp: Math.floor(session.expiresAtMs / 1000)
      },
      config.sessionSecret
    );
    const updatedSession = db.updateSessionFactors(
      session.sessionId,
      sha256Hex(upgradedToken),
      session.emailFactorVerified,
      true
    );
    return c.json(buildAuthPayload(config, updatedUser, updatedSession, upgradedToken));
  });

  app.post("/api/auth/logout", requirePreAuth, (c) => {
    db.revokeSession(c.get("authSession").sessionId);
    return c.json({ ok: true });
  });

  // --- Helper: Build Verified User Bootstrap State ---
  function buildBootstrapPayload(authUid: string) {
    const user = db.findUserByAuthUid(authUid)!;
    const settings = db.getSettings(authUid);
    const attempts = db.listAttempts(authUid, 100);
    const mistakes = db.listMistakes(authUid);
    const persistedBefore = db.getPersistedAwards(authUid);
    const initialSummary = buildDashboardSummary(
      attempts,
      mistakes,
      persistedBefore.unlocked,
      persistedBefore.acknowledged
    );
    db.syncAwardUnlocks(authUid, initialSummary.rewardsState.rewards);
    const persistedAfter = db.getPersistedAwards(authUid);
    const dashboard = buildDashboardSummary(
      attempts,
      mistakes,
      persistedAfter.unlocked,
      persistedAfter.acknowledged
    );
    return {
      user: serializeUser(user),
      settings: {
        targetBand: settings.targetBand,
        isDarkTheme: settings.isDarkTheme,
        soundEffectsEnabled: settings.soundEffectsEnabled
      },
      entitlement: {
        paywallEnabled: false,
        allSessionsUnlocked: true
      },
      dashboard,
      attempts,
      mistakes
    };
  }

  // --- Strictly Protected BFF Routes (Requires Verified Auth + MFA Token) ---
  app.get("/api/bootstrap", requireVerifiedMfa, (c) => {
    const user = c.get("authUser");
    return c.json(buildBootstrapPayload(user.authUid));
  });

  app.get("/api/prompts", requireVerifiedMfa, (c) =>
    c.json({
      writingPrompts: db.listWritingPrompts(),
      speakingPrompts: db.listSpeakingPrompts()
    })
  );

  app.post("/api/sessions/grade", requireVerifiedMfa, async (c) => {
    const user = c.get("authUser");
    const body = (await c.req.json().catch(() => null)) as {
      module?: ExamModule;
      promptId?: string;
      responseText?: string;
      durationSeconds?: number;
    } | null;

    if (
      !body ||
      (body.module !== "WRITING_TASK_1" && body.module !== "WRITING_TASK_2" && body.module !== "SPEAKING")
    ) {
      return c.json({ error: "Invalid exam module." }, 400);
    }
    if (!body.promptId || typeof body.promptId !== "string") {
      return c.json({ error: "promptId is required." }, 400);
    }
    const cleanResponse = typeof body.responseText === "string" ? body.responseText.trim() : "";
    if (cleanResponse.length < 15) {
      return c.json({ error: "Response must be at least 15 characters." }, 400);
    }
    if (cleanResponse.length > 12_000) {
      return c.json({ error: "Response exceeds 12,000 character maximum." }, 400);
    }

    const durationSeconds = Math.max(1, Math.round(body.durationSeconds ?? 1));
    let graded;
    try {
      graded = await gradeSessionOnServer(config, db, body.module, body.promptId, cleanResponse, durationSeconds);
    } catch (err) {
      const code = (err as Error).message;
      if (code === "INVALID_PROMPT") {
        return c.json({ error: "Unknown promptId for requested module." }, 400);
      }
      if (code === "AI_PROVIDER_UNCONFIGURED") {
        return c.json(
          {
            error: "GEMINI_API_KEY is not configured on the BFF server. Set GEMINI_API_KEY to enable live AI grading.",
            errorCode: "AI_PROVIDER_UNCONFIGURED"
          },
          503
        );
      }
      if (code === "AI_UPSTREAM_RATE_LIMITED") {
        return c.json({ error: "Gemini rate limit reached. Please retry shortly.", errorCode: "AI_RATE_LIMITED" }, 429);
      }
      return c.json({ error: "Upstream AI grading service failed. Your draft is safe—please retry.", errorCode: "AI_UPSTREAM_ERROR" }, 502);
    }

    const savedAttempt = db.insertAttempt({
      authUid: user.authUid,
      module: body.module,
      promptId: body.promptId,
      promptTitle: graded.promptTitle,
      responseText: cleanResponse,
      wordCount: graded.wordCount,
      durationSeconds,
      grade: graded.grade
    });

    const bootstrap = buildBootstrapPayload(user.authUid);
    return c.json({
      attempt: savedAttempt,
      gradingSource: graded.source,
      bootstrap
    });
  });

  app.get("/api/attempts/:attemptId", requireVerifiedMfa, (c) => {
    const user = c.get("authUser");
    const id = Number.parseInt(c.req.param("attemptId") || "", 10);
    if (!Number.isFinite(id)) {
      return c.json({ error: "Invalid attempt ID." }, 400);
    }
    const attempt = db.getAttemptById(user.authUid, id);
    if (!attempt) {
      return c.json({ error: "Attempt not found." }, 404);
    }
    return c.json({ attempt });
  });

  app.post("/api/mistakes", requireVerifiedMfa, async (c) => {
    const user = c.get("authUser");
    const body = (await c.req.json().catch(() => null)) as {
      attemptId?: number;
      module?: ExamModule;
      criterionLabel?: string;
      originalText?: string;
      upgradedBand8Text?: string;
      reason?: string;
    } | null;
    if (!body?.originalText || !body?.upgradedBand8Text || typeof body.attemptId !== "number") {
      return c.json({ error: "Invalid mistake log payload." }, 400);
    }
    const inserted = db.saveMistake({
      authUid: user.authUid,
      attemptId: body.attemptId,
      module: body.module || "WRITING_TASK_2",
      criterionLabel: body.criterionLabel || "Band 8+ Rewrite",
      originalText: body.originalText,
      upgradedBand8Text: body.upgradedBand8Text,
      reason: body.reason || ""
    });
    return c.json({ inserted, bootstrap: buildBootstrapPayload(user.authUid) });
  });

  app.post("/api/mistakes/bulk", requireVerifiedMfa, async (c) => {
    const user = c.get("authUser");
    const body = (await c.req.json().catch(() => null)) as {
      attemptId?: number;
      module?: ExamModule;
      upgrades?: Array<{ original: string; upgraded_band_8: string; reason: string }>;
    } | null;
    if (typeof body?.attemptId !== "number" || !Array.isArray(body.upgrades)) {
      return c.json({ error: "Invalid bulk mistake log payload." }, 400);
    }
    let insertedCount = 0;
    for (const u of body.upgrades) {
      if (u?.original && u?.upgraded_band_8) {
        const added = db.saveMistake({
          authUid: user.authUid,
          attemptId: body.attemptId,
          module: body.module || "WRITING_TASK_2",
          criterionLabel: "Band 8+ Rewrite",
          originalText: u.original,
          upgradedBand8Text: u.upgraded_band_8,
          reason: u.reason || ""
        });
        if (added) insertedCount += 1;
      }
    }
    return c.json({ insertedCount, bootstrap: buildBootstrapPayload(user.authUid) });
  });

  app.delete("/api/mistakes/:id", requireVerifiedMfa, (c) => {
    const user = c.get("authUser");
    const id = Number.parseInt(c.req.param("id") || "", 10);
    if (!Number.isFinite(id)) {
      return c.json({ error: "Invalid mistake ID." }, 400);
    }
    db.deleteMistake(user.authUid, id);
    return c.json({ ok: true, bootstrap: buildBootstrapPayload(user.authUid) });
  });

  app.post("/api/awards/:awardId/acknowledge", requireVerifiedMfa, (c) => {
    const user = c.get("authUser");
    const awardId = c.req.param("awardId");
    if (!awardId) {
      return c.json({ error: "Missing awardId." }, 400);
    }
    db.acknowledgeAward(user.authUid, awardId);
    return c.json({ ok: true, bootstrap: buildBootstrapPayload(user.authUid) });
  });

  app.put("/api/settings", requireVerifiedMfa, async (c) => {
    const user = c.get("authUser");
    const body = (await c.req.json().catch(() => null)) as {
      targetBand?: number;
      isDarkTheme?: boolean;
      soundEffectsEnabled?: boolean;
    } | null;
    if (!body) {
      return c.json({ error: "Settings payload required." }, 400);
    }
    db.updateSettings(user.authUid, body);
    return c.json(buildBootstrapPayload(user.authUid));
  });

  app.put("/api/profile", requireVerifiedMfa, async (c) => {
    const user = c.get("authUser");
    const body = (await c.req.json().catch(() => null)) as {
      displayName?: string;
      avatarDataUrl?: string | null;
      clearAvatar?: boolean;
    } | null;
    const cleanName = body?.displayName?.trim() || user.displayName;
    if (cleanName.length < 2) {
      return c.json({ error: "Display name must be at least 2 characters." }, 400);
    }
    const nextAvatar = body?.clearAvatar ? null : body?.avatarDataUrl;
    db.updateUserProfile(user.authUid, cleanName, nextAvatar);
    return c.json(buildBootstrapPayload(user.authUid));
  });

  app.delete("/api/user/study-data", requireVerifiedMfa, (c) => {
    const user = c.get("authUser");
    db.clearStudyData(user.authUid);
    return c.json(buildBootstrapPayload(user.authUid));
  });

  return app;
}
