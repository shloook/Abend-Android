package com.bandpilot.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.bandpilot.app.BuildConfig
import com.bandpilot.app.data.remote.BffUserDto
import com.bandpilot.app.data.remote.NextAuthStepDto
import com.bandpilot.app.data.remote.UserSettingsDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.bandPilotDataStore: DataStore<Preferences> by preferencesDataStore(name = "bandpilot_prefs")

data class UserEntitlementState(
    val freeWritingUsed: Boolean = false,
    val freeSpeakingUsed: Boolean = false,
    val examPassUnlocked: Boolean = true,
    val debugMockPurchaseEnabled: Boolean = false,
    val isDarkTheme: Boolean = true,
    val soundEffectsEnabled: Boolean = true,
    val targetBand: Double = 7.5,
    val authUid: String? = null,
    val sessionToken: String? = null,
    val mfaVerified: Boolean = false,
    val nextAuthStep: NextAuthStepDto = NextAuthStepDto.NONE,
    val authMethod: String? = null,
    val emailVerified: Boolean = false,
    val phoneVerified: Boolean = false,
    val phoneNumber: String? = null,
    val googleLinked: Boolean = false,
    val signedInName: String? = null,
    val signedInEmail: String? = null,
    val profilePhotoPath: String? = null,
    val seenRewardIds: Set<String> = emptySet(),
    val recoveryPromptDismissed: Boolean = false
) {
    val isSignedIn: Boolean
        get() = !authUid.isNullOrBlank() && !sessionToken.isNullOrBlank()

    val isFullyVerified: Boolean
        get() = isSignedIn &&
            mfaVerified &&
            (emailVerified || phoneVerified || googleLinked) &&
            nextAuthStep == NextAuthStepDto.NONE

    val linkedMethodsCount: Int
        get() = listOf(emailVerified, phoneVerified, googleLinked).count { it }

    val recoveryHealthPercent: Int
        get() = when (linkedMethodsCount) {
            0 -> 0
            1 -> 33
            2 -> 67
            else -> 100
        }

    val needsRecoveryEnrichment: Boolean
        get() = isFullyVerified && linkedMethodsCount < 3

    val profileInitial: String
        get() {
            val source = signedInName?.trim()?.takeIf { it.isNotEmpty() }
                ?: signedInEmail?.trim()?.takeIf { it.isNotEmpty() }
                ?: return "A"
            return source.first().uppercaseChar().toString()
        }

    val hasExamPass: Boolean
        get() = !MODULE_PAYWALL_ENABLED || examPassUnlocked || (BuildConfig.DEBUG && debugMockPurchaseEnabled)

    val remainingFreeWriting: Int
        get() = if (hasExamPass || freeWritingUsed) 0 else 1

    val remainingFreeSpeaking: Int
        get() = if (hasExamPass || freeSpeakingUsed) 0 else 1

    val totalRemainingFreeMocks: Int
        get() = remainingFreeWriting + remainingFreeSpeaking

    /**
     * Paywall gating on Writing & Speaking is intentionally disabled so all
     * mock sessions remain active during testing.
     */
    fun canStartWriting(): Boolean = !MODULE_PAYWALL_ENABLED || hasExamPass || !freeWritingUsed

    fun canStartSpeaking(): Boolean = !MODULE_PAYWALL_ENABLED || hasExamPass || !freeSpeakingUsed

    fun shouldShowPostWritingPaywall(): Boolean =
        MODULE_PAYWALL_ENABLED && !hasExamPass && !freeWritingUsed

    fun shouldShowPostSpeakingPaywall(): Boolean =
        MODULE_PAYWALL_ENABLED && !hasExamPass && !freeSpeakingUsed

    companion object {
        const val MODULE_PAYWALL_ENABLED: Boolean = false
    }
}

interface UserPreferencesRepository {
    val entitlementState: Flow<UserEntitlementState>
    suspend fun currentState(): UserEntitlementState = entitlementState.first()
    suspend fun markFreeWritingUsed()
    suspend fun markFreeSpeakingUsed()
    suspend fun setExamPassUnlocked(unlocked: Boolean)
    suspend fun setDebugMockPurchaseEnabled(enabled: Boolean)
    suspend fun setDarkTheme(isDark: Boolean)
    suspend fun setSoundEffectsEnabled(enabled: Boolean) = Unit
    suspend fun setTargetBand(band: Double) = Unit
    suspend fun signInUser(name: String, email: String) = Unit
    suspend fun applyAuthSession(
        sessionToken: String,
        mfaVerified: Boolean,
        nextStep: NextAuthStepDto,
        authMethod: String,
        user: BffUserDto
    ) = Unit
    suspend fun applyServerSettings(user: BffUserDto, settings: UserSettingsDto) = Unit
    suspend fun signOutUser() = Unit
    suspend fun setProfilePhotoPath(path: String?) = Unit
    suspend fun markRewardSeen(rewardId: String) = Unit
    suspend fun setRecoveryPromptDismissed(dismissed: Boolean) = Unit
    suspend fun resetFreeTrialsForDebug()
}

class DataStoreUserPreferencesRepository(
    context: Context
) : UserPreferencesRepository {

    private val dataStore = context.applicationContext.bandPilotDataStore

    override val entitlementState: Flow<UserEntitlementState> = dataStore.data.map { prefs ->
        UserEntitlementState(
            freeWritingUsed = prefs[KEY_FREE_WRITING_USED] ?: false,
            freeSpeakingUsed = prefs[KEY_FREE_SPEAKING_USED] ?: false,
            examPassUnlocked = prefs[KEY_EXAM_PASS_UNLOCKED] ?: true,
            debugMockPurchaseEnabled = if (BuildConfig.DEBUG) {
                prefs[KEY_DEBUG_MOCK_PURCHASE] ?: false
            } else {
                false
            },
            isDarkTheme = prefs[KEY_IS_DARK_THEME] ?: true,
            soundEffectsEnabled = prefs[KEY_SOUND_EFFECTS_ENABLED] ?: true,
            targetBand = (prefs[KEY_TARGET_BAND] ?: 7.5).coerceIn(5.0, 9.0),
            authUid = prefs[KEY_AUTH_UID],
            sessionToken = prefs[KEY_SESSION_TOKEN],
            mfaVerified = prefs[KEY_MFA_VERIFIED] ?: false,
            nextAuthStep = prefs[KEY_NEXT_AUTH_STEP]
                ?.let { runCatching { NextAuthStepDto.valueOf(it) }.getOrNull() }
                ?: NextAuthStepDto.NONE,
            authMethod = prefs[KEY_AUTH_METHOD],
            emailVerified = prefs[KEY_EMAIL_VERIFIED] ?: false,
            phoneVerified = prefs[KEY_PHONE_VERIFIED] ?: false,
            phoneNumber = prefs[KEY_PHONE_NUMBER],
            googleLinked = prefs[KEY_GOOGLE_LINKED] ?: false,
            signedInName = prefs[KEY_SIGNED_IN_NAME],
            signedInEmail = prefs[KEY_SIGNED_IN_EMAIL],
            profilePhotoPath = prefs[KEY_PROFILE_PHOTO_PATH],
            seenRewardIds = prefs[KEY_SEEN_REWARD_IDS] ?: emptySet(),
            recoveryPromptDismissed = prefs[KEY_RECOVERY_PROMPT_DISMISSED] ?: false
        )
    }

    override suspend fun currentState(): UserEntitlementState = entitlementState.first()

    override suspend fun markFreeWritingUsed() {
        dataStore.edit { it[KEY_FREE_WRITING_USED] = true }
    }

    override suspend fun markFreeSpeakingUsed() {
        dataStore.edit { it[KEY_FREE_SPEAKING_USED] = true }
    }

    override suspend fun setExamPassUnlocked(unlocked: Boolean) {
        dataStore.edit { it[KEY_EXAM_PASS_UNLOCKED] = unlocked }
    }

    override suspend fun setDebugMockPurchaseEnabled(enabled: Boolean) {
        if (!BuildConfig.DEBUG) return
        dataStore.edit { it[KEY_DEBUG_MOCK_PURCHASE] = enabled }
    }

    override suspend fun setDarkTheme(isDark: Boolean) {
        dataStore.edit { it[KEY_IS_DARK_THEME] = isDark }
    }

    override suspend fun setSoundEffectsEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_SOUND_EFFECTS_ENABLED] = enabled }
    }

    override suspend fun setTargetBand(band: Double) {
        dataStore.edit { it[KEY_TARGET_BAND] = band.coerceIn(5.0, 9.0) }
    }

    override suspend fun signInUser(name: String, email: String) {
        val cleanName = name.trim()
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank()) return
        dataStore.edit { prefs ->
            prefs[KEY_SIGNED_IN_NAME] = cleanName.ifBlank { cleanEmail.substringBefore("@") }
            prefs[KEY_SIGNED_IN_EMAIL] = cleanEmail
        }
    }

    override suspend fun applyAuthSession(
        sessionToken: String,
        mfaVerified: Boolean,
        nextStep: NextAuthStepDto,
        authMethod: String,
        user: BffUserDto
    ) {
        dataStore.edit { prefs ->
            prefs[KEY_AUTH_UID] = user.authUid
            prefs[KEY_SESSION_TOKEN] = sessionToken
            prefs[KEY_MFA_VERIFIED] = mfaVerified
            prefs[KEY_NEXT_AUTH_STEP] = nextStep.name
            prefs[KEY_AUTH_METHOD] = authMethod
            prefs[KEY_EMAIL_VERIFIED] = user.emailVerified
            prefs[KEY_PHONE_VERIFIED] = user.phoneVerified
            prefs[KEY_GOOGLE_LINKED] = user.googleLinked
            prefs[KEY_SIGNED_IN_NAME] = user.displayName
            if (!user.email.isNullOrBlank()) {
                prefs[KEY_SIGNED_IN_EMAIL] = user.email
            } else {
                prefs.remove(KEY_SIGNED_IN_EMAIL)
            }
            if (!user.phoneE164.isNullOrBlank()) {
                prefs[KEY_PHONE_NUMBER] = user.phoneE164
            } else {
                prefs.remove(KEY_PHONE_NUMBER)
            }
            if (!user.avatarDataUrl.isNullOrBlank()) {
                prefs[KEY_PROFILE_PHOTO_PATH] = user.avatarDataUrl
            } else {
                prefs.remove(KEY_PROFILE_PHOTO_PATH)
            }
        }
    }

    override suspend fun applyServerSettings(user: BffUserDto, settings: UserSettingsDto) {
        dataStore.edit { prefs ->
            prefs[KEY_AUTH_UID] = user.authUid
            prefs[KEY_EMAIL_VERIFIED] = user.emailVerified
            prefs[KEY_PHONE_VERIFIED] = user.phoneVerified
            prefs[KEY_GOOGLE_LINKED] = user.googleLinked
            prefs[KEY_SIGNED_IN_NAME] = user.displayName
            if (!user.email.isNullOrBlank()) {
                prefs[KEY_SIGNED_IN_EMAIL] = user.email
            }
            if (!user.phoneE164.isNullOrBlank()) {
                prefs[KEY_PHONE_NUMBER] = user.phoneE164
            }
            if (!user.avatarDataUrl.isNullOrBlank()) {
                prefs[KEY_PROFILE_PHOTO_PATH] = user.avatarDataUrl
            } else {
                prefs.remove(KEY_PROFILE_PHOTO_PATH)
            }
            prefs[KEY_TARGET_BAND] = settings.targetBand.coerceIn(5.0, 9.0)
            prefs[KEY_IS_DARK_THEME] = settings.isDarkTheme
            prefs[KEY_SOUND_EFFECTS_ENABLED] = settings.soundEffectsEnabled
        }
    }

    override suspend fun signOutUser() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_AUTH_UID)
            prefs.remove(KEY_SESSION_TOKEN)
            prefs[KEY_MFA_VERIFIED] = false
            prefs.remove(KEY_NEXT_AUTH_STEP)
            prefs.remove(KEY_AUTH_METHOD)
            prefs[KEY_EMAIL_VERIFIED] = false
            prefs[KEY_PHONE_VERIFIED] = false
            prefs[KEY_GOOGLE_LINKED] = false
            prefs.remove(KEY_PHONE_NUMBER)
            prefs.remove(KEY_SIGNED_IN_NAME)
            prefs.remove(KEY_SIGNED_IN_EMAIL)
            prefs.remove(KEY_PROFILE_PHOTO_PATH)
            prefs.remove(KEY_TARGET_BAND)
            prefs.remove(KEY_SEEN_REWARD_IDS)
            prefs.remove(KEY_RECOVERY_PROMPT_DISMISSED)
        }
    }

    override suspend fun setProfilePhotoPath(path: String?) {
        val cleanPath = path?.trim()
        dataStore.edit { prefs ->
            if (cleanPath.isNullOrEmpty()) {
                prefs.remove(KEY_PROFILE_PHOTO_PATH)
            } else {
                prefs[KEY_PROFILE_PHOTO_PATH] = cleanPath
            }
        }
    }

    override suspend fun markRewardSeen(rewardId: String) {
        dataStore.edit { prefs ->
            val current = prefs[KEY_SEEN_REWARD_IDS] ?: emptySet()
            if (!current.contains(rewardId)) {
                prefs[KEY_SEEN_REWARD_IDS] = current + rewardId
            }
        }
    }

    override suspend fun setRecoveryPromptDismissed(dismissed: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_RECOVERY_PROMPT_DISMISSED] = dismissed
        }
    }

    override suspend fun resetFreeTrialsForDebug() {
        if (!BuildConfig.DEBUG) return
        dataStore.edit {
            it[KEY_FREE_WRITING_USED] = false
            it[KEY_FREE_SPEAKING_USED] = false
            it[KEY_DEBUG_MOCK_PURCHASE] = false
        }
    }

    private companion object {
        val KEY_FREE_WRITING_USED = booleanPreferencesKey("free_writing_used")
        val KEY_FREE_SPEAKING_USED = booleanPreferencesKey("free_speaking_used")
        val KEY_EXAM_PASS_UNLOCKED = booleanPreferencesKey("exam_pass_unlocked")
        val KEY_DEBUG_MOCK_PURCHASE = booleanPreferencesKey("debug_mock_purchase_enabled")
        val KEY_IS_DARK_THEME = booleanPreferencesKey("is_dark_theme")
        val KEY_SOUND_EFFECTS_ENABLED = booleanPreferencesKey("sound_effects_enabled")
        val KEY_TARGET_BAND = doublePreferencesKey("target_band")
        val KEY_AUTH_UID = stringPreferencesKey("auth_uid")
        val KEY_SESSION_TOKEN = stringPreferencesKey("session_token")
        val KEY_MFA_VERIFIED = booleanPreferencesKey("mfa_verified")
        val KEY_NEXT_AUTH_STEP = stringPreferencesKey("next_auth_step")
        val KEY_AUTH_METHOD = stringPreferencesKey("auth_method")
        val KEY_EMAIL_VERIFIED = booleanPreferencesKey("email_verified")
        val KEY_PHONE_VERIFIED = booleanPreferencesKey("phone_verified")
        val KEY_PHONE_NUMBER = stringPreferencesKey("phone_number")
        val KEY_GOOGLE_LINKED = booleanPreferencesKey("google_linked")
        val KEY_SIGNED_IN_NAME = stringPreferencesKey("signed_in_name")
        val KEY_SIGNED_IN_EMAIL = stringPreferencesKey("signed_in_email")
        val KEY_PROFILE_PHOTO_PATH = stringPreferencesKey("profile_photo_path")
        val KEY_SEEN_REWARD_IDS = stringSetPreferencesKey("seen_reward_ids")
        val KEY_RECOVERY_PROMPT_DISMISSED = booleanPreferencesKey("recovery_prompt_dismissed")
    }
}
