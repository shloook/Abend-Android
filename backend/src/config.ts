import { resolve } from "node:path";

export interface BffConfig {
  port: number;
  nodeEnv: string;
  dbPath: string;
  databaseUrl: string | undefined;
  sessionSecret: string;
  geminiApiKey: string | undefined;
  geminiModel: string;
  googleClientId: string | undefined;
  googleClientSecret: string | undefined;
  publicOrigin: string | undefined;
  resendApiKey: string | undefined;
  emailFrom: string;
  twilioAccountSid: string | undefined;
  twilioAuthToken: string | undefined;
  twilioFromNumber: string | undefined;
  allowDevLocalAuth: boolean;
  exposeDevOtpPreview: boolean;
  rateLimitMaxPerMinute: number;
}

export function loadConfig(env: NodeJS.ProcessEnv = process.env): BffConfig {
  const nodeEnv = env.NODE_ENV || "development";
  const isProd = nodeEnv === "production";
  const rawSecret = env.BFF_SESSION_SECRET?.trim();
  if (isProd && (!rawSecret || rawSecret.length < 32 || rawSecret.startsWith("change-me"))) {
    throw new Error("BFF_SESSION_SECRET must be at least 32 random characters in production.");
  }

  return {
    port: Number.parseInt(env.PORT || "8787", 10) || 8787,
    nodeEnv,
    dbPath: env.DB_PATH || resolve(process.cwd(), "data", "bandpilot-bff.db"),
    databaseUrl: env.DATABASE_URL?.trim() || undefined,
    sessionSecret: rawSecret || "bandpilot-local-dev-session-secret-only-change-in-prod",
    geminiApiKey: env.GEMINI_API_KEY?.trim() || undefined,
    geminiModel: env.GEMINI_MODEL?.trim() || "gemini-2.5-flash-lite",
    googleClientId: env.GOOGLE_CLIENT_ID?.trim() || undefined,
    googleClientSecret: env.GOOGLE_CLIENT_SECRET?.trim() || undefined,
    publicOrigin: env.BFF_PUBLIC_ORIGIN?.trim() || undefined,
    resendApiKey: env.RESEND_API_KEY?.trim() || undefined,
    emailFrom: env.EMAIL_FROM?.trim() || "BandPilot <no-reply@bandpilot.local>",
    twilioAccountSid: env.TWILIO_ACCOUNT_SID?.trim() || undefined,
    twilioAuthToken: env.TWILIO_AUTH_TOKEN?.trim() || undefined,
    twilioFromNumber: env.TWILIO_FROM_NUMBER?.trim() || undefined,
    allowDevLocalAuth: !isProd && (env.ALLOW_DEV_LOCAL_AUTH ?? "true") === "true",
    exposeDevOtpPreview: !isProd && (env.EXPOSE_DEV_OTP_PREVIEW ?? "true") === "true",
    rateLimitMaxPerMinute: Math.max(5, Number.parseInt(env.RATE_LIMIT_MAX_PER_MINUTE || "30", 10) || 30)
  };
}
