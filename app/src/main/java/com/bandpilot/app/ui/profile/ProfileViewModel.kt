package com.bandpilot.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.bandpilot.app.data.BffSessionCoordinator
import com.bandpilot.app.data.billing.BillingGateway
import com.bandpilot.app.data.billing.BillingOutcome
import com.bandpilot.app.data.local.AttemptRepository
import com.bandpilot.app.data.local.UserEntitlementState
import com.bandpilot.app.data.local.UserPreferencesRepository
import com.bandpilot.app.data.remote.BandScoreMath
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProfileUiState(
    val entitlement: UserEntitlementState = UserEntitlementState(),
    val totalMocksCompleted: Int = 0,
    val totalMistakesSaved: Int = 0,
    val estimatedBand: Double? = null,
    val currentStreakDays: Int = 0,
    val isRestoring: Boolean = false,
    val statusMessage: String? = null
)

class ProfileViewModel(
    attemptRepository: AttemptRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val billingGateway: BillingGateway,
    private val sessionCoordinator: BffSessionCoordinator
) : ViewModel() {

    private val isRestoring = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)

    private val transientState = combine(isRestoring, statusMessage) { restoring, msg ->
        restoring to msg
    }

    val uiState: StateFlow<ProfileUiState> = combine(
        attemptRepository.observeRecentAttempts(limit = 50),
        attemptRepository.observeMistakeLog(),
        sessionCoordinator.dashboardSummary,
        preferencesRepository.entitlementState,
        transientState
    ) { attempts, mistakes, dashboard, entitlement, (restoring, message) ->
        ProfileUiState(
            entitlement = entitlement,
            totalMocksCompleted = maxOf(dashboard.totalMocksCompleted, attempts.size),
            totalMistakesSaved = mistakes.size,
            estimatedBand = dashboard.estimatedBand,
            currentStreakDays = dashboard.rewardsState.streak.currentStreakDays,
            isRestoring = restoring,
            statusMessage = message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProfileUiState()
    )

    fun setDarkTheme(isDark: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setDarkTheme(isDark)
            runCatching { sessionCoordinator.updateSettings(isDarkTheme = isDark) }
        }
    }

    fun setSoundEffectsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setSoundEffectsEnabled(enabled)
            runCatching { sessionCoordinator.updateSettings(soundEffectsEnabled = enabled) }
        }
    }

    fun setTargetBand(band: Double) {
        viewModelScope.launch {
            preferencesRepository.setTargetBand(band)
            runCatching {
                sessionCoordinator.updateSettings(targetBand = band)
                statusMessage.value = "Target Band synced to ${BandScoreMath.formatBand(band)}"
            }.onFailure {
                statusMessage.value = "Target Band saved locally (${BandScoreMath.formatBand(band)})"
            }
        }
    }

    fun signIn(email: String, password: String): String? = null

    fun signUp(name: String, email: String, password: String): String? = null

    fun signOut() {
        viewModelScope.launch {
            sessionCoordinator.signOut()
            statusMessage.value = "Signed out securely."
        }
    }

    fun updateProfilePhoto(avatarDataUrl: String) {
        viewModelScope.launch {
            runCatching {
                sessionCoordinator.updateProfile(avatarDataUrl = avatarDataUrl)
                statusMessage.value = "Profile photo synced to your account"
            }.onFailure { err ->
                statusMessage.value = err.message ?: "Unable to sync profile photo."
            }
        }
    }

    fun removeProfilePhoto() {
        viewModelScope.launch {
            runCatching {
                sessionCoordinator.updateProfile(clearAvatar = true)
                statusMessage.value = "Switched back to letter avatar"
            }.onFailure { err ->
                statusMessage.value = err.message ?: "Unable to update profile photo."
            }
        }
    }

    fun restorePurchases() {
        if (isRestoring.value) return
        viewModelScope.launch {
            isRestoring.value = true
            when (val outcome = billingGateway.restorePurchases()) {
                BillingOutcome.Unlocked -> {
                    statusMessage.value = "All sessions are unlocked via BandPilot BFF."
                }
                BillingOutcome.NoPurchaseFound -> {
                    statusMessage.value = "No separate store purchase required."
                }
                BillingOutcome.Cancelled -> {
                    statusMessage.value = null
                }
                is BillingOutcome.Error -> {
                    statusMessage.value = outcome.message
                }
            }
            isRestoring.value = false
        }
    }

    fun clearStudyData() {
        viewModelScope.launch {
            runCatching {
                sessionCoordinator.clearStudyData()
                statusMessage.value = "All mock history & mistake logs cleared on your account."
            }.onFailure { err ->
                statusMessage.value = err.message ?: "Failed to clear cloud history."
            }
        }
    }

    fun showInfoMessage(message: String) {
        statusMessage.value = message
    }

    fun dismissStatusMessage() {
        statusMessage.value = null
    }

    class Factory(
        private val attemptRepository: AttemptRepository,
        private val preferencesRepository: UserPreferencesRepository,
        private val billingGateway: BillingGateway,
        private val sessionCoordinator: BffSessionCoordinator
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ProfileViewModel(
                attemptRepository = attemptRepository,
                preferencesRepository = preferencesRepository,
                billingGateway = billingGateway,
                sessionCoordinator = sessionCoordinator
            ) as T
        }
    }
}
