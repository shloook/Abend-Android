package com.bandpilot.app.ui.report

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.bandpilot.app.data.BffSessionCoordinator
import com.bandpilot.app.data.local.AttemptRepository
import com.bandpilot.app.data.local.GradedAttempt
import com.bandpilot.app.data.local.UserPreferencesRepository
import com.bandpilot.app.data.remote.SentenceUpgradeDto
import com.bandpilot.app.data.rewards.DigitalReward
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ReportUiState(
    val isLoading: Boolean = true,
    val attempt: GradedAttempt? = null,
    val savedOriginals: Set<String> = emptySet(),
    val hasExamPass: Boolean = true,
    val unlockedRewards: List<DigitalReward> = emptyList(),
    val streakDays: Int = 0
)

class ReportViewModel(
    private val attemptId: Long,
    attemptRepository: AttemptRepository,
    preferencesRepository: UserPreferencesRepository,
    private val sessionCoordinator: BffSessionCoordinator
) : ViewModel() {

    private val serverAttemptFallback = MutableStateFlow<GradedAttempt?>(null)
    private val isFetchingAttempt = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            isFetchingAttempt.value = true
            runCatching { sessionCoordinator.fetchAttemptFromServer(attemptId) }
                .onSuccess { serverAttemptFallback.value = it }
            isFetchingAttempt.value = false
        }
    }

    private val attemptState = combine(
        attemptRepository.observeAttempt(attemptId),
        serverAttemptFallback,
        isFetchingAttempt
    ) { cached, remote, loading ->
        Triple(cached ?: remote, loading, Unit)
    }

    val uiState: StateFlow<ReportUiState> = combine(
        attemptState,
        attemptRepository.observeSavedUpgradeOriginals(attemptId),
        sessionCoordinator.dashboardSummary,
        preferencesRepository.entitlementState
    ) { (attempt, fetching, _), savedOriginals, dashboard, entitlement ->
        ReportUiState(
            isLoading = attempt == null && fetching,
            attempt = attempt,
            savedOriginals = savedOriginals,
            hasExamPass = entitlement.hasExamPass,
            unlockedRewards = dashboard.rewardsState.rewards.filter { it.isUnlocked },
            streakDays = dashboard.rewardsState.streak.currentStreakDays
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReportUiState()
    )

    fun saveUpgradeToMistakeLog(upgrade: SentenceUpgradeDto) {
        val attempt = uiState.value.attempt ?: return
        viewModelScope.launch {
            runCatching {
                sessionCoordinator.saveMistakeUpgrade(
                    attemptId = attempt.id,
                    module = attempt.module,
                    upgrade = upgrade
                )
            }
        }
    }

    fun saveAllUpgradesToMistakeLog() {
        val attempt = uiState.value.attempt ?: return
        viewModelScope.launch {
            runCatching {
                sessionCoordinator.saveAllMistakeUpgrades(
                    attemptId = attempt.id,
                    module = attempt.module,
                    upgrades = attempt.grade.sentenceUpgrades
                )
            }
        }
    }

    class Factory(
        private val attemptId: Long,
        private val attemptRepository: AttemptRepository,
        private val preferencesRepository: UserPreferencesRepository,
        private val sessionCoordinator: BffSessionCoordinator
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ReportViewModel(
                attemptId = attemptId,
                attemptRepository = attemptRepository,
                preferencesRepository = preferencesRepository,
                sessionCoordinator = sessionCoordinator
            ) as T
        }
    }
}
