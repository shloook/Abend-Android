import type { BffConfig } from "../config.ts";

export interface OtpDispatchResult {
  delivered: boolean;
  provider: "resend" | "twilio" | "dev_console";
  devPreviewCode?: string;
}

export interface VerifiedGoogleProfile {
  googleSub: string;
  email: string;
  displayName: string;
  avatarUrl: string | null;
}

export async function dispatchEmailVerificationCode(
  config: BffConfig,
  email: string,
  code: string
): Promise<OtpDispatchResult> {
  if (config.resendApiKey) {
    const res = await fetch("https://api.resend.com/emails", {
      method: "POST",
      headers: {
        Authorization: `Bearer ${config.resendApiKey}`,
        "Content-Type": "application/json"
      },
      body: JSON.stringify({
        from: config.emailFrom,
        to: [email],
        subject: "BandPilot verification code",
        text: `Your BandPilot verification code is ${code}. It expires in 10 minutes.`
      })
    });
    if (!res.ok) {
      const detail = await res.text().catch(() => "");
      throw new Error(`Email delivery failed (${res.status}): ${detail.slice(0, 180)}`);
    }
    return { delivered: true, provider: "resend" };
  }

  if (!config.allowDevLocalAuth) {
    throw new Error("RESEND_API_KEY is required in production for email OTP delivery.");
  }

  console.info(`[BandPilot BFF][DEV EMAIL OTP] to=${email} code=${code}`);
  return {
    delivered: true,
    provider: "dev_console",
    devPreviewCode: config.exposeDevOtpPreview ? code : undefined
  };
}

export async function dispatchPhoneSmsOtp(
  config: BffConfig,
  phoneE164: string,
  code: string
): Promise<OtpDispatchResult> {
  if (config.twilioAccountSid && config.twilioAuthToken && config.twilioFromNumber) {
    const endpoint = `https://api.twilio.com/2010-04-01/Accounts/${encodeURIComponent(
      config.twilioAccountSid
    )}/Messages.json`;
    const auth = Buffer.from(`${config.twilioAccountSid}:${config.twilioAuthToken}`).toString("base64");
    const form = new URLSearchParams({
      To: phoneE164,
      From: config.twilioFromNumber,
      Body: `Your BandPilot IELTS verification code is ${code}. It expires in 5 minutes.`
    });
    const res = await fetch(endpoint, {
      method: "POST",
      headers: {
        Authorization: `Basic ${auth}`,
        "Content-Type": "application/x-www-form-urlencoded"
      },
      body: form.toString()
    });
    if (!res.ok) {
      const detail = await res.text().catch(() => "");
      throw new Error(`SMS delivery failed (${res.status}): ${detail.slice(0, 180)}`);
    }
    return { delivered: true, provider: "twilio" };
  }

  if (!config.allowDevLocalAuth) {
    throw new Error("Twilio credentials are required in production for phone SMS OTP delivery.");
  }

  console.info(`[BandPilot BFF][DEV SMS OTP] to=${phoneE164} code=${code}`);
  return {
    delivered: true,
    provider: "dev_console",
    devPreviewCode: config.exposeDevOtpPreview ? code : undefined
  };
}

export async function verifyGoogleIdTokenOnServer(
  config: BffConfig,
  idToken: string
): Promise<VerifiedGoogleProfile> {
  const res = await fetch(
    `https://oauth2.googleapis.com/tokeninfo?id_token=${encodeURIComponent(idToken)}`
  );
  if (!res.ok) {
    throw new Error("Google ID token verification failed.");
  }
  const claims = (await res.json()) as {
    sub?: string;
    email?: string;
    email_verified?: string | boolean;
    name?: string;
    picture?: string;
    aud?: string;
  };
  if (config.googleClientId && claims.aud !== config.googleClientId) {
    throw new Error("Google token audience mismatch.");
  }
  const verifiedEmail = claims.email_verified === true || claims.email_verified === "true";
  if (!claims.sub || !claims.email || !verifiedEmail) {
    throw new Error("Google account email is missing or unverified.");
  }
  return {
    googleSub: claims.sub,
    email: claims.email.trim().toLowerCase(),
    displayName: claims.name?.trim() || claims.email.split("@")[0] || "Learner",
    avatarUrl: claims.picture ?? null
  };
}

export async function exchangeGoogleAuthCodeOnServer(
  config: BffConfig,
  code: string,
  redirectUri: string
): Promise<VerifiedGoogleProfile> {
  if (!config.googleClientId || !config.googleClientSecret) {
    throw new Error("Google OAuth client credentials are not configured on BFF.");
  }
  const tokenRes = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      code,
      client_id: config.googleClientId,
      client_secret: config.googleClientSecret,
      redirect_uri: redirectUri,
      grant_type: "authorization_code"
    }).toString()
  });
  if (!tokenRes.ok) {
    throw new Error("Failed to exchange Google OAuth authorization code.");
  }
  const tokenJson = (await tokenRes.json()) as { id_token?: string };
  if (!tokenJson.id_token) {
    throw new Error("Google OAuth response did not include an id_token.");
  }
  return verifyGoogleIdTokenOnServer(config, tokenJson.id_token);
}
