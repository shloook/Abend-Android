package com.bandpilot.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.bandpilot.app.data.BffSessionCoordinator
import com.bandpilot.app.data.local.UserEntitlementState
import com.bandpilot.app.data.local.UserPreferencesRepository
import com.bandpilot.app.data.remote.AuthConfigDto
import com.bandpilot.app.data.remote.NextAuthStepDto
import com.bandpilot.app.data.remote.OtpChallengeDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AuthPrimaryTab {
    EMAIL,
    GOOGLE,
    PHONE
}

enum class EmailAuthMode {
    SIGN_IN,
    REGISTER
}

data class AuthUiState(
    val entitlement: UserEntitlementState = UserEntitlementState(),
    val authConfig: AuthConfigDto = AuthConfigDto(),
    val selectedTab: AuthPrimaryTab = AuthPrimaryTab.EMAIL,
    val emailMode: EmailAuthMode = EmailAuthMode.SIGN_IN,
    val activeChallenge: OtpChallengeDto? = null,
    val phoneLoginChallengeSent: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null
) {
    val activeMfaStep: NextAuthStepDto?
        get() = if (entitlement.isSignedIn && !entitlement.isFullyVerified) {
            when (entitlement.nextAuthStep) {
                NextAuthStepDto.NONE -> {
                    if (!entitlement.emailVerified) NextAuthStepDto.VERIFY_EMAIL
                    else if (!entitlement.phoneVerified) NextAuthStepDto.ENROLL_PHONE_OTP
                    else NextAuthStepDto.VERIFY_PHONE_OTP
                }
                else -> entitlement.nextAuthStep
            }
        } else {
            null
        }
}

class AuthViewModel(
    private val sessionCoordinator: BffSessionCoordinator,
    preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val selectedTab = MutableStateFlow(AuthPrimaryTab.EMAIL)
    private val emailMode = MutableStateFlow(EmailAuthMode.SIGN_IN)
    private val phoneLoginChallengeSent = MutableStateFlow(false)
    private val isLoading = MutableStateFlow(false)
    private val localFeedback = MutableStateFlow<Pair<String?, String?>>(null to null) // error to info

    private data class AuthTransientInputs(
        val tab: AuthPrimaryTab,
        val emailMode: EmailAuthMode,
        val phoneLoginSent: Boolean,
        val loading: Boolean,
        val feedback: Pair<String?, String?>
    )

    private val transientInputs = combine(
        selectedTab,
        emailMode,
        phoneLoginChallengeSent,
        isLoading,
        localFeedback
    ) { tab, mode, phoneSent, loading, feedback ->
        AuthTransientInputs(tab, mode, phoneSent, loading, feedback)
    }

    val uiState: StateFlow<AuthUiState> = combine(
        preferencesRepository.entitlementState,
        sessionCoordinator.authConfig,
        sessionCoordinator.activeChallenge,
        sessionCoordinator.deepLinkError,
        transientInputs
    ) { entitlement, config, challenge, deepLinkErr, inputs ->
        AuthUiState(
            entitlement = entitlement,
            authConfig = config,
            selectedTab = inputs.tab,
            emailMode = inputs.emailMode,
            activeChallenge = challenge,
            phoneLoginChallengeSent = inputs.phoneLoginSent,
            isLoading = inputs.loading,
            errorMessage = deepLinkErr ?: inputs.feedback.first,
            infoMessage = inputs.feedback.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AuthUiState()
    )

    init {
        viewModelScope.launch {
            sessionCoordinator.refreshAuthConfig()
        }
    }

    fun selectTab(tab: AuthPrimaryTab) {
        selectedTab.value = tab
        clearMessages()
    }

    fun selectEmailMode(mode: EmailAuthMode) {
        emailMode.value = mode
        clearMessages()
    }

    fun googleOAuthStartUrl(): String = sessionCoordinator.googleOAuthStartUrl()

    fun submitEmailAuth(name: String, email: String, password: String) {
        if (isLoading.value) return
        clearMessages()
        viewModelScope.launch {
            isLoading.value = true
            try {
                if (emailMode.value == EmailAuthMode.REGISTER) {
                    sessionCoordinator.registerWithEmail(name, email, password)
                    localFeedback.value = null to "Account created! Complete email & phone verification to unlock your BandPilot workspace."
                } else {
                    sessionCoordinator.loginWithEmail(email, password)
                    localFeedback.value = null to "Credentials accepted. Complete verification to restore your workspace."
                }
            } catch (t: Throwable) {
                localFeedback.value = (t.message ?: "Authentication failed.") to null
            } finally {
                isLoading.value = false
            }
        }
    }

    fun startPhoneLogin(phone: String) {
        if (isLoading.value) return
        clearMessages()
        viewModelScope.launch {
            isLoading.value = true
            try {
                sessionCoordinator.startPhoneLogin(phone)
                phoneLoginChallengeSent.value = true
                localFeedback.value = null to "SMS verification code sent."
            } catch (t: Throwable) {
                localFeedback.value = (t.message ?: "Could not start phone login.") to null
            } finally {
                isLoading.value = false
            }
        }
    }

    fun verifyPhoneLogin(phone: String, code: String) {
        if (isLoading.value) return
        clearMessages()
        viewModelScope.launch {
            isLoading.value = true
            try {
                val challengeId = uiState.value.activeChallenge?.challengeId
                sessionCoordinator.verifyPhoneLogin(challengeId, phone, code)
                phoneLoginChallengeSent.value = false
                localFeedback.value = null to "Phone verified. Complete email MFA code below."
            } catch (t: Throwable) {
                localFeedback.value = (t.message ?: "Invalid SMS verification code.") to null
            } finally {
                isLoading.value = false
            }
        }
    }

    fun resendEmailOtp() {
        if (isLoading.value) return
        clearMessages()
        viewModelScope.launch {
            isLoading.value = true
            try {
                sessionCoordinator.resendEmailVerification()
                localFeedback.value = null to "New 6-digit email verification code sent."
            } catch (t: Throwable) {
                localFeedback.value = (t.message ?: "Could not send email code.") to null
            } finally {
                isLoading.value = false
            }
        }
    }

    fun verifyEmailOtp(code: String) {
        if (isLoading.value) return
        clearMessages()
        viewModelScope.launch {
            isLoading.value = true
            try {
                val challengeId = uiState.value.activeChallenge?.challengeId
                sessionCoordinator.verifyEmailOtp(challengeId, code)
                localFeedback.value = null to "Email verified!"
            } catch (t: Throwable) {
                localFeedback.value = (t.message ?: "Incorrect email verification code.") to null
            } finally {
                isLoading.value = false
            }
        }
    }

    fun sendPhoneMfaOtp(phoneInput: String?) {
        if (isLoading.value) return
        clearMessages()
        viewModelScope.launch {
            isLoading.value = true
            try {
                val cleanPhone = phoneInput?.trim()?.takeIf { it.isNotEmpty() }
                    ?: uiState.value.entitlement.phoneNumber
                sessionCoordinator.sendPhoneOtp(cleanPhone)
                localFeedback.value = null to "6-digit SMS OTP dispatched."
            } catch (t: Throwable) {
                localFeedback.value = (t.message ?: "Failed to dispatch SMS OTP.") to null
            } finally {
                isLoading.value = false
            }
        }
    }

    fun verifyPhoneMfaOtp(phoneInput: String?, code: String) {
        if (isLoading.value) return
        clearMessages()
        viewModelScope.launch {
            isLoading.value = true
            try {
                val cleanPhone = phoneInput?.trim()?.takeIf { it.isNotEmpty() }
                    ?: uiState.value.entitlement.phoneNumber
                val challengeId = uiState.value.activeChallenge?.challengeId
                sessionCoordinator.verifyPhoneOtp(challengeId, cleanPhone, code)
                localFeedback.value = null to "MFA complete! Syncing your data..."
            } catch (t: Throwable) {
                localFeedback.value = (t.message ?: "Incorrect SMS OTP code.") to null
            } finally {
                isLoading.value = false
            }
        }
    }

    fun switchAccount() {
        viewModelScope.launch {
            isLoading.value = true
            phoneLoginChallengeSent.value = false
            sessionCoordinator.signOut()
            clearMessages()
            isLoading.value = false
        }
    }

    fun clearMessages() {
        sessionCoordinator.clearDeepLinkError()
        localFeedback.value = null to null
    }

    class Factory(
        private val sessionCoordinator: BffSessionCoordinator,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AuthViewModel(
                sessionCoordinator = sessionCoordinator,
                preferencesRepository = preferencesRepository
            ) as T
        }
    }
}
