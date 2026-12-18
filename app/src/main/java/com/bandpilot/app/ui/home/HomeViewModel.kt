package com.bandpilot.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.bandpilot.app.data.BffSessionCoordinator
import com.bandpilot.app.data.billing.BillingGateway
import com.bandpilot.app.data.local.AttemptRepository
import com.bandpilot.app.data.local.GradedAttempt
import com.bandpilot.app.data.local.MistakeLogEntity
import com.bandpilot.app.data.local.UserEntitlementState
import com.bandpilot.app.data.local.UserPreferencesRepository
import com.bandpilot.app.data.rewards.DigitalReward
import com.bandpilot.app.data.rewards.RewardDashboardState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HomeHistoryTab {
    RECENT_MOCKS,
    MISTAKE_LOG
}

data class CriteriaAverageSummary(
    val taskResponse: Double? = null,
    val cohesion: Double? = null,
    val lexical: Double? = null,
    val grammar: Double? = null,
    val hasEvaluatedData: Boolean = false
)

data class HomeUiState(
    val estimatedBand: Double? = null,
    val criteriaSummary: CriteriaAverageSummary = CriteriaAverageSummary(),
    val rewardsState: RewardDashboardState = RewardDashboardState(),
    val newlyUnlockedReward: DigitalReward? = null,
    val writingTrendBars: List<Float> = emptyList(),
    val speakingTrendBars: List<Float> = emptyList(),
    val totalMocksCompleted: Int = 0,
    val writingMocksCount: Int = 0,
    val speakingMocksCount: Int = 0,
    val latestWritingBand: Double? = null,
    val latestSpeakingBand: Double? = null,
    val latestAttemptDurationSec: Int = 0,
    val entitlement: UserEntitlementState = UserEntitlementState(),
    val recentAttempts: List<GradedAttempt> = emptyList(),
    val mistakeLog: List<MistakeLogEntity> = emptyList(),
    val selectedTab: HomeHistoryTab = HomeHistoryTab.RECENT_MOCKS,
    val isSyncing: Boolean = false,
    val syncError: String? = null
)

sealed interface HomeEvent {
    data object NavigateToWriting : HomeEvent
    data object NavigateToSpeaking : HomeEvent
    data class NavigateToReport(val attemptId: Long) : HomeEvent
    data class OpenPaywall(val triggerLabel: String) : HomeEvent
}

class HomeViewModel(
    attemptRepository: AttemptRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val billingGateway: BillingGateway,
    private val sessionCoordinator: BffSessionCoordinator
) : ViewModel() {

    private val selectedTab = MutableStateFlow(HomeHistoryTab.RECENT_MOCKS)
    private val _events = MutableSharedFlow<HomeEvent>()
    val events = _events.asSharedFlow()

    private val syncStatus = combine(
        sessionCoordinator.isSyncing,
        sessionCoordinator.bootstrapError
    ) { syncing, err -> syncing to err }

    private val repoData = combine(
        attemptRepository.observeRecentAttempts(limit = 50),
        attemptRepository.observeMistakeLog(),
        sessionCoordinator.dashboardSummary,
        preferencesRepository.entitlementState
    ) { attempts, mistakes, dashboard, entitlement ->
        HomeDataSlice(attempts, mistakes, dashboard, entitlement)
    }

    private data class HomeDataSlice(
        val attempts: List<GradedAttempt>,
        val mistakes: List<MistakeLogEntity>,
        val dashboard: com.bandpilot.app.data.rewards.DashboardSummarySnapshot,
        val entitlement: UserEntitlementState
    )

    val uiState: StateFlow<HomeUiState> = combine(
        repoData,
        selectedTab,
        syncStatus
    ) { data, tab, (syncing, syncErr) ->
        val dashboard = data.dashboard
        val summary = CriteriaAverageSummary(
            taskResponse = dashboard.criteriaSummary.taskResponse,
            cohesion = dashboard.criteriaSummary.cohesion,
            lexical = dashboard.criteriaSummary.lexical,
            grammar = dashboard.criteriaSummary.grammar,
            hasEvaluatedData = dashboard.criteriaSummary.hasEvaluatedData
        )

        HomeUiState(
            estimatedBand = dashboard.estimatedBand,
            criteriaSummary = summary,
            rewardsState = dashboard.rewardsState,
            newlyUnlockedReward = dashboard.newlyUnlockedReward,
            writingTrendBars = dashboard.writingTrendBars,
            speakingTrendBars = dashboard.speakingTrendBars,
            totalMocksCompleted = dashboard.totalMocksCompleted,
            writingMocksCount = dashboard.writingMocksCount,
            speakingMocksCount = dashboard.speakingMocksCount,
            latestWritingBand = dashboard.latestWritingBand,
            latestSpeakingBand = dashboard.latestSpeakingBand,
            latestAttemptDurationSec = dashboard.latestAttemptDurationSec,
            entitlement = data.entitlement,
            recentAttempts = data.attempts,
            mistakeLog = data.mistakes,
            selectedTab = tab,
            isSyncing = syncing,
            syncError = syncErr
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = HomeUiState()
    )

    fun refreshFromServer() {
        viewModelScope.launch {
            runCatching { sessionCoordinator.refreshBootstrap() }
        }
    }

    fun selectTab(tab: HomeHistoryTab) {
        selectedTab.value = tab
    }

    fun onTimedWritingClicked() {
        viewModelScope.launch {
            val entitlement = uiState.value.entitlement
            if (entitlement.canStartWriting()) {
                _events.emit(HomeEvent.NavigateToWriting)
            } else {
                _events.emit(HomeEvent.OpenPaywall("Free Writing mock used"))
            }
        }
    }

    fun onSpeakingClicked() {
        viewModelScope.launch {
            val entitlement = uiState.value.entitlement
            if (entitlement.canStartSpeaking()) {
                _events.emit(HomeEvent.NavigateToSpeaking)
            } else {
                _events.emit(HomeEvent.OpenPaywall("Free Speaking mock used"))
            }
        }
    }

    fun onAttemptClicked(attemptId: Long) {
        viewModelScope.launch {
            _events.emit(HomeEvent.NavigateToReport(attemptId))
        }
    }

    fun onDeleteMistake(mistakeId: Long) {
        viewModelScope.launch {
            runCatching {
                sessionCoordinator.deleteMistake(mistakeId)
            }
        }
    }

    fun onResetDebugTrials() {
        viewModelScope.launch {
            billingGateway.resetDebugTrials()
        }
    }

    fun onToggleDebugPass(enabled: Boolean) {
        viewModelScope.launch {
            billingGateway.toggleDebugMockPurchase(enabled)
        }
    }

    fun onAcknowledgeReward(rewardId: String) {
        viewModelScope.launch {
            preferencesRepository.markRewardSeen(rewardId)
            runCatching {
                sessionCoordinator.acknowledgeAward(rewardId)
            }
        }
    }

    fun onDismissRecoveryBanner() {
        viewModelScope.launch {
            sessionCoordinator.dismissRecoveryPrompt()
        }
    }

    class Factory(
        private val attemptRepository: AttemptRepository,
        private val preferencesRepository: UserPreferencesRepository,
        private val billingGateway: BillingGateway,
        private val sessionCoordinator: BffSessionCoordinator
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(
                attemptRepository = attemptRepository,
                preferencesRepository = preferencesRepository,
                billingGateway = billingGateway,
                sessionCoordinator = sessionCoordinator
            ) as T
        }
    }
}
