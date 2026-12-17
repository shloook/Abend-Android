package com.bandpilot.app.ui.writing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.bandpilot.app.data.BffSessionCoordinator
import com.bandpilot.app.data.local.UserPreferencesRepository
import com.bandpilot.app.data.prompts.PromptRepository
import com.bandpilot.app.data.prompts.WritingPrompt
import com.bandpilot.app.data.prompts.WritingTaskType
import com.bandpilot.app.data.remote.BandScoreMath
import com.bandpilot.app.data.remote.BffApiException
import com.bandpilot.app.data.remote.ExamModule
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

data class WritingUiState(
    val isLoadingPrompts: Boolean = true,
    val selectedTaskType: WritingTaskType = WritingTaskType.TASK_2,
    val filteredPrompts: List<WritingPrompt> = emptyList(),
    val promptIndex: Int = 0,
    val currentPrompt: WritingPrompt? = null,
    val responseText: String = "",
    val wordCount: Int = 0,
    val remainingSeconds: Int = 40 * 60,
    val totalDurationSeconds: Int = 40 * 60,
    val hasStarted: Boolean = false,
    val isTimerRunning: Boolean = false,
    val isTimeExpired: Boolean = false,
    val showPauseExitDialog: Boolean = false,
    val isPromptCollapsed: Boolean = false,
    val isSubmitting: Boolean = false,
    val promptLoadError: String? = null,
    val errorMessage: String? = null,
    val isValidationError: Boolean = false,
    val canRecoverWithServerRetry: Boolean = false,
    val canResumeTimerAfterError: Boolean = false
) {
    val minWords: Int
        get() = currentPrompt?.minWords ?: if (selectedTaskType == WritingTaskType.TASK_1) 150 else 250

    val isWordMinimumMet: Boolean
        get() = wordCount >= minWords
}

sealed interface WritingEvent {
    data class NavigateToReport(
        val attemptId: Long,
        val showPostFreeMockPaywall: Boolean
    ) : WritingEvent

    data object ExitToHome : WritingEvent
}

class WritingViewModel(
    private val initialPromptId: String?,
    private val promptRepository: PromptRepository,
    private val sessionCoordinator: BffSessionCoordinator,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(WritingUiState())
    val uiState: StateFlow<WritingUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<WritingEvent>()
    val events = _events.asSharedFlow()

    private var allPrompts: List<WritingPrompt> = emptyList()
    private var timerJob: Job? = null
    private var timerWasRunningBeforeSubmit: Boolean = false

    init {
        loadPrompts()
    }

    fun retryLoadPrompts() {
        _uiState.update { it.copy(isLoadingPrompts = true, promptLoadError = null) }
        loadPrompts()
    }

    private fun loadPrompts() {
        viewModelScope.launch {
            try {
                allPrompts = promptRepository.getWritingPrompts()
                if (allPrompts.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            isLoadingPrompts = false,
                            promptLoadError = "No IELTS writing prompts were found. Tap Retry to reload."
                        )
                    }
                    return@launch
                }
                val initial = initialPromptId?.let { id -> allPrompts.firstOrNull { it.id == id } }
                val taskType = initial?.taskType ?: WritingTaskType.TASK_2
                applyTaskTypeSelection(taskType, initial?.id)
            } catch (ce: CancellationException) {
                throw ce
            } catch (ex: Throwable) {
                _uiState.update {
                    it.copy(
                        isLoadingPrompts = false,
                        promptLoadError = ex.message ?: "Unable to load IELTS writing prompts. Tap Retry."
                    )
                }
            }
        }
    }

    fun selectTaskType(taskType: WritingTaskType) {
        if (_uiState.value.hasStarted && _uiState.value.responseText.isNotBlank()) return
        applyTaskTypeSelection(taskType, null)
    }

    fun cycleNextPrompt() {
        val current = _uiState.value
        if (current.filteredPrompts.isEmpty()) return
        val nextIndex = (current.promptIndex + 1) % current.filteredPrompts.size
        val nextPrompt = current.filteredPrompts[nextIndex]
        val seconds = nextPrompt.durationMinutes * 60
        stopTimerInternal()
        _uiState.update {
            it.copy(
                promptIndex = nextIndex,
                currentPrompt = nextPrompt,
                remainingSeconds = seconds,
                totalDurationSeconds = seconds,
                hasStarted = false,
                isTimerRunning = false,
                isTimeExpired = false,
                errorMessage = null,
                isValidationError = false,
                canRecoverWithServerRetry = false,
                canResumeTimerAfterError = false
            )
        }
    }

    fun startOrResumeTimer() {
        val state = _uiState.value
        if (state.isTimeExpired || state.isSubmitting) return
        if (state.isTimerRunning) return
        _uiState.update {
            it.copy(
                hasStarted = true,
                isTimerRunning = true,
                showPauseExitDialog = false
            )
        }
        startTimerLoop()
    }

    fun onResponseChanged(newText: String) {
        val count = BandScoreMath.countWords(newText)
        val shouldAutoStart = !_uiState.value.hasStarted && newText.isNotEmpty()
        _uiState.update {
            it.copy(
                responseText = newText,
                wordCount = count,
                errorMessage = null,
                isValidationError = false,
                canRecoverWithServerRetry = false,
                canResumeTimerAfterError = false
            )
        }
        if (shouldAutoStart) {
            startOrResumeTimer()
        }
    }

    fun togglePromptCollapsed() {
        _uiState.update { it.copy(isPromptCollapsed = !it.isPromptCollapsed) }
    }

    fun requestPauseOrExit() {
        val state = _uiState.value
        if (!state.hasStarted && state.responseText.isBlank()) {
            viewModelScope.launch { _events.emit(WritingEvent.ExitToHome) }
            return
        }
        stopTimerInternal()
        _uiState.update {
            it.copy(
                isTimerRunning = false,
                showPauseExitDialog = true
            )
        }
    }

    fun dismissPauseDialogAndResume() {
        _uiState.update { it.copy(showPauseExitDialog = false) }
        if (!_uiState.value.isTimeExpired) {
            startOrResumeTimer()
        }
    }

    fun confirmExitToHome() {
        stopTimerInternal()
        _uiState.update { it.copy(showPauseExitDialog = false, isTimerRunning = false) }
        viewModelScope.launch {
            _events.emit(WritingEvent.ExitToHome)
        }
    }

    fun dismissErrorAndResume() {
        val current = _uiState.value
        val shouldResumeTimer = timerWasRunningBeforeSubmit &&
            !current.isTimeExpired &&
            current.remainingSeconds > 0
        timerWasRunningBeforeSubmit = false
        _uiState.update {
            it.copy(
                errorMessage = null,
                isValidationError = false,
                canRecoverWithServerRetry = false,
                canResumeTimerAfterError = false
            )
        }
        if (shouldResumeTimer) {
            startOrResumeTimer()
        }
    }

    fun submitForGrading() {
        val state = _uiState.value
        val prompt = state.currentPrompt ?: return
        if (state.isSubmitting) return

        val trimmed = state.responseText.trim()
        if (trimmed.length < 15) {
            val remainingChars = (15 - trimmed.length).coerceAtLeast(1)
            _uiState.update {
                it.copy(
                    errorMessage = "Write at least a few sentences before requesting Band grading ($remainingChars more chars needed).",
                    isValidationError = true,
                    canRecoverWithServerRetry = false,
                    canResumeTimerAfterError = false
                )
            }
            return
        }

        timerWasRunningBeforeSubmit = state.isTimerRunning
        stopTimerInternal()
        _uiState.update {
            it.copy(
                isTimerRunning = false,
                isSubmitting = true,
                errorMessage = null,
                isValidationError = false,
                canRecoverWithServerRetry = false,
                canResumeTimerAfterError = false
            )
        }

        viewModelScope.launch {
            val entitlementBefore = preferencesRepository.entitlementState.first()
            val module = when (prompt.taskType) {
                WritingTaskType.TASK_1 -> ExamModule.WRITING_TASK_1
                WritingTaskType.TASK_2 -> ExamModule.WRITING_TASK_2
            }
            val elapsedSeconds = (state.totalDurationSeconds - state.remainingSeconds).coerceAtLeast(1)

            try {
                val attempt = sessionCoordinator.gradeAndSyncSession(
                    module = module,
                    promptId = prompt.id,
                    responseText = trimmed,
                    durationSeconds = elapsedSeconds
                )

                val usedFreeMockNow = entitlementBefore.shouldShowPostWritingPaywall()
                if (!entitlementBefore.hasExamPass) {
                    preferencesRepository.markFreeWritingUsed()
                }

                timerWasRunningBeforeSubmit = false
                _uiState.update { it.copy(isSubmitting = false) }
                _events.emit(
                    WritingEvent.NavigateToReport(
                        attemptId = attempt.id,
                        showPostFreeMockPaywall = usedFreeMockNow
                    )
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (ex: BffApiException) {
                val canResume = !state.isTimeExpired && state.remainingSeconds > 0
                val fallbackHint = when (ex) {
                    is BffApiException.RateLimited ->
                        "${ex.message ?: "Grading server is busy right now."} Your essay draft is preserved—retry shortly."
                    is BffApiException.Unauthenticated, is BffApiException.MfaRequired ->
                        ex.message ?: "Verify your account before submitting to the BandPilot server."
                    else ->
                        ex.message ?: "Unable to reach the BandPilot grading server. Your draft is safe—retry when connected."
                }
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = fallbackHint,
                        isValidationError = false,
                        canRecoverWithServerRetry = true,
                        canResumeTimerAfterError = canResume
                    )
                }
            } catch (ex: Throwable) {
                val canResume = !state.isTimeExpired && state.remainingSeconds > 0
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = ex.message ?: "Unexpected error while submitting to server. Your draft is safe—retry.",
                        isValidationError = false,
                        canRecoverWithServerRetry = true,
                        canResumeTimerAfterError = canResume
                    )
                }
            }
        }
    }

    private fun applyTaskTypeSelection(taskType: WritingTaskType, selectId: String?) {
        val matching = allPrompts.filter { it.taskType == taskType }
        val index = selectId?.let { id -> matching.indexOfFirst { it.id == id }.takeIf { it >= 0 } } ?: 0
        val prompt = matching.getOrNull(index)
        val seconds = (prompt?.durationMinutes ?: if (taskType == WritingTaskType.TASK_1) 20 else 40) * 60
        stopTimerInternal()
        _uiState.update {
            it.copy(
                isLoadingPrompts = false,
                selectedTaskType = taskType,
                filteredPrompts = matching,
                promptIndex = index,
                currentPrompt = prompt,
                remainingSeconds = seconds,
                totalDurationSeconds = seconds,
                hasStarted = false,
                isTimerRunning = false,
                isTimeExpired = false,
                promptLoadError = null,
                errorMessage = null,
                isValidationError = false,
                canRecoverWithServerRetry = false,
                canResumeTimerAfterError = false
            )
        }
    }

    private fun startTimerLoop() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1_000L)
                val current = _uiState.value
                if (!current.isTimerRunning) break
                if (current.remainingSeconds <= 1) {
                    _uiState.update {
                        it.copy(
                            remainingSeconds = 0,
                            isTimerRunning = false,
                            isTimeExpired = true
                        )
                    }
                    break
                } else {
                    _uiState.update { it.copy(remainingSeconds = it.remainingSeconds - 1) }
                }
            }
        }
    }

    private fun stopTimerInternal() {
        timerJob?.cancel()
        timerJob = null
    }

    override fun onCleared() {
        stopTimerInternal()
        super.onCleared()
    }

    class Factory(
        private val initialPromptId: String?,
        private val promptRepository: PromptRepository,
        private val sessionCoordinator: BffSessionCoordinator,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WritingViewModel(
                initialPromptId = initialPromptId,
                promptRepository = promptRepository,
                sessionCoordinator = sessionCoordinator,
                preferencesRepository = preferencesRepository
            ) as T
        }
    }
}
