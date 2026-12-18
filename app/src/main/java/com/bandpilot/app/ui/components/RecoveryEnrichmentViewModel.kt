package com.bandpilot.app.ui.components

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.bandpilot.app.data.BffSessionCoordinator
import com.bandpilot.app.data.local.UserEntitlementState
import com.bandpilot.app.data.local.UserPreferencesRepository
import com.bandpilot.app.data.remote.OtpChallengeDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RecoveryUiState(
    val entitlement: UserEntitlementState = UserEntitlementState(),
    val emailChallenge: OtpChallengeDto? = null,
    val phoneChallenge: OtpChallengeDto? = null,
    val isSendingEmail: Boolean = false,
    val isVerifyingEmail: Boolean = false,
    val isSendingPhone: Boolean = false,
    val isVerifyingPhone: Boolean = false,
    val isLaunchingGoogle: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

/**
 * Coordinates post-sign-in secondary authentication linking (Verified Email, Phone OTP,
 * and Google Account) while preserving the user's primary Auth UID.
 */
class RecoveryEnrichmentViewModel(
    private val sessionCoordinator: BffSessionCoordinator,
    preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val emailChallenge = MutableStateFlow<OtpChallengeDto?>(null)
    private val phoneChallenge = MutableStateFlow<OtpChallengeDto?>(null)
    private val loadingFlags = MutableStateFlow(LoadingFlags())
    private val feedback = MutableStateFlow<Pair<String?, String?>>(null to null)

    private data class LoadingFlags(
        val sendingEmail: Boolean = false,
        val verifyingEmail: Boolean = false,
        val sendingPhone: Boolean = false,
        val verifyingPhone: Boolean = false,
        val launchingGoogle: Boolean = false
    )

    val uiState: StateFlow<RecoveryUiState> = combine(
        preferencesRepository.entitlementState,
        emailChallenge,
        phoneChallenge,
        loadingFlags,
        feedback
    ) { entitlement, eChallenge, pChallenge, loading, msg ->
        RecoveryUiState(
            entitlement = entitlement,
            emailChallenge = eChallenge,
            phoneChallenge = pChallenge,
            isSendingEmail = loading.sendingEmail,
            isVerifyingEmail = loading.verifyingEmail,
            isSendingPhone = loading.sendingPhone,
            isVerifyingPhone = loading.verifyingPhone,
            isLaunchingGoogle = loading.launchingGoogle,
            errorMessage = msg.first,
            infoMessage = msg.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RecoveryUiState()
    )

    fun sendEmailLinkOtp(emailInput: String?) {
        if (loadingFlags.value.sendingEmail) return
        clearFeedback()
        viewModelScope.launch {
            loadingFlags.value = loadingFlags.value.copy(sendingEmail = true)
            try {
                val cleanEmail = emailInput?.trim()?.takeIf { it.isNotEmpty() }
                val challenge = sessionCoordinator.resendEmailVerification(cleanEmail)
                emailChallenge.value = challenge
                feedback.value = null to "Verification code sent to ${challenge.destination ?: "your email"}."
            } catch (t: Throwable) {
                feedback.value = (t.message ?: "Unable to send email code.") to null
            } finally {
                loadingFlags.value = loadingFlags.value.copy(sendingEmail = false)
            }
        }
    }

    fun verifyEmailLinkOtp(code: String) {
        if (loadingFlags.value.verifyingEmail) return
        clearFeedback()
        viewModelScope.launch {
            loadingFlags.value = loadingFlags.value.copy(verifyingEmail = true)
            try {
                sessionCoordinator.verifyEmailOtp(emailChallenge.value?.challengeId, code.trim())
                emailChallenge.value = null
                feedback.value = null to "Verified email linked to your recovery profile!"
            } catch (t: Throwable) {
                feedback.value = (t.message ?: "Invalid email verification code.") to null
            } finally {
                loadingFlags.value = loadingFlags.value.copy(verifyingEmail = false)
            }
        }
    }

    fun sendPhoneLinkOtp(phoneInput: String) {
        if (loadingFlags.value.sendingPhone) return
        clearFeedback()
        viewModelScope.launch {
            loadingFlags.value = loadingFlags.value.copy(sendingPhone = true)
            try {
                val challenge = sessionCoordinator.sendPhoneOtp(phoneInput.trim())
                phoneChallenge.value = challenge
                feedback.value = null to "SMS code sent to ${challenge.destination ?: "your phone"}."
            } catch (t: Throwable) {
                feedback.value = (t.message ?: "Unable to send SMS code.") to null
            } finally {
                loadingFlags.value = loadingFlags.value.copy(sendingPhone = false)
            }
        }
    }

    fun verifyPhoneLinkOtp(phoneInput: String, code: String) {
        if (loadingFlags.value.verifyingPhone) return
        clearFeedback()
        viewModelScope.launch {
            loadingFlags.value = loadingFlags.value.copy(verifyingPhone = true)
            try {
                sessionCoordinator.verifyPhoneOtp(
                    challengeId = phoneChallenge.value?.challengeId,
                    phone = phoneInput.trim(),
                    code = code.trim()
                )
                phoneChallenge.value = null
                feedback.value = null to "Phone OTP linked for instant recovery!"
            } catch (t: Throwable) {
                feedback.value = (t.message ?: "Invalid SMS verification code.") to null
            } finally {
                loadingFlags.value = loadingFlags.value.copy(verifyingPhone = false)
            }
        }
    }

    fun launchGoogleLink(onAuthorizeUrl: (String) -> Unit) {
        if (loadingFlags.value.launchingGoogle) return
        clearFeedback()
        viewModelScope.launch {
            loadingFlags.value = loadingFlags.value.copy(launchingGoogle = true)
            try {
                val url = sessionCoordinator.startGoogleLinkUrl()
                onAuthorizeUrl(url)
            } catch (t: Throwable) {
                feedback.value = (t.message ?: "Unable to start Google linking.") to null
            } finally {
                loadingFlags.value = loadingFlags.value.copy(launchingGoogle = false)
            }
        }
    }

    fun dismissBannerForever() {
        viewModelScope.launch {
            sessionCoordinator.dismissRecoveryPrompt()
        }
    }

    fun clearFeedback() {
        feedback.value = null to null
    }

    class Factory(
        private val sessionCoordinator: BffSessionCoordinator,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RecoveryEnrichmentViewModel(
                sessionCoordinator = sessionCoordinator,
                preferencesRepository = preferencesRepository
            ) as T
        }
    }
}
