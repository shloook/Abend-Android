package com.bandpilot.app.ui.rewards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.bandpilot.app.data.BffSessionCoordinator
import com.bandpilot.app.data.local.UserEntitlementState
import com.bandpilot.app.data.local.UserPreferencesRepository
import com.bandpilot.app.data.rewards.RewardDashboardState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RewardsUiState(
    val rewardsState: RewardDashboardState = RewardDashboardState(),
    val totalMocksCompleted: Int = 0,
    val entitlement: UserEntitlementState = UserEntitlementState()
)

sealed interface RewardsEvent {
    data object NavigateToWriting : RewardsEvent
    data object NavigateToSpeaking : RewardsEvent
    data object OpenPaywall : RewardsEvent
}

class RewardsViewModel(
    sessionCoordinator: BffSessionCoordinator,
    preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _events = MutableSharedFlow<RewardsEvent>()
    val events = _events.asSharedFlow()

    val uiState: StateFlow<RewardsUiState> = combine(
        sessionCoordinator.dashboardSummary,
        preferencesRepository.entitlementState
    ) { dashboard, entitlement ->
        RewardsUiState(
            rewardsState = dashboard.rewardsState,
            totalMocksCompleted = dashboard.totalMocksCompleted,
            entitlement = entitlement
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RewardsUiState()
    )

    fun onWritingClicked() {
        viewModelScope.launch {
            if (uiState.value.entitlement.canStartWriting()) {
                _events.emit(RewardsEvent.NavigateToWriting)
            } else {
                _events.emit(RewardsEvent.OpenPaywall)
            }
        }
    }

    fun onSpeakingClicked() {
        viewModelScope.launch {
            if (uiState.value.entitlement.canStartSpeaking()) {
                _events.emit(RewardsEvent.NavigateToSpeaking)
            } else {
                _events.emit(RewardsEvent.OpenPaywall)
            }
        }
    }

    class Factory(
        private val sessionCoordinator: BffSessionCoordinator,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RewardsViewModel(
                sessionCoordinator = sessionCoordinator,
                preferencesRepository = preferencesRepository
            ) as T
        }
    }
}
