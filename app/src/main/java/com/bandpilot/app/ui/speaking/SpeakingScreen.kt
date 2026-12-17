package com.bandpilot.app.ui.speaking

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bandpilot.app.audio.LocalSoundFeedback
import com.bandpilot.app.data.prompts.SpeakingPromptSet
import com.bandpilot.app.di.AppContainer
import com.bandpilot.app.ui.components.AudioPulseVisualizer
import com.bandpilot.app.ui.components.BandPilotButton
import com.bandpilot.app.ui.components.BandPilotSegmentedTabs
import com.bandpilot.app.ui.components.BandPilotTextButton
import com.bandpilot.app.ui.components.CountdownPill
import com.bandpilot.app.ui.components.FitnessBackButton
import com.bandpilot.app.ui.components.LiquidGlassCard
import com.bandpilot.app.ui.components.MiniProgressRing
import com.bandpilot.app.ui.components.TimedTestRecoveryCard
import com.bandpilot.app.ui.components.pressableScale
import com.bandpilot.app.ui.theme.adaptiveWidth
import com.bandpilot.app.ui.theme.ieltsColors
import com.bandpilot.app.ui.theme.windowSpec
import com.bandpilot.app.ui.theme.withTabularNums

@Composable
fun SpeakingRoute(
    promptId: String?,
    appContainer: AppContainer,
    onBackToHome: () -> Unit,
    onNavigateToReport: (attemptId: Long, showPostFreeMockPaywall: Boolean) -> Unit
) {
    val viewModel: SpeakingViewModel = viewModel(
        factory = SpeakingViewModel.Factory(
            initialPromptId = promptId,
            promptRepository = appContainer.promptRepository,
            sessionCoordinator = appContainer.sessionCoordinator,
            preferencesRepository = appContainer.userPreferencesRepository,
            speechController = appContainer.createSpeechCaptureController()
        )
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onPermissionUpdated()
        if (granted && state.stage != SpeakingStage.PART_2_PREP) {
            viewModel.toggleMicrophone()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is SpeakingEvent.NavigateToReport ->
                    onNavigateToReport(event.attemptId, event.showPostFreeMockPaywall)
                SpeakingEvent.ExitToHome -> onBackToHome()
            }
        }
    }

    BackHandler(enabled = !state.isSubmitting) {
        viewModel.requestExit()
    }

    SpeakingScreen(
        state = state,
        onBackClick = viewModel::requestExit,
        onRetryLoadSets = viewModel::retryLoadPromptSets,
        onCycleSet = viewModel::cycleNextPromptSet,
        onSelectPart1Question = viewModel::selectPart1Question,
        onSelectPart3Question = viewModel::selectPart3Question,
        onMicClick = {
            if (!state.speechState.hasMicPermission) {
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            } else {
                viewModel.toggleMicrophone()
            }
        },
        onDismissSpeechStatus = viewModel::dismissSpeechStatus,
        onTranscriptEdited = viewModel::onActiveTranscriptEdited,
        onAdvanceToPart2Prep = viewModel::advanceToPart2Prep,
        onStartPart2Talk = viewModel::startPart2Talk,
        onAdvanceToPart3 = viewModel::advanceToPart3,
        onSubmit = viewModel::submitForGrading,
        onDismissGradingError = viewModel::dismissGradingError,
        onDismissExit = viewModel::dismissExitDialog,
        onConfirmExit = viewModel::confirmExitToHome
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeakingScreen(
    state: SpeakingUiState,
    onBackClick: () -> Unit,
    onRetryLoadSets: () -> Unit = {},
    onCycleSet: () -> Unit,
    onSelectPart1Question: (Int) -> Unit,
    onSelectPart3Question: (Int) -> Unit,
    onMicClick: () -> Unit,
    onDismissSpeechStatus: () -> Unit = {},
    onTranscriptEdited: (String) -> Unit,
    onAdvanceToPart2Prep: () -> Unit,
    onStartPart2Talk: () -> Unit,
    onAdvanceToPart3: () -> Unit,
    onSubmit: () -> Unit,
    onDismissGradingError: () -> Unit = {},
    onDismissExit: () -> Unit,
    onConfirmExit: () -> Unit
) {
    val promptSet = state.currentSet
    val sound = LocalSoundFeedback.current
    val ieltsColors = MaterialTheme.ieltsColors
    val windowSpec = MaterialTheme.windowSpec

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                ),
                navigationIcon = {
                    FitnessBackButton(
                        onClick = onBackClick,
                        enabled = !state.isSubmitting,
                        contentDescription = "Back",
                        modifier = Modifier.padding(start = 10.dp)
                    )
                },
                title = {
                    Column {
                        Text(state.stage.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = promptSet?.topicTag ?: "IELTS Speaking",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    if (state.stage == SpeakingStage.PART_2_PREP || state.stage == SpeakingStage.PART_2_TALK) {
                        CountdownPill(
                            remainingSeconds = state.stageTimerSeconds,
                            isRunning = state.isStageTimerRunning,
                            prefix = if (state.stage == SpeakingStage.PART_2_PREP) "Prep" else "Talk",
                            modifier = Modifier.testTag("speaking_stage_timer")
                        )
                    } else if (!state.hasAnyContent && state.currentSet != null) {
                        val cycleInteraction = remember { MutableInteractionSource() }
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .pressableScale(cycleInteraction, pressedScale = 0.945f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(
                                    interactionSource = cycleInteraction,
                                    indication = null,
                                    onClick = {
                                        sound.playTabChange()
                                        onCycleSet()
                                    }
                                )
                                .testTag("cycle_speaking_set_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Shuffle,
                                    contentDescription = "Next prompt set",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "${state.setIndex + 1}/${state.sets.size.coerceAtLeast(1)}",
                                    style = MaterialTheme.typography.labelLarge.withTabularNums(),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            if (!state.isLoading && state.promptLoadError != null && promptSet == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = windowSpec.horizontalPadding),
                    contentAlignment = Alignment.Center
                ) {
                    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Could not load Speaking prompts",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = state.promptLoadError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            BandPilotButton(
                                onClick = onRetryLoadSets,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                            ) {
                                Text("Retry Loading Prompts", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            } else if (windowSpec.useTwoPaneWorkspace) {
                Row(
                    modifier = Modifier
                        .fillMaxHeight()
                        .adaptiveWidth(windowSpec.maxContentWidth)
                        .padding(horizontal = windowSpec.horizontalPadding)
                        .padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(windowSpec.gridGap)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.92f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SpeakingStageProgressBar(currentStage = state.stage)
                        if (promptSet != null) {
                            AnimatedContent(
                                targetState = state.stage,
                                transitionSpec = {
                                    (slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { it / 2 } +
                                        fadeIn(tween(240))) togetherWith
                                        (slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { -it / 2 } +
                                            fadeOut(tween(180)))
                                },
                                label = "speaking_stage_card_wide"
                            ) { stage ->
                                SpeakingFocusedPromptCard(
                                    stage = stage,
                                    promptSet = promptSet,
                                    part1QuestionIndex = state.part1QuestionIndex,
                                    part3QuestionIndex = state.part3QuestionIndex,
                                    onSelectPart1Question = onSelectPart1Question,
                                    onSelectPart3Question = onSelectPart3Question
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1.08f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SpeakingResponsePane(
                            state = state,
                            onMicClick = onMicClick,
                            onDismissSpeechStatus = onDismissSpeechStatus,
                            onTranscriptEdited = onTranscriptEdited,
                            onRetryServer = onSubmit,
                            onDismissGradingError = onDismissGradingError,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                        SpeakingStageActionButton(
                            state = state,
                            onAdvanceToPart2Prep = {
                                sound.playTabChange()
                                onAdvanceToPart2Prep()
                            },
                            onStartPart2Talk = {
                                sound.playTabChange()
                                onStartPart2Talk()
                            },
                            onAdvanceToPart3 = {
                                sound.playTabChange()
                                onAdvanceToPart3()
                            },
                            onSubmit = onSubmit
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .adaptiveWidth(windowSpec.maxReaderWidth)
                        .padding(horizontal = windowSpec.horizontalPadding)
                        .padding(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SpeakingStageProgressBar(currentStage = state.stage)

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (promptSet != null) {
                            AnimatedContent(
                                targetState = state.stage,
                                transitionSpec = {
                                    (slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { it / 2 } +
                                        fadeIn(tween(240))) togetherWith
                                        (slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { -it / 2 } +
                                            fadeOut(tween(180)))
                                },
                                label = "speaking_stage_card"
                            ) { stage ->
                                SpeakingFocusedPromptCard(
                                    stage = stage,
                                    promptSet = promptSet,
                                    part1QuestionIndex = state.part1QuestionIndex,
                                    part3QuestionIndex = state.part3QuestionIndex,
                                    onSelectPart1Question = onSelectPart1Question,
                                    onSelectPart3Question = onSelectPart3Question
                                )
                            }
                        }

                        SpeakingResponseControls(
                            state = state,
                            onMicClick = onMicClick,
                            onDismissSpeechStatus = onDismissSpeechStatus,
                            onTranscriptEdited = onTranscriptEdited,
                            onRetryServer = onSubmit,
                            onDismissGradingError = onDismissGradingError
                        )
                    }

                    SpeakingStageActionButton(
                        state = state,
                        onAdvanceToPart2Prep = {
                            sound.playTabChange()
                            onAdvanceToPart2Prep()
                        },
                        onStartPart2Talk = {
                            sound.playTabChange()
                            onStartPart2Talk()
                        },
                        onAdvanceToPart3 = {
                            sound.playTabChange()
                            onAdvanceToPart3()
                        },
                        onSubmit = onSubmit
                    )
                }
            }
        }
    }

    if (state.showExitDialog) {
        LaunchedEffect(Unit) {
            sound.playPopupOpen()
        }
        AlertDialog(
            onDismissRequest = {
                sound.playPopupDismiss()
                onDismissExit()
            },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text("Leave Speaking Mock?") },
            text = { Text("Your unsubmitted speaking transcript will be cleared if you exit.") },
            confirmButton = {
                BandPilotButton(
                    onClick = {
                        sound.playPopupDismiss()
                        onDismissExit()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("Stay in Mock")
                }
            },
            dismissButton = {
                BandPilotTextButton(
                    onClick = {
                        sound.playPopupDismiss()
                        onConfirmExit()
                    }
                ) {
                    Text("Exit to Hub", color = ieltsColors.bandLow)
                }
            }
        )
    }
}

@Composable
private fun SpeakingResponsePane(
    state: SpeakingUiState,
    onMicClick: () -> Unit,
    onDismissSpeechStatus: () -> Unit,
    onTranscriptEdited: (String) -> Unit,
    onRetryServer: () -> Unit,
    onDismissGradingError: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SpeakingResponseControls(
            state = state,
            onMicClick = onMicClick,
            onDismissSpeechStatus = onDismissSpeechStatus,
            onTranscriptEdited = onTranscriptEdited,
            onRetryServer = onRetryServer,
            onDismissGradingError = onDismissGradingError
        )
    }
}

@Composable
private fun SpeakingResponseControls(
    state: SpeakingUiState,
    onMicClick: () -> Unit,
    onDismissSpeechStatus: () -> Unit,
    onTranscriptEdited: (String) -> Unit,
    onRetryServer: () -> Unit,
    onDismissGradingError: () -> Unit
) {
    val ieltsColors = MaterialTheme.ieltsColors
    val windowSpec = MaterialTheme.windowSpec
    if (state.stage != SpeakingStage.PART_2_PREP) {
        val micButton: @Composable (Modifier, RoundedCornerShape) -> Unit = { btnModifier, btnShape ->
            BandPilotButton(
                onClick = onMicClick,
                enabled = !state.isSubmitting,
                modifier = btnModifier.testTag("speaking_mic_btn"),
                shape = btnShape,
                pressedScale = 0.95f,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (state.speechState.isListening) {
                        ieltsColors.highlightGrammarBg
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    contentColor = if (state.speechState.isListening) {
                        ieltsColors.bandLow
                    } else {
                        ieltsColors.aiGlow
                    }
                )
            ) {
                Icon(
                    imageVector = if (state.speechState.isListening) Icons.Outlined.Stop else Icons.Outlined.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(windowSpec.profileRowIconSize)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        state.speechState.isListening -> "Stop Listening"
                        !state.speechState.hasMicPermission -> "Enable Mic"
                        !state.speechState.isServiceAvailable -> if (windowSpec.isCompact) {
                            "Speech Offline · Type Below"
                        } else {
                            "Speech Offline"
                        }
                        else -> "Tap to Speak"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }

        if (windowSpec.isTabletOrDesktop) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AudioPulseVisualizer(
                    isListening = state.speechState.isListening,
                    rmsLevelProvider = { state.speechState.rmsNormalized },
                    modifier = Modifier.weight(1.1f)
                )
                micButton(
                    Modifier
                        .weight(0.9f)
                        .height(windowSpec.audioVisualizerHeight),
                    RoundedCornerShape(18.dp)
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AudioPulseVisualizer(
                    isListening = state.speechState.isListening,
                    rmsLevelProvider = { state.speechState.rmsNormalized }
                )
                micButton(
                    Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    RoundedCornerShape(14.dp)
                )
            }
        }

        val speechStatus = state.speechState.statusMessage
        if (speechStatus != null) {
            Surface(
                color = ieltsColors.highlightCohesionBg,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ieltsColors.bandMid.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = speechStatus,
                        style = MaterialTheme.typography.labelMedium,
                        color = ieltsColors.bandMid,
                        modifier = Modifier.weight(1f)
                    )
                    if (!state.speechState.hasMicPermission || state.speechState.isServiceAvailable) {
                        BandPilotTextButton(
                            onClick = onMicClick,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text(
                                text = if (!state.speechState.hasMicPermission) "Grant" else "Retry Mic",
                                style = MaterialTheme.typography.labelMedium,
                                color = ieltsColors.bandMid
                            )
                        }
                    }
                    BandPilotTextButton(
                        onClick = onDismissSpeechStatus,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                    ) {
                        Text(
                            text = "Hide",
                            style = MaterialTheme.typography.labelMedium,
                            color = ieltsColors.textMuted
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = state.activeTranscript,
            onValueChange = onTranscriptEdited,
            enabled = !state.isSubmitting,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 165.dp)
                .testTag("speaking_transcript_input"),
            label = { Text("Live Transcript (Editable)") },
            placeholder = {
                Text(
                    text = "Live transcript appears here as you speak, or type directly.",
                    color = ieltsColors.textMuted
                )
            },
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = MaterialTheme.colorScheme.onSurface,
                lineHeight = 26.sp
            ),
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
                cursorColor = MaterialTheme.colorScheme.primary
            )
        )
    } else {
        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                MiniProgressRing(
                    progress = (state.stageTimerSeconds / 60f).coerceIn(0f, 1f),
                    color = ieltsColors.aiGlow,
                    centerText = "${state.stageTimerSeconds}s",
                    size = 50.dp,
                    strokeWidth = 5.dp
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Calm Preparation",
                        style = MaterialTheme.typography.titleMedium,
                        color = ieltsColors.aiGlow
                    )
                    Text(
                        text = "Jot down 3 key ideas. Your 2-minute talk begins smoothly when the ring finishes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    val errorMsg = state.errorMessage
    if (errorMsg != null) {
        if (state.canRecoverWithServerRetry) {
            TimedTestRecoveryCard(
                message = errorMsg,
                canResumeTimer = false,
                onRetryServer = onRetryServer,
                onDismiss = onDismissGradingError
            )
        } else {
            Surface(
                color = ieltsColors.highlightCohesionBg,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = errorMsg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ieltsColors.bandMid,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@Composable
private fun SpeakingStageActionButton(
    state: SpeakingUiState,
    onAdvanceToPart2Prep: () -> Unit,
    onStartPart2Talk: () -> Unit,
    onAdvanceToPart3: () -> Unit,
    onSubmit: () -> Unit
) {
    when (state.stage) {
        SpeakingStage.PART_1_INTERVIEW -> {
            BandPilotButton(
                onClick = onAdvanceToPart2Prep,
                enabled = !state.isSubmitting && state.currentSet != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("speaking_next_part2_btn"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Continue to Part 2 Cue Card", style = MaterialTheme.typography.labelLarge)
            }
        }

        SpeakingStage.PART_2_PREP -> {
            BandPilotButton(
                onClick = onStartPart2Talk,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("speaking_start_talk_btn"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Start 2-Min Talk Now", style = MaterialTheme.typography.labelLarge)
            }
        }

        SpeakingStage.PART_2_TALK -> {
            BandPilotButton(
                onClick = onAdvanceToPart3,
                enabled = !state.isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("speaking_next_part3_btn"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Continue to Part 3 Follow-Ups", style = MaterialTheme.typography.labelLarge)
            }
        }

        SpeakingStage.PART_3_DISCUSSION -> {
            val windowSpec = MaterialTheme.windowSpec
            BandPilotButton(
                onClick = onSubmit,
                enabled = !state.isSubmitting && state.currentSet != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (windowSpec.isCompact) 50.dp else windowSpec.actionButtonHeight + 4.dp)
                    .testTag("submit_speaking_btn"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                if (state.isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Grading Speaking…", style = MaterialTheme.typography.labelLarge)
                } else {
                    Text(
                        text = if (state.canRecoverWithServerRetry) "Retry Grading" else "Submit for Band Report",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun SpeakingStageProgressBar(currentStage: SpeakingStage) {
    val activeStep = when (currentStage) {
        SpeakingStage.PART_1_INTERVIEW -> 0
        SpeakingStage.PART_2_PREP, SpeakingStage.PART_2_TALK -> 1
        SpeakingStage.PART_3_DISCUSSION -> 2
    }
    val subtitle = when (currentStage) {
        SpeakingStage.PART_1_INTERVIEW -> "Warm-up conversation"
        SpeakingStage.PART_2_PREP -> "1-minute calm outline"
        SpeakingStage.PART_2_TALK -> "2-minute steady flow"
        SpeakingStage.PART_3_DISCUSSION -> "Idea expansion"
    }
    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MiniProgressRing(
                progress = (activeStep + 1) / 3f,
                color = MaterialTheme.ieltsColors.aiGlow,
                centerText = "${activeStep + 1}/3",
                size = 40.dp,
                strokeWidth = 4.dp
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = currentStage.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SpeakingFocusedPromptCard(
    stage: SpeakingStage,
    promptSet: SpeakingPromptSet,
    part1QuestionIndex: Int,
    part3QuestionIndex: Int,
    onSelectPart1Question: (Int) -> Unit,
    onSelectPart3Question: (Int) -> Unit
) {
    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = promptSet.title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )

            when (stage) {
                SpeakingStage.PART_1_INTERVIEW -> {
                    val questions = promptSet.part1Questions
                    val safeIdx = part1QuestionIndex.coerceIn(0, (questions.size - 1).coerceAtLeast(0))
                    BandPilotSegmentedTabs(
                        labels = questions.indices.map { "Q${it + 1}" },
                        selectedIndex = safeIdx,
                        onSelect = onSelectPart1Question
                    )
                    AnimatedContent(
                        targetState = safeIdx,
                        transitionSpec = {
                            val forward = targetState >= initialState
                            (slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { width ->
                                if (forward) width / 2 else -width / 2
                            } + fadeIn(tween(200))) togetherWith
                                (slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { width ->
                                    if (forward) -width / 2 else width / 2
                                } + fadeOut(tween(150)))
                        },
                        label = "part1_q"
                    ) { qIndex ->
                        Text(
                            text = questions.getOrNull(qIndex).orEmpty(),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                SpeakingStage.PART_2_PREP, SpeakingStage.PART_2_TALK -> {
                    Text(
                        text = promptSet.part2CueCard.topic,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        promptSet.part2CueCard.bullets.forEach { bullet ->
                            Text(
                                text = "• $bullet",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                SpeakingStage.PART_3_DISCUSSION -> {
                    val questions = promptSet.part3Questions
                    val safeIdx = part3QuestionIndex.coerceIn(0, (questions.size - 1).coerceAtLeast(0))
                    BandPilotSegmentedTabs(
                        labels = questions.indices.map { "Q${it + 1}" },
                        selectedIndex = safeIdx,
                        onSelect = onSelectPart3Question
                    )
                    AnimatedContent(
                        targetState = safeIdx,
                        transitionSpec = {
                            val forward = targetState >= initialState
                            (slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { width ->
                                if (forward) width / 2 else -width / 2
                            } + fadeIn(tween(200))) togetherWith
                                (slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { width ->
                                    if (forward) -width / 2 else width / 2
                                } + fadeOut(tween(150)))
                        },
                        label = "part3_q"
                    ) { qIndex ->
                        Text(
                            text = questions.getOrNull(qIndex).orEmpty(),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
