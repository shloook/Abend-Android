import { mkdirSync } from "node:fs";
import { dirname } from "node:path";
import { DatabaseSync } from "node:sqlite";
import { loadInitialPromptsSeed, type SpeakingPromptSet, type WritingPrompt } from "./domain/prompts.ts";
import type { GradeResponseDto } from "./domain/grader.ts";

export interface UserRow {
  authUid: string;
  displayName: string;
  primaryEmail: string | null;
  emailVerified: boolean;
  phoneE164: string | null;
  phoneVerified: boolean;
  googleSub: string | null;
  passwordHash: string | null;
  avatarDataUrl: string | null;
  createdAtMs: number;
  updatedAtMs: number;
}

export interface UserSettingsRow {
  authUid: string;
  targetBand: number;
  isDarkTheme: boolean;
  soundEffectsEnabled: boolean;
  updatedAtMs: number;
}

export interface SessionRow {
  sessionId: string;
  authUid: string;
  tokenHash: string;
  authMethod: string;
  emailFactorVerified: boolean;
  phoneFactorVerified: boolean;
  mfaVerified: boolean;
  expiresAtMs: number;
  revokedAtMs: number | null;
  createdAtMs: number;
}

export type ChallengeChannel = "email" | "phone_sms";
export type ChallengePurpose = "verify_email" | "mfa_phone_login" | "link_phone" | "phone_signin";

export interface ChallengeRow {
  challengeId: string;
  authUid: string;
  channel: ChallengeChannel;
  destination: string;
  purpose: ChallengePurpose;
  codeHash: string;
  attempts: number;
  maxAttempts: number;
  expiresAtMs: number;
  consumedAtMs: number | null;
  createdAtMs: number;
}

export interface PhoneLoginChallengeRow {
  challengeId: string;
  phoneE164: string;
  codeHash: string;
  attempts: number;
  maxAttempts: number;
  expiresAtMs: number;
  consumedAtMs: number | null;
  createdAtMs: number;
}

export interface AttemptRow {
  id: number;
  authUid: string;
  module: string;
  promptId: string;
  promptTitle: string;
  responseText: string;
  wordCount: number;
  durationSeconds: number;
  grade: GradeResponseDto;
  createdAtEpochMs: number;
}

export interface MistakeRow {
  id: number;
  authUid: string;
  attemptId: number;
  module: string;
  criterionLabel: string;
  originalText: string;
  upgradedBand8Text: string;
  reason: string;
  createdAtEpochMs: number;
}

export class BffDatabase {
  readonly sqlite: DatabaseSync;

  constructor(dbPath: string) {
    if (dbPath !== ":memory:") {
      mkdirSync(dirname(dbPath), { recursive: true });
    }
    this.sqlite = new DatabaseSync(dbPath);
    this.sqlite.exec("PRAGMA foreign_keys = ON;");
    if (dbPath !== ":memory:") {
      this.sqlite.exec("PRAGMA journal_mode = WAL;");
    }
    this.migrate();
  }

  private migrate(): void {
    this.sqlite.exec(`
      CREATE TABLE IF NOT EXISTS users (
        auth_uid TEXT PRIMARY KEY,
        display_name TEXT NOT NULL,
        primary_email TEXT UNIQUE,
        email_verified INTEGER NOT NULL DEFAULT 0,
        phone_e164 TEXT UNIQUE,
        phone_verified INTEGER NOT NULL DEFAULT 0,
        google_sub TEXT UNIQUE,
        password_hash TEXT,
        avatar_data_url TEXT,
        created_at_ms INTEGER NOT NULL,
        updated_at_ms INTEGER NOT NULL
      );

      CREATE TABLE IF NOT EXISTS user_settings (
        auth_uid TEXT PRIMARY KEY REFERENCES users(auth_uid) ON DELETE CASCADE,
        target_band REAL NOT NULL DEFAULT 7.5,
        is_dark_theme INTEGER NOT NULL DEFAULT 1,
        sound_effects_enabled INTEGER NOT NULL DEFAULT 1,
        updated_at_ms INTEGER NOT NULL
      );

      CREATE TABLE IF NOT EXISTS user_sessions (
        session_id TEXT PRIMARY KEY,
        auth_uid TEXT NOT NULL REFERENCES users(auth_uid) ON DELETE CASCADE,
        token_hash TEXT NOT NULL UNIQUE,
        auth_method TEXT NOT NULL,
        email_factor_verified INTEGER NOT NULL DEFAULT 0,
        phone_factor_verified INTEGER NOT NULL DEFAULT 0,
        mfa_verified INTEGER NOT NULL DEFAULT 0,
        expires_at_ms INTEGER NOT NULL,
        revoked_at_ms INTEGER,
        created_at_ms INTEGER NOT NULL
      );

      CREATE INDEX IF NOT EXISTS idx_sessions_uid ON user_sessions(auth_uid);

      CREATE TABLE IF NOT EXISTS verification_challenges (
        challenge_id TEXT PRIMARY KEY,
        auth_uid TEXT NOT NULL REFERENCES users(auth_uid) ON DELETE CASCADE,
        channel TEXT NOT NULL,
        destination TEXT NOT NULL,
        purpose TEXT NOT NULL,
        code_hash TEXT NOT NULL,
        attempts INTEGER NOT NULL DEFAULT 0,
        max_attempts INTEGER NOT NULL DEFAULT 5,
        expires_at_ms INTEGER NOT NULL,
        consumed_at_ms INTEGER,
        created_at_ms INTEGER NOT NULL
      );

      CREATE INDEX IF NOT EXISTS idx_challenges_uid ON verification_challenges(auth_uid);

      CREATE TABLE IF NOT EXISTS oauth_tickets (
        ticket TEXT PRIMARY KEY,
        google_sub TEXT NOT NULL,
        email TEXT NOT NULL,
        display_name TEXT NOT NULL,
        avatar_url TEXT,
        link_auth_uid TEXT,
        expires_at_ms INTEGER NOT NULL,
        consumed_at_ms INTEGER
      );

      CREATE TABLE IF NOT EXISTS oauth_link_intents (
        link_token TEXT PRIMARY KEY,
        auth_uid TEXT NOT NULL REFERENCES users(auth_uid) ON DELETE CASCADE,
        expires_at_ms INTEGER NOT NULL,
        consumed_at_ms INTEGER
      );

      CREATE TABLE IF NOT EXISTS phone_login_challenges (
        challenge_id TEXT PRIMARY KEY,
        phone_e164 TEXT NOT NULL,
        code_hash TEXT NOT NULL,
        attempts INTEGER NOT NULL DEFAULT 0,
        max_attempts INTEGER NOT NULL DEFAULT 5,
        expires_at_ms INTEGER NOT NULL,
        consumed_at_ms INTEGER,
        created_at_ms INTEGER NOT NULL
      );

      CREATE INDEX IF NOT EXISTS idx_phone_login_challenges_phone
        ON phone_login_challenges(phone_e164, created_at_ms DESC);

      CREATE TABLE IF NOT EXISTS attempts (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        auth_uid TEXT NOT NULL REFERENCES users(auth_uid) ON DELETE CASCADE,
        module TEXT NOT NULL,
        prompt_id TEXT NOT NULL,
        prompt_title TEXT NOT NULL,
        response_text TEXT NOT NULL,
        word_count INTEGER NOT NULL,
        duration_seconds INTEGER NOT NULL,
        overall_band REAL NOT NULL,
        task_response_score REAL NOT NULL,
        task_response_feedback TEXT NOT NULL,
        coherence_score REAL NOT NULL,
        coherence_feedback TEXT NOT NULL,
        lexical_score REAL NOT NULL,
        lexical_feedback TEXT NOT NULL,
        grammar_score REAL NOT NULL,
        grammar_feedback TEXT NOT NULL,
        top_weaknesses_json TEXT NOT NULL,
        sentence_upgrades_json TEXT NOT NULL,
        examiner_summary TEXT NOT NULL,
        created_at_ms INTEGER NOT NULL
      );

      CREATE INDEX IF NOT EXISTS idx_attempts_uid_time ON attempts(auth_uid, created_at_ms DESC);

      CREATE TABLE IF NOT EXISTS mistake_log (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        auth_uid TEXT NOT NULL REFERENCES users(auth_uid) ON DELETE CASCADE,
        attempt_id INTEGER NOT NULL,
        module TEXT NOT NULL,
        criterion_label TEXT NOT NULL,
        original_text TEXT NOT NULL,
        upgraded_band_8_text TEXT NOT NULL,
        reason TEXT NOT NULL,
        created_at_ms INTEGER NOT NULL,
        UNIQUE(auth_uid, attempt_id, original_text)
      );

      CREATE INDEX IF NOT EXISTS idx_mistakes_uid_time ON mistake_log(auth_uid, created_at_ms DESC);

      CREATE TABLE IF NOT EXISTS user_awards (
        auth_uid TEXT NOT NULL REFERENCES users(auth_uid) ON DELETE CASCADE,
        award_id TEXT NOT NULL,
        unlocked_at_ms INTEGER NOT NULL,
        acknowledged INTEGER NOT NULL DEFAULT 0,
        PRIMARY KEY(auth_uid, award_id)
      );

      CREATE TABLE IF NOT EXISTS prompts (
        id TEXT PRIMARY KEY,
        kind TEXT NOT NULL CHECK(kind IN ('writing', 'speaking')),
        sort_order INTEGER NOT NULL,
        payload_json TEXT NOT NULL,
        updated_at_ms INTEGER NOT NULL
      );

      CREATE INDEX IF NOT EXISTS idx_prompts_kind_order ON prompts(kind, sort_order);
    `);

    const oauthCols = this.sqlite.prepare("PRAGMA table_info(oauth_tickets)").all() as Array<{ name: string }>;
    if (!oauthCols.some((c) => c.name === "link_auth_uid")) {
      this.sqlite.exec("ALTER TABLE oauth_tickets ADD COLUMN link_auth_uid TEXT;");
    }

    const countRow = this.sqlite.prepare("SELECT COUNT(*) AS cnt FROM prompts").get() as { cnt: number };
    if ((countRow?.cnt ?? 0) === 0) {
      const seed = loadInitialPromptsSeed();
      const now = Date.now();
      const insertStmt = this.sqlite.prepare(
        `INSERT OR IGNORE INTO prompts (id, kind, sort_order, payload_json, updated_at_ms)
         VALUES (?, ?, ?, ?, ?)`
      );
      seed.writingPrompts.forEach((wp, idx) => {
        insertStmt.run(wp.id, "writing", idx, JSON.stringify(wp), now);
      });
      seed.speakingPrompts.forEach((sp, idx) => {
        insertStmt.run(sp.id, "speaking", idx, JSON.stringify(sp), now);
      });
    }
  }

  listWritingPrompts(): WritingPrompt[] {
    const rows = this.sqlite
      .prepare("SELECT payload_json FROM prompts WHERE kind = 'writing' ORDER BY sort_order ASC")
      .all() as Array<{ payload_json: string }>;
    return rows.map((r) => JSON.parse(r.payload_json) as WritingPrompt);
  }

  listSpeakingPrompts(): SpeakingPromptSet[] {
    const rows = this.sqlite
      .prepare("SELECT payload_json FROM prompts WHERE kind = 'speaking' ORDER BY sort_order ASC")
      .all() as Array<{ payload_json: string }>;
    return rows.map((r) => JSON.parse(r.payload_json) as SpeakingPromptSet);
  }

  findWritingPrompt(promptId: string): WritingPrompt | null {
    const row = this.sqlite
      .prepare("SELECT payload_json FROM prompts WHERE id = ? AND kind = 'writing' LIMIT 1")
      .get(promptId) as { payload_json: string } | undefined;
    return row ? (JSON.parse(row.payload_json) as WritingPrompt) : null;
  }

  findSpeakingPrompt(promptId: string): SpeakingPromptSet | null {
    const row = this.sqlite
      .prepare("SELECT payload_json FROM prompts WHERE id = ? AND kind = 'speaking' LIMIT 1")
      .get(promptId) as { payload_json: string } | undefined;
    return row ? (JSON.parse(row.payload_json) as SpeakingPromptSet) : null;
  }

  close(): void {
    this.sqlite.close();
  }

  private mapUser(row: Record<string, unknown> | undefined): UserRow | null {
    if (!row) return null;
    return {
      authUid: String(row.auth_uid),
      displayName: String(row.display_name),
      primaryEmail: row.primary_email ? String(row.primary_email) : null,
      emailVerified: Number(row.email_verified) === 1,
      phoneE164: row.phone_e164 ? String(row.phone_e164) : null,
      phoneVerified: Number(row.phone_verified) === 1,
      googleSub: row.google_sub ? String(row.google_sub) : null,
      passwordHash: row.password_hash ? String(row.password_hash) : null,
      avatarDataUrl: row.avatar_data_url ? String(row.avatar_data_url) : null,
      createdAtMs: Number(row.created_at_ms),
      updatedAtMs: Number(row.updated_at_ms)
    };
  }

  findUserByAuthUid(authUid: string): UserRow | null {
    const row = this.sqlite.prepare("SELECT * FROM users WHERE auth_uid = ? LIMIT 1").get(authUid);
    return this.mapUser(row as Record<string, unknown> | undefined);
  }

  findUserByEmail(email: string): UserRow | null {
    const row = this.sqlite
      .prepare("SELECT * FROM users WHERE lower(primary_email) = lower(?) LIMIT 1")
      .get(email.trim());
    return this.mapUser(row as Record<string, unknown> | undefined);
  }

  findUserByGoogleSub(googleSub: string): UserRow | null {
    const row = this.sqlite.prepare("SELECT * FROM users WHERE google_sub = ? LIMIT 1").get(googleSub);
    return this.mapUser(row as Record<string, unknown> | undefined);
  }

  findUserByPhone(phoneE164: string): UserRow | null {
    const row = this.sqlite.prepare("SELECT * FROM users WHERE phone_e164 = ? LIMIT 1").get(phoneE164);
    return this.mapUser(row as Record<string, unknown> | undefined);
  }

  createUser(params: {
    authUid: string;
    displayName: string;
    primaryEmail: string | null;
    emailVerified: boolean;
    phoneE164?: string | null;
    phoneVerified?: boolean;
    googleSub?: string | null;
    passwordHash?: string | null;
    avatarDataUrl?: string | null;
    nowMs?: number;
  }): UserRow {
    const now = params.nowMs ?? Date.now();
    this.sqlite
      .prepare(
        `INSERT INTO users (
          auth_uid, display_name, primary_email, email_verified,
          phone_e164, phone_verified, google_sub, password_hash,
          avatar_data_url, created_at_ms, updated_at_ms
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`
      )
      .run(
        params.authUid,
        params.displayName,
        params.primaryEmail,
        params.emailVerified ? 1 : 0,
        params.phoneE164 ?? null,
        params.phoneVerified ? 1 : 0,
        params.googleSub ?? null,
        params.passwordHash ?? null,
        params.avatarDataUrl ?? null,
        now,
        now
      );

    this.sqlite
      .prepare(
        `INSERT OR IGNORE INTO user_settings (
          auth_uid, target_band, is_dark_theme, sound_effects_enabled, updated_at_ms
        ) VALUES (?, 7.5, 1, 1, ?)`
      )
      .run(params.authUid, now);

    return this.findUserByAuthUid(params.authUid)!;
  }

  attachGoogleIdentity(
    authUid: string,
    googleSub: string,
    displayName: string | null,
    avatarUrl: string | null,
    email?: string | null
  ): UserRow {
    const now = Date.now();
    const existing = this.findUserByAuthUid(authUid);
    const nextName =
      existing &&
        existing.displayName &&
        existing.displayName !== "Learner" &&
        existing.displayName !== "Abend Learner"
        ? existing.displayName
        : displayName || "Abend Learner";
    const nextAvatar = existing?.avatarDataUrl || avatarUrl;
    this.sqlite
      .prepare(
        `UPDATE users
         SET google_sub = ?,
             primary_email = COALESCE(primary_email, ?),
             email_verified = 1,
             display_name = ?,
             avatar_data_url = COALESCE(avatar_data_url, ?),
             updated_at_ms = ?
         WHERE auth_uid = ?`
      )
      .run(googleSub, email ?? null, nextName, nextAvatar, now, authUid);
    return this.findUserByAuthUid(authUid)!;
  }

  markEmailVerified(authUid: string, verifiedEmail?: string): UserRow {
    const now = Date.now();
    this.sqlite
      .prepare(
        `UPDATE users
         SET primary_email = COALESCE(?, primary_email),
             email_verified = 1,
             updated_at_ms = ?
         WHERE auth_uid = ?`
      )
      .run(verifiedEmail ?? null, now, authUid);
    return this.findUserByAuthUid(authUid)!;
  }

  linkVerifiedPhone(authUid: string, phoneE164: string): UserRow {
    const now = Date.now();
    this.sqlite
      .prepare("UPDATE users SET phone_e164 = ?, phone_verified = 1, updated_at_ms = ? WHERE auth_uid = ?")
      .run(phoneE164, now, authUid);
    return this.findUserByAuthUid(authUid)!;
  }

  updateUserProfile(authUid: string, displayName: string, avatarDataUrl: string | null | undefined): UserRow {
    const now = Date.now();
    if (avatarDataUrl === undefined) {
      this.sqlite
        .prepare("UPDATE users SET display_name = ?, updated_at_ms = ? WHERE auth_uid = ?")
        .run(displayName, now, authUid);
    } else {
      this.sqlite
        .prepare("UPDATE users SET display_name = ?, avatar_data_url = ?, updated_at_ms = ? WHERE auth_uid = ?")
        .run(displayName, avatarDataUrl, now, authUid);
    }
    return this.findUserByAuthUid(authUid)!;
  }

  getSettings(authUid: string): UserSettingsRow {
    const row = this.sqlite
      .prepare("SELECT * FROM user_settings WHERE auth_uid = ? LIMIT 1")
      .get(authUid) as Record<string, unknown> | undefined;
    if (!row) {
      const now = Date.now();
      this.sqlite
        .prepare(
          `INSERT INTO user_settings (auth_uid, target_band, is_dark_theme, sound_effects_enabled, updated_at_ms)
           VALUES (?, 7.5, 1, 1, ?)`
        )
        .run(authUid, now);
      return {
        authUid,
        targetBand: 7.5,
        isDarkTheme: true,
        soundEffectsEnabled: true,
        updatedAtMs: now
      };
    }
    return {
      authUid: String(row.auth_uid),
      targetBand: Number(row.target_band),
      isDarkTheme: Number(row.is_dark_theme) === 1,
      soundEffectsEnabled: Number(row.sound_effects_enabled) === 1,
      updatedAtMs: Number(row.updated_at_ms)
    };
  }

  updateSettings(
    authUid: string,
    patch: { targetBand?: number; isDarkTheme?: boolean; soundEffectsEnabled?: boolean }
  ): UserSettingsRow {
    const current = this.getSettings(authUid);
    const nextBand =
      typeof patch.targetBand === "number" ? Math.min(9.0, Math.max(5.0, patch.targetBand)) : current.targetBand;
    const nextDark = typeof patch.isDarkTheme === "boolean" ? patch.isDarkTheme : current.isDarkTheme;
    const nextSound =
      typeof patch.soundEffectsEnabled === "boolean" ? patch.soundEffectsEnabled : current.soundEffectsEnabled;
    const now = Date.now();
    this.sqlite
      .prepare(
        `UPDATE user_settings
         SET target_band = ?, is_dark_theme = ?, sound_effects_enabled = ?, updated_at_ms = ?
         WHERE auth_uid = ?`
      )
      .run(nextBand, nextDark ? 1 : 0, nextSound ? 1 : 0, now, authUid);
    return this.getSettings(authUid);
  }

  createSession(params: {
    sessionId: string;
    authUid: string;
    tokenHash: string;
    authMethod: string;
    emailFactorVerified: boolean;
    phoneFactorVerified: boolean;
    expiresAtMs: number;
  }): SessionRow {
    const now = Date.now();
    const mfaVerified = params.emailFactorVerified || params.phoneFactorVerified;
    this.sqlite
      .prepare(
        `INSERT INTO user_sessions (
          session_id, auth_uid, token_hash, auth_method,
          email_factor_verified, phone_factor_verified, mfa_verified,
          expires_at_ms, revoked_at_ms, created_at_ms
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, NULL, ?)`
      )
      .run(
        params.sessionId,
        params.authUid,
        params.tokenHash,
        params.authMethod,
        params.emailFactorVerified ? 1 : 0,
        params.phoneFactorVerified ? 1 : 0,
        mfaVerified ? 1 : 0,
        params.expiresAtMs,
        now
      );
    return this.findActiveSessionById(params.sessionId)!;
  }

  findActiveSessionById(sessionId: string): SessionRow | null {
    const row = this.sqlite
      .prepare("SELECT * FROM user_sessions WHERE session_id = ? AND revoked_at_ms IS NULL LIMIT 1")
      .get(sessionId) as Record<string, unknown> | undefined;
    if (!row) return null;
    return {
      sessionId: String(row.session_id),
      authUid: String(row.auth_uid),
      tokenHash: String(row.token_hash),
      authMethod: String(row.auth_method),
      emailFactorVerified: Number(row.email_factor_verified) === 1,
      phoneFactorVerified: Number(row.phone_factor_verified) === 1,
      mfaVerified: Number(row.mfa_verified) === 1,
      expiresAtMs: Number(row.expires_at_ms),
      revokedAtMs: row.revoked_at_ms ? Number(row.revoked_at_ms) : null,
      createdAtMs: Number(row.created_at_ms)
    };
  }

  updateSessionFactors(
    sessionId: string,
    tokenHash: string,
    emailFactorVerified: boolean,
    phoneFactorVerified: boolean
  ): SessionRow {
    const mfaVerified = emailFactorVerified || phoneFactorVerified;
    this.sqlite
      .prepare(
        `UPDATE user_sessions
         SET token_hash = ?, email_factor_verified = ?, phone_factor_verified = ?, mfa_verified = ?
         WHERE session_id = ?`
      )
      .run(tokenHash, emailFactorVerified ? 1 : 0, phoneFactorVerified ? 1 : 0, mfaVerified ? 1 : 0, sessionId);
    return this.findActiveSessionById(sessionId)!;
  }

  revokeSession(sessionId: string): void {
    this.sqlite
      .prepare("UPDATE user_sessions SET revoked_at_ms = ? WHERE session_id = ?")
      .run(Date.now(), sessionId);
  }

  createChallenge(params: {
    challengeId: string;
    authUid: string;
    channel: ChallengeChannel;
    destination: string;
    purpose: ChallengePurpose;
    codeHash: string;
    ttlMs: number;
  }): ChallengeRow {
    const now = Date.now();
    this.sqlite
      .prepare(
        `INSERT INTO verification_challenges (
          challenge_id, auth_uid, channel, destination, purpose,
          code_hash, attempts, max_attempts, expires_at_ms, consumed_at_ms, created_at_ms
        ) VALUES (?, ?, ?, ?, ?, ?, 0, 5, ?, NULL, ?)`
      )
      .run(
        params.challengeId,
        params.authUid,
        params.channel,
        params.destination,
        params.purpose,
        params.codeHash,
        now + params.ttlMs,
        now
      );
    return this.findLatestChallengeById(params.challengeId)!;
  }

  findLatestChallengeById(challengeId: string): ChallengeRow | null {
    const row = this.sqlite
      .prepare("SELECT * FROM verification_challenges WHERE challenge_id = ? LIMIT 1")
      .get(challengeId) as Record<string, unknown> | undefined;
    if (!row) return null;
    return {
      challengeId: String(row.challenge_id),
      authUid: String(row.auth_uid),
      channel: String(row.channel) as ChallengeChannel,
      destination: String(row.destination),
      purpose: String(row.purpose) as ChallengePurpose,
      codeHash: String(row.code_hash),
      attempts: Number(row.attempts),
      maxAttempts: Number(row.max_attempts),
      expiresAtMs: Number(row.expires_at_ms),
      consumedAtMs: row.consumed_at_ms ? Number(row.consumed_at_ms) : null,
      createdAtMs: Number(row.created_at_ms)
    };
  }

  findLatestPendingChallenge(authUid: string, channel: ChallengeChannel): ChallengeRow | null {
    const row = this.sqlite
      .prepare(
        `SELECT * FROM verification_challenges
         WHERE auth_uid = ? AND channel = ? AND consumed_at_ms IS NULL
         ORDER BY created_at_ms DESC LIMIT 1`
      )
      .get(authUid, channel) as Record<string, unknown> | undefined;
    if (!row) return null;
    return this.findLatestChallengeById(String(row.challenge_id));
  }

  incrementChallengeAttempt(challengeId: string): void {
    this.sqlite
      .prepare("UPDATE verification_challenges SET attempts = attempts + 1 WHERE challenge_id = ?")
      .run(challengeId);
  }

  consumeChallenge(challengeId: string): void {
    this.sqlite
      .prepare("UPDATE verification_challenges SET consumed_at_ms = ? WHERE challenge_id = ?")
      .run(Date.now(), challengeId);
  }

  createPhoneLoginChallenge(params: {
    challengeId: string;
    phoneE164: string;
    codeHash: string;
    ttlMs: number;
  }): PhoneLoginChallengeRow {
    const now = Date.now();
    this.sqlite
      .prepare(
        `INSERT INTO phone_login_challenges (
          challenge_id, phone_e164, code_hash, attempts, max_attempts,
          expires_at_ms, consumed_at_ms, created_at_ms
        ) VALUES (?, ?, ?, 0, 5, ?, NULL, ?)`
      )
      .run(params.challengeId, params.phoneE164, params.codeHash, now + params.ttlMs, now);
    return this.findPhoneLoginChallengeById(params.challengeId)!;
  }

  findPhoneLoginChallengeById(challengeId: string): PhoneLoginChallengeRow | null {
    const row = this.sqlite
      .prepare("SELECT * FROM phone_login_challenges WHERE challenge_id = ? LIMIT 1")
      .get(challengeId) as Record<string, unknown> | undefined;
    if (!row) return null;
    return {
      challengeId: String(row.challenge_id),
      phoneE164: String(row.phone_e164),
      codeHash: String(row.code_hash),
      attempts: Number(row.attempts),
      maxAttempts: Number(row.max_attempts),
      expiresAtMs: Number(row.expires_at_ms),
      consumedAtMs: row.consumed_at_ms ? Number(row.consumed_at_ms) : null,
      createdAtMs: Number(row.created_at_ms)
    };
  }

  findLatestPendingPhoneLoginChallenge(phoneE164: string): PhoneLoginChallengeRow | null {
    const row = this.sqlite
      .prepare(
        `SELECT challenge_id FROM phone_login_challenges
         WHERE phone_e164 = ? AND consumed_at_ms IS NULL
         ORDER BY created_at_ms DESC LIMIT 1`
      )
      .get(phoneE164) as { challenge_id: string } | undefined;
    return row ? this.findPhoneLoginChallengeById(row.challenge_id) : null;
  }

  incrementPhoneLoginChallengeAttempt(challengeId: string): void {
    this.sqlite
      .prepare("UPDATE phone_login_challenges SET attempts = attempts + 1 WHERE challenge_id = ?")
      .run(challengeId);
  }

  consumePhoneLoginChallenge(challengeId: string): void {
    this.sqlite
      .prepare("UPDATE phone_login_challenges SET consumed_at_ms = ? WHERE challenge_id = ?")
      .run(Date.now(), challengeId);
  }

  saveOauthLinkIntent(linkToken: string, authUid: string, ttlMs = 10 * 60_000): void {
    this.sqlite
      .prepare(
        `INSERT INTO oauth_link_intents (link_token, auth_uid, expires_at_ms, consumed_at_ms)
         VALUES (?, ?, ?, NULL)`
      )
      .run(linkToken, authUid, Date.now() + ttlMs);
  }

  consumeOauthLinkIntent(linkToken: string): string | null {
    const row = this.sqlite
      .prepare("SELECT auth_uid, expires_at_ms FROM oauth_link_intents WHERE link_token = ? AND consumed_at_ms IS NULL LIMIT 1")
      .get(linkToken) as { auth_uid: string; expires_at_ms: number } | undefined;
    if (!row || Number(row.expires_at_ms) < Date.now()) return null;
    this.sqlite
      .prepare("UPDATE oauth_link_intents SET consumed_at_ms = ? WHERE link_token = ?")
      .run(Date.now(), linkToken);
    return String(row.auth_uid);
  }

  saveOauthTicket(params: {
    ticket: string;
    googleSub: string;
    email: string;
    displayName: string;
    avatarUrl: string | null;
    linkAuthUid?: string | null;
    ttlMs?: number;
  }): void {
    this.sqlite
      .prepare(
        `INSERT INTO oauth_tickets (ticket, google_sub, email, display_name, avatar_url, link_auth_uid, expires_at_ms, consumed_at_ms)
         VALUES (?, ?, ?, ?, ?, ?, ?, NULL)`
      )
      .run(
        params.ticket,
        params.googleSub,
        params.email,
        params.displayName,
        params.avatarUrl,
        params.linkAuthUid ?? null,
        Date.now() + (params.ttlMs ?? 5 * 60_000)
      );
  }

  consumeOauthTicket(
    ticket: string
  ): { googleSub: string; email: string; displayName: string; avatarUrl: string | null; linkAuthUid: string | null } | null {
    const row = this.sqlite
      .prepare("SELECT * FROM oauth_tickets WHERE ticket = ? AND consumed_at_ms IS NULL LIMIT 1")
      .get(ticket) as Record<string, unknown> | undefined;
    if (!row) return null;
    if (Number(row.expires_at_ms) < Date.now()) return null;
    this.sqlite.prepare("UPDATE oauth_tickets SET consumed_at_ms = ? WHERE ticket = ?").run(Date.now(), ticket);
    return {
      googleSub: String(row.google_sub),
      email: String(row.email),
      displayName: String(row.display_name),
      avatarUrl: row.avatar_url ? String(row.avatar_url) : null,
      linkAuthUid: row.link_auth_uid ? String(row.link_auth_uid) : null
    };
  }

  insertAttempt(params: {
    authUid: string;
    module: string;
    promptId: string;
    promptTitle: string;
    responseText: string;
    wordCount: number;
    durationSeconds: number;
    grade: GradeResponseDto;
    createdAtEpochMs?: number;
  }): AttemptRow {
    const ts = params.createdAtEpochMs ?? Date.now();
    const res = this.sqlite
      .prepare(
        `INSERT INTO attempts (
          auth_uid, module, prompt_id, prompt_title, response_text, word_count, duration_seconds,
          overall_band, task_response_score, task_response_feedback,
          coherence_score, coherence_feedback, lexical_score, lexical_feedback,
          grammar_score, grammar_feedback, top_weaknesses_json, sentence_upgrades_json,
          examiner_summary, created_at_ms
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`
      )
      .run(
        params.authUid,
        params.module,
        params.promptId,
        params.promptTitle,
        params.responseText,
        params.wordCount,
        params.durationSeconds,
        params.grade.overall_band,
        params.grade.criteria.task_response.score,
        params.grade.criteria.task_response.feedback,
        params.grade.criteria.coherence_cohesion.score,
        params.grade.criteria.coherence_cohesion.feedback,
        params.grade.criteria.lexical_resource.score,
        params.grade.criteria.lexical_resource.feedback,
        params.grade.criteria.grammar_accuracy.score,
        params.grade.criteria.grammar_accuracy.feedback,
        JSON.stringify(params.grade.top_3_weaknesses),
        JSON.stringify(params.grade.sentence_upgrades),
        params.grade.examiner_summary,
        ts
      );
    return this.getAttemptById(params.authUid, Number(res.lastInsertRowid))!;
  }

  private mapAttempt(row: Record<string, unknown>): AttemptRow {
    const parsedWeaknesses = JSON.parse(String(row.top_weaknesses_json)) as string[];
    const parsedUpgrades = JSON.parse(String(row.sentence_upgrades_json)) as GradeResponseDto["sentence_upgrades"];
    return {
      id: Number(row.id),
      authUid: String(row.auth_uid),
      module: String(row.module),
      promptId: String(row.prompt_id),
      promptTitle: String(row.prompt_title),
      responseText: String(row.response_text),
      wordCount: Number(row.word_count),
      durationSeconds: Number(row.duration_seconds),
      createdAtEpochMs: Number(row.created_at_ms),
      grade: {
        overall_band: Number(row.overall_band),
        criteria: {
          task_response: { score: Number(row.task_response_score), feedback: String(row.task_response_feedback) },
          coherence_cohesion: { score: Number(row.coherence_score), feedback: String(row.coherence_feedback) },
          lexical_resource: { score: Number(row.lexical_score), feedback: String(row.lexical_feedback) },
          grammar_accuracy: { score: Number(row.grammar_score), feedback: String(row.grammar_feedback) }
        },
        top_3_weaknesses: [
          parsedWeaknesses[0] ?? "",
          parsedWeaknesses[1] ?? "",
          parsedWeaknesses[2] ?? ""
        ],
        sentence_upgrades: parsedUpgrades,
        examiner_summary: String(row.examiner_summary)
      }
    };
  }

  getAttemptById(authUid: string, attemptId: number): AttemptRow | null {
    const row = this.sqlite
      .prepare("SELECT * FROM attempts WHERE auth_uid = ? AND id = ? LIMIT 1")
      .get(authUid, attemptId) as Record<string, unknown> | undefined;
    return row ? this.mapAttempt(row) : null;
  }

  listAttempts(authUid: string, limit = 100): AttemptRow[] {
    const rows = this.sqlite
      .prepare("SELECT * FROM attempts WHERE auth_uid = ? ORDER BY created_at_ms DESC LIMIT ?")
      .all(authUid, limit) as Record<string, unknown>[];
    return rows.map((r) => this.mapAttempt(r));
  }

  listMistakes(authUid: string): MistakeRow[] {
    const rows = this.sqlite
      .prepare("SELECT * FROM mistake_log WHERE auth_uid = ? ORDER BY created_at_ms DESC")
      .all(authUid) as Record<string, unknown>[];
    return rows.map((r) => ({
      id: Number(r.id),
      authUid: String(r.auth_uid),
      attemptId: Number(r.attempt_id),
      module: String(r.module),
      criterionLabel: String(r.criterion_label),
      originalText: String(r.original_text),
      upgradedBand8Text: String(r.upgraded_band_8_text),
      reason: String(r.reason),
      createdAtEpochMs: Number(r.created_at_ms)
    }));
  }

  saveMistake(params: {
    authUid: string;
    attemptId: number;
    module: string;
    criterionLabel: string;
    originalText: string;
    upgradedBand8Text: string;
    reason: string;
    createdAtEpochMs?: number;
  }): boolean {
    const res = this.sqlite
      .prepare(
        `INSERT OR IGNORE INTO mistake_log (
          auth_uid, attempt_id, module, criterion_label,
          original_text, upgraded_band_8_text, reason, created_at_ms
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)`
      )
      .run(
        params.authUid,
        params.attemptId,
        params.module,
        params.criterionLabel,
        params.originalText,
        params.upgradedBand8Text,
        params.reason,
        params.createdAtEpochMs ?? Date.now()
      );
    return Number(res.changes) > 0;
  }

  deleteMistake(authUid: string, mistakeId: number): boolean {
    const res = this.sqlite
      .prepare("DELETE FROM mistake_log WHERE auth_uid = ? AND id = ?")
      .run(authUid, mistakeId);
    return Number(res.changes) > 0;
  }

  syncAwardUnlocks(authUid: string, rewards: Array<{ id: string; isUnlocked: boolean; unlockedAtEpochMs: number | null }>): void {
    const stmt = this.sqlite.prepare(
      `INSERT OR IGNORE INTO user_awards (auth_uid, award_id, unlocked_at_ms, acknowledged)
       VALUES (?, ?, ?, 0)`
    );
    for (const r of rewards) {
      if (r.isUnlocked) {
        stmt.run(authUid, r.id, r.unlockedAtEpochMs ?? Date.now());
      }
    }
  }

  getPersistedAwards(authUid: string): { unlocked: Map<string, number>; acknowledged: Set<string> } {
    const rows = this.sqlite
      .prepare("SELECT award_id, unlocked_at_ms, acknowledged FROM user_awards WHERE auth_uid = ?")
      .all(authUid) as Array<{ award_id: string; unlocked_at_ms: number; acknowledged: number }>;
    const unlocked = new Map<string, number>();
    const acknowledged = new Set<string>();
    for (const row of rows) {
      unlocked.set(row.award_id, Number(row.unlocked_at_ms));
      if (Number(row.acknowledged) === 1) acknowledged.add(row.award_id);
    }
    return { unlocked, acknowledged };
  }

  acknowledgeAward(authUid: string, awardId: string): void {
    this.sqlite
      .prepare("UPDATE user_awards SET acknowledged = 1 WHERE auth_uid = ? AND award_id = ?")
      .run(authUid, awardId);
  }

  clearStudyData(authUid: string): void {
    this.sqlite.prepare("DELETE FROM mistake_log WHERE auth_uid = ?").run(authUid);
    this.sqlite.prepare("DELETE FROM attempts WHERE auth_uid = ?").run(authUid);
    this.sqlite.prepare("DELETE FROM user_awards WHERE auth_uid = ?").run(authUid);
  }
}
