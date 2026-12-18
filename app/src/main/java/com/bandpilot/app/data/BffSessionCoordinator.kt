package com.bandpilot.app.data

import com.bandpilot.app.data.local.AttemptRepository
import com.bandpilot.app.data.local.GradedAttempt
import com.bandpilot.app.data.local.UserPreferencesRepository
import com.bandpilot.app.data.prompts.PromptRepository
import com.bandpilot.app.data.remote.AuthConfigDto
import com.bandpilot.app.data.remote.AuthPayloadDto
import com.bandpilot.app.data.remote.BffApiException
import com.bandpilot.app.data.remote.BffGateway
import com.bandpilot.app.data.remote.BootstrapPayloadDto
import com.bandpilot.app.data.remote.BulkMistakeRequestDto
import com.bandpilot.app.data.remote.ExamModule
import com.bandpilot.app.data.remote.GradeSessionRequestDto
import com.bandpilot.app.data.remote.NextAuthStepDto
import com.bandpilot.app.data.remote.OtpChallengeDto
import com.bandpilot.app.data.remote.PhoneLoginStartResponseDto
import com.bandpilot.app.data.remote.SaveMistakeRequestDto
import com.bandpilot.app.data.remote.SentenceUpgradeDto
import com.bandpilot.app.data.remote.UpdateProfileRequestDto
import com.bandpilot.app.data.remote.UpdateSettingsRequestDto
import com.bandpilot.app.data.remote.toDomain
import com.bandpilot.app.data.remote.toEntity
import com.bandpilot.app.data.rewards.DashboardSummarySnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicReference

class BffSessionCoordinator(
    private val bffGateway: BffGateway,
    private val preferencesRepository: UserPreferencesRepository,
    private val attemptRepository: AttemptRepository,
    private val promptRepository: PromptRepository,
    private val tokenRef: AtomicReference<String?>
) {
    private val syncMutex = Mutex()

    private val _dashboardSummary = MutableStateFlow(DashboardSummarySnapshot())
    val dashboardSummary: StateFlow<DashboardSummarySnapshot> = _dashboardSummary.asStateFlow()

    private val _authConfig = MutableStateFlow(AuthConfigDto())
    val authConfig: StateFlow<AuthConfigDto> = _authConfig.asStateFlow()

    private val _activeChallenge = MutableStateFlow<OtpChallengeDto?>(null)
    val activeChallenge: StateFlow<OtpChallengeDto?> = _activeChallenge.asStateFlow()

    private val _deepLinkError = MutableStateFlow<String?>(null)
    val deepLinkError: StateFlow<String?> = _deepLinkError.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _bootstrapError = MutableStateFlow<String?>(null)
    val bootstrapError: StateFlow<String?> = _bootstrapError.asStateFlow()

    fun clearDeepLinkError() {
        _deepLinkError.value = null
    }

    fun googleOAuthStartUrl(): String = bffGateway.googleOAuthStartUrl()

    suspend fun initializeOnLaunch() {
        val current = preferencesRepository.currentState()
        tokenRef.set(current.sessionToken)

        runCatching { bffGateway.getAuthConfig() }
            .onSuccess { _authConfig.value = it }

        val savedToken = current.sessionToken
        if (savedToken.isNullOrBlank()) {
            attemptRepository.clearAllStudyData()
            promptRepository.clearCache()
            _dashboardSummary.value = DashboardSummarySnapshot()
            return
        }

        try {
            val me = bffGateway.fetchAuthMe(savedToken)
            _bootstrapError.value = null
            applyAuthPayload(me)
        } catch (_: BffApiException.Unauthenticated) {
            purgeLocalSession()
        } catch (net: BffApiException.NetworkUnavailable) {
            _bootstrapError.value = net.message ?: "Unable to connect to Abend server. Tap Retry."
        } catch (err: Throwable) {
            _bootstrapError.value = err.message ?: "Unable to refresh your account from Abend server."
        }
    }

    suspend fun handleGoogleCallbackParams(ticket: String?, error: String?) {
        if (!error.isNullOrBlank()) {
            _deepLinkError.value = "Google sign-in failed ($error). Try again or use Email sign-in."
            return
        }
        if (ticket.isNullOrBlank()) return
        _deepLinkError.value = null
        try {
            exchangeGoogleTicket(ticket)
        } catch (t: Throwable) {
            _deepLinkError.value = t.message ?: "Unable to complete Google sign-in."
        }
    }

    suspend fun refreshAuthConfig() {
        runCatching { bffGateway.getAuthConfig() }
            .onSuccess { _authConfig.value = it }
    }

    suspend fun registerWithEmail(name: String, email: String, password: String): AuthPayloadDto =
        executeAndApplyAuth { bffGateway.register(name, email, password) }

    suspend fun loginWithEmail(email: String, password: String): AuthPayloadDto =
        executeAndApplyAuth { bffGateway.loginEmail(email, password) }

    suspend fun exchangeGoogleTicket(ticket: String): AuthPayloadDto =
        executeAndApplyAuth { bffGateway.exchangeGoogleTicket(ticket) }

    suspend fun loginWithGoogleIdToken(idToken: String): AuthPayloadDto =
        executeAndApplyAuth { bffGateway.loginGoogleIdToken(idToken) }

    suspend fun startPhoneLogin(phone: String): PhoneLoginStartResponseDto {
        val response = bffGateway.startPhoneLogin(phone)
        _activeChallenge.value = OtpChallengeDto(
            challengeId = response.challengeId,
            destination = response.maskedPhone ?: phone,
            devPreviewCode = response.devPreviewCode
        )
        return response
    }

    suspend fun verifyPhoneLogin(
        challengeId: String?,
        phone: String,
        code: String
    ): AuthPayloadDto = executeAndApplyAuth {
        bffGateway.verifyPhoneLogin(challengeId, phone, code)
    }

    suspend fun startGoogleLinkUrl(): String = executeProtected {
        bffGateway.startGoogleLink().authorizeUrl
    }

    suspend fun resendEmailVerification(email: String? = null): OtpChallengeDto =
        executeProtected {
            val challenge = bffGateway.sendEmailVerificationCode(email)
            _activeChallenge.value = challenge
            challenge
        }

    suspend fun verifyEmailOtp(challengeId: String?, code: String): AuthPayloadDto =
        executeProtected {
            val payload = bffGateway.verifyEmailCode(challengeId, code)
            applyAuthPayload(payload)
            payload
        }

    suspend fun sendPhoneOtp(phone: String?): OtpChallengeDto =
        executeProtected {
            val challenge = bffGateway.sendPhoneOtp(phone)
            _activeChallenge.value = challenge
            challenge
        }

    suspend fun verifyPhoneOtp(
        challengeId: String?,
        phone: String?,
        code: String
    ): AuthPayloadDto = executeProtected {
        val payload = bffGateway.verifyPhoneOtp(challengeId, phone, code)
        applyAuthPayload(payload)
        payload
    }

    suspend fun dismissRecoveryPrompt() {
        preferencesRepository.setRecoveryPromptDismissed(true)
    }

    suspend fun refreshBootstrap(): BootstrapPayloadDto =
        executeProtected {
            _isSyncing.value = true
            try {
                val payload = bffGateway.fetchBootstrap()
                _bootstrapError.value = null
                applyBootstrap(payload)
                payload
            } catch (t: Throwable) {
                if (t !is BffApiException.Unauthenticated && t !is BffApiException.MfaRequired) {
                    _bootstrapError.value = t.message ?: "Unable to sync data from Abend server."
                }
                throw t
            } finally {
                _isSyncing.value = false
            }
        }

    suspend fun fetchAttemptFromServer(attemptId: Long): GradedAttempt =
        executeProtected {
            val res = bffGateway.fetchAttemptById(attemptId)
            res.attempt.toDomain()
        }

    suspend fun gradeAndSyncSession(
        module: ExamModule,
        promptId: String,
        responseText: String,
        durationSeconds: Int
    ): GradedAttempt = executeProtected {
        val res = bffGateway.gradeSession(
            GradeSessionRequestDto(
                module = module,
                promptId = promptId,
                responseText = responseText,
                durationSeconds = durationSeconds
            )
        )
        applyBootstrap(res.bootstrap)
        res.attempt.toDomain()
    }

    suspend fun saveMistakeUpgrade(
        attemptId: Long,
        module: ExamModule,
        upgrade: SentenceUpgradeDto
    ): Boolean = executeProtected {
        val res = bffGateway.saveMistake(
            SaveMistakeRequestDto(
                attemptId = attemptId,
                module = module,
                originalText = upgrade.original,
                upgradedBand8Text = upgrade.upgradedBand8,
                reason = upgrade.reason
            )
        )
        applyBootstrap(res.bootstrap)
        res.inserted
    }

    suspend fun saveAllMistakeUpgrades(
        attemptId: Long,
        module: ExamModule,
        upgrades: List<SentenceUpgradeDto>
    ): Int = executeProtected {
        val res = bffGateway.saveMistakesBulk(
            BulkMistakeRequestDto(
                attemptId = attemptId,
                module = module,
                upgrades = upgrades
            )
        )
        applyBootstrap(res.bootstrap)
        res.insertedCount
    }

    suspend fun deleteMistake(id: Long) = executeProtected {
        val res = bffGateway.deleteMistake(id)
        applyBootstrap(res.bootstrap)
    }

    suspend fun acknowledgeAward(awardId: String) = executeProtected {
        val res = bffGateway.acknowledgeAward(awardId)
        applyBootstrap(res.bootstrap)
    }

    suspend fun updateSettings(
        targetBand: Double? = null,
        isDarkTheme: Boolean? = null,
        soundEffectsEnabled: Boolean? = null
    ): BootstrapPayloadDto = executeProtected {
        val payload = bffGateway.updateSettings(
            UpdateSettingsRequestDto(
                targetBand = targetBand,
                isDarkTheme = isDarkTheme,
                soundEffectsEnabled = soundEffectsEnabled
            )
        )
        applyBootstrap(payload)
        payload
    }

    suspend fun updateProfile(
        displayName: String? = null,
        avatarDataUrl: String? = null,
        clearAvatar: Boolean = false
    ): BootstrapPayloadDto = executeProtected {
        val payload = bffGateway.updateProfile(
            UpdateProfileRequestDto(
                displayName = displayName,
                avatarDataUrl = avatarDataUrl,
                clearAvatar = clearAvatar
            )
        )
        applyBootstrap(payload)
        payload
    }

    suspend fun clearStudyData(): BootstrapPayloadDto = executeProtected {
        val payload = bffGateway.clearStudyData()
        applyBootstrap(payload)
        payload
    }

    suspend fun signOut() {
        runCatching { bffGateway.logout() }
        purgeLocalSession()
    }

    private suspend fun executeAndApplyAuth(block: suspend () -> AuthPayloadDto): AuthPayloadDto {
        val payload = block()
        applyAuthPayload(payload)
        return payload
    }

    private suspend fun <T> executeProtected(block: suspend () -> T): T {
        return try {
            block()
        } catch (unauth: BffApiException.Unauthenticated) {
            purgeLocalSession()
            throw unauth
        } catch (mfa: BffApiException.MfaRequired) {
            downgradeToMfaStep(mfa.nextStep)
            throw mfa
        }
    }

    private suspend fun applyAuthPayload(payload: AuthPayloadDto) = syncMutex.withLock {
        val previousUid = preferencesRepository.currentState().authUid
        if (previousUid != null && previousUid != payload.user.authUid) {
            attemptRepository.clearAllStudyData()
            promptRepository.clearCache()
            _dashboardSummary.value = DashboardSummarySnapshot()
        }

        tokenRef.set(payload.sessionToken)
        _activeChallenge.value = payload.challenge

        if (payload.mfaVerified && payload.nextStep == NextAuthStepDto.NONE) {
            _isSyncing.value = true
            try {
                val bootstrap = bffGateway.fetchBootstrap()
                applyBootstrapUnlocked(bootstrap)
                runCatching {
                    promptRepository.getWritingPrompts()
                    promptRepository.getSpeakingPrompts()
                }
            } finally {
                _isSyncing.value = false
            }
            preferencesRepository.applyAuthSession(
                sessionToken = payload.sessionToken,
                mfaVerified = payload.mfaVerified,
                nextStep = payload.nextStep,
                authMethod = payload.authMethod,
                user = payload.user
            )
        } else {
            preferencesRepository.applyAuthSession(
                sessionToken = payload.sessionToken,
                mfaVerified = payload.mfaVerified,
                nextStep = payload.nextStep,
                authMethod = payload.authMethod,
                user = payload.user
            )
        }
    }

    private suspend fun applyBootstrap(payload: BootstrapPayloadDto) = syncMutex.withLock {
        applyBootstrapUnlocked(payload)
    }

    private suspend fun applyBootstrapUnlocked(payload: BootstrapPayloadDto) {
        preferencesRepository.applyServerSettings(payload.user, payload.settings)
        attemptRepository.replaceSyncedData(
            authUid = payload.user.authUid,
            attempts = payload.attempts.map { it.toDomain() },
            mistakes = payload.mistakes.map { it.toEntity() }
        )
        _dashboardSummary.value = payload.dashboard.toDomain()
    }

    private suspend fun downgradeToMfaStep(nextStep: NextAuthStepDto) {
        val current = preferencesRepository.currentState()
        val token = current.sessionToken ?: return
        val uid = current.authUid ?: return
        preferencesRepository.applyAuthSession(
            sessionToken = token,
            mfaVerified = false,
            nextStep = nextStep,
            authMethod = current.authMethod ?: "email_password",
            user = com.bandpilot.app.data.remote.BffUserDto(
                authUid = uid,
                displayName = current.signedInName ?: "Learner",
                email = current.signedInEmail,
                emailVerified = current.emailVerified,
                phoneE164 = current.phoneNumber,
                phoneVerified = current.phoneVerified,
                googleLinked = current.googleLinked,
                avatarDataUrl = current.profilePhotoPath
            )
        )
        attemptRepository.clearAllStudyData()
        promptRepository.clearCache()
        _dashboardSummary.value = DashboardSummarySnapshot()
    }

    private suspend fun purgeLocalSession() = syncMutex.withLock {
        tokenRef.set(null)
        _activeChallenge.value = null
        _bootstrapError.value = null
        preferencesRepository.signOutUser()
        attemptRepository.clearAllStudyData()
        promptRepository.clearCache()
        _dashboardSummary.value = DashboardSummarySnapshot()
    }
}
