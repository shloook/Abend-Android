package com.bandpilot.app.ui.speaking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.bandpilot.app.data.BffSessionCoordinator
import com.bandpilot.app.data.local.UserPreferencesRepository
import com.bandpilot.app.data.prompts.PromptRepository
import com.bandpilot.app.data.prompts.SpeakingPromptSet
import com.bandpilot.app.data.remote.BffApiException
import com.bandpilot.app.data.remote.ExamModule
import com.bandpilot.app.speech.SpeechCaptureController
import com.bandpilot.app.speech.SpeechCaptureState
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

enum class SpeakingStage(val title: String, val stepLabel: String) {
    PART_1_INTERVIEW("Part 1 · Interview", "1/3"),
    PART_2_PREP("Part 2 · Cue Card Prep", "2/3"),
    PART_2_TALK("Part 2 · Cue Card Talk", "2/3"),
    PART_3_DISCUSSION("Part 3 · Follow-Up", "3/3")
}

data class SpeakingUiState(
    val isLoading: Boolean = true,
    val sets: List<SpeakingPromptSet> = emptyList(),
    val setIndex: Int = 0,
    val currentSet: SpeakingPromptSet? = null,
    val stage: SpeakingStage = SpeakingStage.PART_1_INTERVIEW,
    val part1QuestionIndex: Int = 0,
    val part3QuestionIndex: Int = 0,
    val stageTimerSeconds: Int = 0,
    val isStageTimerRunning: Boolean = false,
    val part1Transcript: String = "",
    val part2Transcript: String = "",
    val part3Transcript: String = "",
    val speechState: SpeechCaptureState = SpeechCaptureState(),
    val showExitDialog: Boolean = false,
    val isSubmitting: Boolean = false,
    val promptLoadError: String? = null,
    val errorMessage: String? = null,
    val isValidationError: Boolean = false,
    val canRecoverWithServerRetry: Boolean = false
) {
    val activeTranscript: String
        get() = when (stage) {
            SpeakingStage.PART_1_INTERVIEW -> part1Transcript
            SpeakingStage.PART_2_PREP, SpeakingStage.PART_2_TALK -> part2Transcript
            SpeakingStage.PART_3_DISCUSSION -> part3Transcript
        }

    val combinedTranscript: String
        get() = buildString {
            if (part1Transcript.isNotBlank()) {
                append("[Part 1 Interview]\n").append(part1Transcript.trim()).append("\n\n")
            }
            if (part2Transcript.isNotBlank()) {
                append("[Part 2 Cue Card]\n").append(part2Transcript.trim()).append("\n\n")
            }
            if (part3Transcript.isNotBlank()) {
                append("[Part 3 Discussion]\n").append(part3Transcript.trim())
            }
        }.trim()

    val hasAnyContent: Boolean
        get() = part1Transcript.isNotBlank() || part2Transcript.isNotBlank() || part3Transcript.isNotBlank()
}

sealed interface SpeakingEvent {
    data class NavigateToReport(
        val attemptId: Long,
        val showPostFreeMockPaywall: Boolean
    ) : SpeakingEvent

    data object ExitToHome : SpeakingEvent
}

class SpeakingViewModel(
    private val initialPromptId: String?,
    private val promptRepository: PromptRepository,
    private val sessionCoordinator: BffSessionCoordinator,
    private val preferencesRepository: UserPreferencesRepository,
    private val speechController: SpeechCaptureController
) : ViewModel() {

    private val _uiState = MutableStateFlow(SpeakingUiState())
    val uiState: StateFlow<SpeakingUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<SpeakingEvent>()
    val events = _events.asSharedFlow()

    private var timerJob: Job? = null
    private var pausedStageDuringExit: SpeakingStage? = null
    private val sessionStartedAtMs: Long = System.currentTimeMillis()

    init {
        loadPromptSets()
        observeSpeechState()
    }

    fun retryLoadPromptSets() {
        _uiState.update { it.copy(isLoading = true, promptLoadError = null) }
        loadPromptSets()
    }

    private fun loadPromptSets() {
        viewModelScope.launch {
            try {
                val sets = promptRepository.getSpeakingPrompts()
                if (sets.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            promptLoadError = "No IELTS speaking prompt sets found. Tap Retry to reload."
                        )
                    }
                    return@launch
                }
                val index = initialPromptId?.let { id -> sets.indexOfFirst { it.id == id }.takeIf { it >= 0 } } ?: 0
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        sets = sets,
                        setIndex = index,
                        currentSet = sets.getOrNull(index),
                        promptLoadError = null
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (ex: Throwable) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        promptLoadError = ex.message ?: "Unable to load speaking prompts. Tap Retry."
                    )
                }
            }
        }
    }

    private fun observeSpeechState() {
        speechController.refreshCapabilities()
        viewModelScope.launch {
            speechController.state.collect { speech ->
                val liveText = speech.combinedTranscript
                _uiState.update { current ->
                    when (current.stage) {
                        SpeakingStage.PART_1_INTERVIEW ->
                            if (speech.isListening || liveText.isNotEmpty()) {
                                current.copy(speechState = speech, part1Transcript = liveText)
                            } else {
                                current.copy(speechState = speech)
                            }
                        SpeakingStage.PART_2_PREP ->
                            current.copy(speechState = speech)
                        SpeakingStage.PART_2_TALK ->
                            if (speech.isListening || liveText.isNotEmpty()) {
                                current.copy(speechState = speech, part2Transcript = liveText)
                            } else {
                                current.copy(speechState = speech)
                            }
                        SpeakingStage.PART_3_DISCUSSION ->
                            if (speech.isListening || liveText.isNotEmpty()) {
                                current.copy(speechState = speech, part3Transcript = liveText)
                            } else {
                                current.copy(speechState = speech)
                            }
                    }
                }
            }
        }
    }

    fun onPermissionUpdated() {
        speechController.refreshCapabilities()
    }

    fun cycleNextPromptSet() {
        val current = _uiState.value
        if (current.sets.isEmpty() || current.hasAnyContent) return
        val nextIndex = (current.setIndex + 1) % current.sets.size
        speechController.stopListening()
        speechController.clearTranscript()
        stopStageTimer()
        _uiState.update {
            it.copy(
                setIndex = nextIndex,
                currentSet = current.sets[nextIndex],
                stage = SpeakingStage.PART_1_INTERVIEW,
                part1QuestionIndex = 0,
                part3QuestionIndex = 0,
                stageTimerSeconds = 0,
                isStageTimerRunning = false
            )
        }
    }

    fun toggleMicrophone() {
        val current = _uiState.value
        if (current.stage == SpeakingStage.PART_2_PREP) return
        if (current.speechState.isListening) {
            speechController.stopListening()
        } else {
            speechController.setTranscriptText(current.activeTranscript)
            speechController.startListening()
        }
    }

    fun dismissSpeechStatus() {
        speechController.dismissStatusMessage()
    }

    fun onActiveTranscriptEdited(text: String) {
        val state = _uiState.value
        if (state.speechState.isListening) {
            speechController.stopListening()
        }
        speechController.setTranscriptText(text)
        _uiState.update { current ->
            when (current.stage) {
                SpeakingStage.PART_1_INTERVIEW -> current.copy(
                    part1Transcript = text,
                    errorMessage = null,
                    isValidationError = false,
                    canRecoverWithServerRetry = false
                )
                SpeakingStage.PART_2_PREP, SpeakingStage.PART_2_TALK -> current.copy(
                    part2Transcript = text,
                    errorMessage = null,
                    isValidationError = false,
                    canRecoverWithServerRetry = false
                )
                SpeakingStage.PART_3_DISCUSSION -> current.copy(
                    part3Transcript = text,
                    errorMessage = null,
                    isValidationError = false,
                    canRecoverWithServerRetry = false
                )
            }
        }
    }

    fun selectPart1Question(index: Int) {
        _uiState.update { it.copy(part1QuestionIndex = index) }
    }

    fun selectPart3Question(index: Int) {
        _uiState.update { it.copy(part3QuestionIndex = index) }
    }

    fun advanceToPart2Prep() {
        commitCurrentSpeechBuffer()
        speechController.setTranscriptText("")
        _uiState.update {
            it.copy(
                stage = SpeakingStage.PART_2_PREP,
                stageTimerSeconds = 60,
                isStageTimerRunning = true,
                errorMessage = null
            )
        }
        startStageTimer(onFinished = { startPart2Talk() })
    }

    fun startPart2Talk() {
        stopStageTimer()
        speechController.setTranscriptText(_uiState.value.part2Transcript)
        _uiState.update {
            it.copy(
                stage = SpeakingStage.PART_2_TALK,
                stageTimerSeconds = 120,
                isStageTimerRunning = true,
                errorMessage = null
            )
        }
        if (_uiState.value.speechState.isServiceAvailable && _uiState.value.speechState.hasMicPermission) {
            speechController.startListening()
        }
        startStageTimer(onFinished = {
            speechController.stopListening()
        })
    }

    fun advanceToPart3() {
        commitCurrentSpeechBuffer()
        speechController.setTranscriptText(_uiState.value.part3Transcript)
        stopStageTimer()
        _uiState.update {
            it.copy(
                stage = SpeakingStage.PART_3_DISCUSSION,
                stageTimerSeconds = 0,
                isStageTimerRunning = false,
                errorMessage = null
            )
        }
    }

    fun requestExit() {
        val state = _uiState.value
        if (!state.hasAnyContent && state.stage == SpeakingStage.PART_1_INTERVIEW) {
            viewModelScope.launch { _events.emit(SpeakingEvent.ExitToHome) }
            return
        }
        pausedStageDuringExit = if (state.isStageTimerRunning && state.stageTimerSeconds > 0) {
            state.stage
        } else {
            null
        }
        speechController.stopListening()
        stopStageTimer()
        _uiState.update { it.copy(showExitDialog = true, isStageTimerRunning = false) }
    }

    fun dismissExitDialog() {
        val resumeStage = pausedStageDuringExit
        pausedStageDuringExit = null
        val current = _uiState.value
        if (resumeStage == current.stage && current.stageTimerSeconds > 0) {
            _uiState.update { it.copy(showExitDialog = false, isStageTimerRunning = true) }
            when (resumeStage) {
                SpeakingStage.PART_2_PREP -> startStageTimer(onFinished = { startPart2Talk() })
                SpeakingStage.PART_2_TALK -> {
                    if (current.speechState.isServiceAvailable && current.speechState.hasMicPermission) {
                        speechController.startListening()
                    }
                    startStageTimer(onFinished = { speechController.stopListening() })
                }
                else -> Unit
            }
        } else {
            _uiState.update { it.copy(showExitDialog = false) }
        }
    }

    fun confirmExitToHome() {
        pausedStageDuringExit = null
        speechController.stopListening()
        stopStageTimer()
        _uiState.update { it.copy(showExitDialog = false, isStageTimerRunning = false) }
        viewModelScope.launch { _events.emit(SpeakingEvent.ExitToHome) }
    }

    fun dismissGradingError() {
        _uiState.update {
            it.copy(
                errorMessage = null,
                isValidationError = false,
                canRecoverWithServerRetry = false
            )
        }
    }

    fun submitForGrading() {
        val state = _uiState.value
        val promptSet = state.currentSet ?: return
        if (state.isSubmitting) return

        commitCurrentSpeechBuffer()
        stopStageTimer()

        val updatedState = _uiState.value
        val combined = updatedState.combinedTranscript
        if (combined.length < 15) {
            val remainingChars = (15 - combined.length).coerceAtLeast(1)
            _uiState.update {
                it.copy(
                    errorMessage = "Record or type a bit more spoken response before grading ($remainingChars more chars needed).",
                    isValidationError = true,
                    canRecoverWithServerRetry = false
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                isSubmitting = true,
                isStageTimerRunning = false,
                errorMessage = null,
                isValidationError = false,
                canRecoverWithServerRetry = false
            )
        }

        viewModelScope.launch {
            val entitlementBefore = preferencesRepository.entitlementState.first()
            val durationSec = ((System.currentTimeMillis() - sessionStartedAtMs) / 1_000L)
                .toInt()
                .coerceAtLeast(1)

            try {
                val attempt = sessionCoordinator.gradeAndSyncSession(
                    module = ExamModule.SPEAKING,
                    promptId = promptSet.id,
                    responseText = combined,
                    durationSeconds = durationSec
                )

                val usedFreeMockNow = entitlementBefore.shouldShowPostSpeakingPaywall()
                if (!entitlementBefore.hasExamPass) {
                    preferencesRepository.markFreeSpeakingUsed()
                }

                _uiState.update { it.copy(isSubmitting = false) }
                _events.emit(
                    SpeakingEvent.NavigateToReport(
                        attemptId = attempt.id,
                        showPostFreeMockPaywall = usedFreeMockNow
                    )
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (ex: BffApiException) {
                val fallbackHint = when (ex) {
                    is BffApiException.RateLimited ->
                        "${ex.message ?: "Grading server is busy right now."} Your spoken transcript is safe—retry shortly."
                    is BffApiException.Unauthenticated, is BffApiException.MfaRequired ->
                        ex.message ?: "Verify your account before submitting to the BandPilot server."
                    else ->
                        ex.message ?: "Unable to reach the BandPilot server. Your transcript is preserved—retry when connected."
                }
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = fallbackHint,
                        isValidationError = false,
                        canRecoverWithServerRetry = true
                    )
                }
            } catch (ex: Throwable) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = ex.message ?: "Unexpected error while submitting speaking mock. Your transcript is safe—retry.",
                        isValidationError = false,
                        canRecoverWithServerRetry = true
                    )
                }
            }
        }
    }

    private fun commitCurrentSpeechBuffer() {
        if (_uiState.value.speechState.isListening) {
            speechController.stopListening()
        }
    }

    private fun startStageTimer(onFinished: () -> Unit) {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1_000L)
                val current = _uiState.value
                if (!current.isStageTimerRunning) break
                if (current.stageTimerSeconds <= 1) {
                    _uiState.update { it.copy(stageTimerSeconds = 0, isStageTimerRunning = false) }
                    onFinished()
                    break
                } else {
                    _uiState.update { it.copy(stageTimerSeconds = it.stageTimerSeconds - 1) }
                }
            }
        }
    }

    private fun stopStageTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    override fun onCleared() {
        timerJob?.cancel()
        speechController.release()
        super.onCleared()
    }

    class Factory(
        private val initialPromptId: String?,
        private val promptRepository: PromptRepository,
        private val sessionCoordinator: BffSessionCoordinator,
        private val preferencesRepository: UserPreferencesRepository,
        private val speechController: SpeechCaptureController
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SpeakingViewModel(
                initialPromptId = initialPromptId,
                promptRepository = promptRepository,
                sessionCoordinator = sessionCoordinator,
                preferencesRepository = preferencesRepository,
                speechController = speechController
            ) as T
        }
    }
}
