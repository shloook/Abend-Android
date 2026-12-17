package com.bandpilot.app.ui.writing

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bandpilot.app.audio.LocalSoundFeedback
import com.bandpilot.app.data.prompts.ChartSummary
import com.bandpilot.app.data.prompts.WritingPrompt
import com.bandpilot.app.data.prompts.WritingTaskType
import com.bandpilot.app.data.remote.BandScoreMath
import com.bandpilot.app.di.AppContainer
import com.bandpilot.app.ui.components.BandPilotButton
import com.bandpilot.app.ui.components.BandPilotIconButton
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
fun WritingRoute(
    promptId: String?,
    appContainer: AppContainer,
    onBackToHome: () -> Unit,
    onNavigateToReport: (attemptId: Long, showPostFreeMockPaywall: Boolean) -> Unit
) {
    val viewModel: WritingViewModel = viewModel(
        factory = WritingViewModel.Factory(
            initialPromptId = promptId,
            promptRepository = appContainer.promptRepository,
            sessionCoordinator = appContainer.sessionCoordinator,
            preferencesRepository = appContainer.userPreferencesRepository
        )
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is WritingEvent.NavigateToReport ->
                    onNavigateToReport(event.attemptId, event.showPostFreeMockPaywall)
                WritingEvent.ExitToHome -> onBackToHome()
            }
        }
    }

    BackHandler(enabled = !state.isSubmitting) {
        viewModel.requestPauseOrExit()
    }

    WritingScreen(
        state = state,
        onBackClick = viewModel::requestPauseOrExit,
        onRetryLoadPrompts = viewModel::retryLoadPrompts,
        onSelectTaskType = viewModel::selectTaskType,
        onCyclePrompt = viewModel::cycleNextPrompt,
        onStartOrPauseTimer = {
            if (state.isTimerRunning) viewModel.requestPauseOrExit() else viewModel.startOrResumeTimer()
        },
        onTogglePromptCollapsed = viewModel::togglePromptCollapsed,
        onResponseChange = viewModel::onResponseChanged,
        onDismissPauseResume = viewModel::dismissPauseDialogAndResume,
        onConfirmExit = viewModel::confirmExitToHome,
        onSubmit = viewModel::submitForGrading,
        onDismissGradingError = viewModel::dismissErrorAndResume
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WritingScreen(
    state: WritingUiState,
    onBackClick: () -> Unit,
    onRetryLoadPrompts: () -> Unit = {},
    onSelectTaskType: (WritingTaskType) -> Unit,
    onCyclePrompt: () -> Unit,
    onStartOrPauseTimer: () -> Unit,
    onTogglePromptCollapsed: () -> Unit,
    onResponseChange: (String) -> Unit,
    onDismissPauseResume: () -> Unit,
    onConfirmExit: () -> Unit,
    onSubmit: () -> Unit,
    onDismissGradingError: () -> Unit = {}
) {
    val prompt = state.currentPrompt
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
                    Text(
                        text = if (state.selectedTaskType == WritingTaskType.TASK_1) "Task 1" else "Task 2",
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                actions = {
                    CountdownPill(
                        remainingSeconds = state.remainingSeconds,
                        isRunning = state.isTimerRunning,
                        modifier = Modifier.testTag("writing_countdown_pill")
                    )
                    BandPilotIconButton(
                        onClick = onStartOrPauseTimer,
                        enabled = !state.isTimeExpired && !state.isSubmitting && state.currentPrompt != null
                    ) {
                        Icon(
                            imageVector = if (state.isTimerRunning) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = if (state.isTimerRunning) "Pause timer" else "Start timer",
                            tint = if (state.isTimerRunning) ieltsColors.bandMid else MaterialTheme.colorScheme.primary
                        )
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
            if (!state.isLoadingPrompts && state.promptLoadError != null && prompt == null) {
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
                                text = "Could not load Writing prompt",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = state.promptLoadError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            BandPilotButton(
                                onClick = onRetryLoadPrompts,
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
                        AnimatedVisibility(visible = !state.hasStarted && state.responseText.isBlank()) {
                            WritingTaskSelectorRow(
                                state = state,
                                onSelectTaskType = onSelectTaskType,
                                onCyclePrompt = {
                                    sound.playTabChange()
                                    onCyclePrompt()
                                }
                            )
                        }

                        if (prompt != null) {
                            WritingPromptCard(
                                prompt = prompt,
                                isCollapsed = false,
                                onToggleCollapsed = {
                                    sound.playTabChange()
                                    onTogglePromptCollapsed()
                                }
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1.08f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = state.responseText,
                            onValueChange = onResponseChange,
                            enabled = !state.isSubmitting,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .heightIn(min = 210.dp)
                                .testTag("writing_editor_input"),
                            placeholder = {
                                Text(
                                    text = "Start writing here — timer begins on your first keystroke.",
                                    color = ieltsColors.textMuted
                                )
                            },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                lineHeight = 26.sp
                            ),
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                cursorColor = MaterialTheme.colorScheme.primary
                            )
                        )

                        WritingStatusBanners(
                            state = state,
                            onRetryServer = onSubmit,
                            onDismissError = onDismissGradingError
                        )

                        WordProgressBar(
                            wordCount = state.wordCount,
                            minWords = state.minWords,
                            isMet = state.isWordMinimumMet,
                            showStartAction = !state.hasStarted,
                            onStartTimer = onStartOrPauseTimer
                        )

                        WritingSubmitButton(
                            state = state,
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
                    AnimatedVisibility(visible = !state.hasStarted && state.responseText.isBlank()) {
                        WritingTaskSelectorRow(
                            state = state,
                            onSelectTaskType = onSelectTaskType,
                            onCyclePrompt = {
                                sound.playTabChange()
                                onCyclePrompt()
                            }
                        )
                    }

                    if (prompt != null) {
                        WritingPromptCard(
                            prompt = prompt,
                            isCollapsed = state.isPromptCollapsed,
                            onToggleCollapsed = {
                                sound.playTabChange()
                                onTogglePromptCollapsed()
                            }
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = state.responseText,
                            onValueChange = onResponseChange,
                            enabled = !state.isSubmitting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 210.dp)
                                .testTag("writing_editor_input"),
                            placeholder = {
                                Text(
                                    text = "Start writing here — timer begins on your first keystroke.",
                                    color = ieltsColors.textMuted
                                )
                            },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                lineHeight = 26.sp
                            ),
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                cursorColor = MaterialTheme.colorScheme.primary
                            )
                        )

                        WritingStatusBanners(
                            state = state,
                            onRetryServer = onSubmit,
                            onDismissError = onDismissGradingError
                        )
                    }

                    WordProgressBar(
                        wordCount = state.wordCount,
                        minWords = state.minWords,
                        isMet = state.isWordMinimumMet,
                        showStartAction = !state.hasStarted,
                        onStartTimer = onStartOrPauseTimer
                    )

                    WritingSubmitButton(
                        state = state,
                        onSubmit = onSubmit
                    )
                }
            }
        }
    }

    if (state.showPauseExitDialog) {
        LaunchedEffect(Unit) {
            sound.playPopupOpen()
        }
        AlertDialog(
            onDismissRequest = {
                sound.playPopupDismiss()
                onDismissPauseResume()
            },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text("Pause Writing Mock?") },
            text = {
                Text(
                    "Timer paused at ${BandScoreMath.formatTimerSeconds(state.remainingSeconds)}. Exiting discards this draft."
                )
            },
            confirmButton = {
                BandPilotButton(
                    onClick = {
                        sound.playPopupDismiss()
                        onDismissPauseResume()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("Resume Exam")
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
private fun WritingPromptCard(
    prompt: WritingPrompt,
    isCollapsed: Boolean,
    onToggleCollapsed: () -> Unit
) {
    val ieltsColors = MaterialTheme.ieltsColors
    val headerInteractionSource = remember { MutableInteractionSource() }
    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pressableScale(headerInteractionSource, pressedScale = 0.985f)
                    .clickable(
                        interactionSource = headerInteractionSource,
                        indication = null,
                        onClick = onToggleCollapsed
                    ),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = prompt.category.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = prompt.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Icon(
                    imageVector = if (isCollapsed) Icons.Outlined.ExpandMore else Icons.Outlined.ExpandLess,
                    contentDescription = if (isCollapsed) "Expand prompt" else "Collapse prompt",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(MaterialTheme.windowSpec.chevronIconSize)
                )
            }

            if (!isCollapsed) {
                Text(
                    text = prompt.promptText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                prompt.chartSummary?.let { chart ->
                    ChartSummaryTable(chart = chart)
                }
                Text(
                    text = prompt.instruction,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ChartSummaryTable(chart: ChartSummary) {
    val ieltsColors = MaterialTheme.ieltsColors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = chart.unitNote,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            chart.headers.forEachIndexed { idx, header ->
                Text(
                    text = header,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(if (idx == 0) 1.6f else 1f)
                )
            }
        }
        HorizontalDivider(color = ieltsColors.borderSubtle, thickness = 1.dp)
        chart.rows.forEach { row ->
            Row(modifier = Modifier.fillMaxWidth()) {
                row.forEachIndexed { idx, cell ->
                    Text(
                        text = cell,
                        style = MaterialTheme.typography.bodyMedium.withTabularNums(),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(if (idx == 0) 1.6f else 1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun WordProgressBar(
    wordCount: Int,
    minWords: Int,
    isMet: Boolean,
    showStartAction: Boolean,
    onStartTimer: () -> Unit
) {
    val ieltsColors = MaterialTheme.ieltsColors
    val progress = (wordCount.toFloat() / minWords.coerceAtLeast(1)).coerceIn(0f, 1f)
    val accent by animateColorAsState(
        targetValue = if (isMet) ieltsColors.bandHigh else MaterialTheme.colorScheme.primary,
        animationSpec = tween(250),
        label = "word_accent"
    )
    val percent = (progress * 100).toInt().coerceIn(0, 100)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        MiniProgressRing(
            progress = progress,
            color = accent,
            centerText = "$percent%",
            size = 42.dp,
            strokeWidth = 4.5.dp
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "$wordCount / $minWords words",
                style = MaterialTheme.typography.labelLarge.withTabularNums(),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("writing_word_count_badge")
            )
            Text(
                text = if (isMet) "Goal reached" else "${minWords - wordCount} words to goal",
                style = MaterialTheme.typography.labelMedium.withTabularNums(),
                color = if (isMet) ieltsColors.bandHigh else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (showStartAction) {
            BandPilotTextButton(onClick = onStartTimer) {
                Text("Start Timer", color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
    }
}

@Composable
private fun WritingTaskSelectorRow(
    state: WritingUiState,
    onSelectTaskType: (WritingTaskType) -> Unit,
    onCyclePrompt: () -> Unit
) {
    val cycleInteractionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BandPilotSegmentedTabs(
            labels = listOf("Task 1 · 20m", "Task 2 · 40m"),
            selectedIndex = if (state.selectedTaskType == WritingTaskType.TASK_1) 0 else 1,
            onSelect = { index ->
                onSelectTaskType(
                    if (index == 0) WritingTaskType.TASK_1 else WritingTaskType.TASK_2
                )
            },
            modifier = Modifier.weight(1f)
        )
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .height(48.dp)
                .pressableScale(cycleInteractionSource, pressedScale = 0.945f)
                .clip(RoundedCornerShape(14.dp))
                .clickable(
                    interactionSource = cycleInteractionSource,
                    indication = null,
                    onClick = onCyclePrompt
                )
                .testTag("cycle_writing_prompt_btn")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Shuffle,
                    contentDescription = "Next prompt",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "${state.promptIndex + 1}/${state.filteredPrompts.size.coerceAtLeast(1)}",
                    style = MaterialTheme.typography.labelLarge.withTabularNums(),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun WritingStatusBanners(
    state: WritingUiState,
    onRetryServer: () -> Unit,
    onDismissError: () -> Unit
) {
    val ieltsColors = MaterialTheme.ieltsColors
    if (state.isTimeExpired) {
        Surface(
            color = ieltsColors.highlightCohesionBg,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, ieltsColors.bandMid.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Time completed — your full response is locked safely below. Submit whenever ready for your Band report.",
                style = MaterialTheme.typography.bodyMedium,
                color = ieltsColors.bandMid,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
    val errorMsg = state.errorMessage
    if (errorMsg != null) {
        if (state.canRecoverWithServerRetry) {
            TimedTestRecoveryCard(
                message = errorMsg,
                canResumeTimer = state.canResumeTimerAfterError,
                onRetryServer = onRetryServer,
                onDismiss = onDismissError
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
private fun WritingSubmitButton(
    state: WritingUiState,
    onSubmit: () -> Unit
) {
    val windowSpec = MaterialTheme.windowSpec
    BandPilotButton(
        onClick = onSubmit,
        enabled = !state.isSubmitting && state.currentPrompt != null,
        modifier = Modifier
            .fillMaxWidth()
            .height(if (windowSpec.isCompact) 50.dp else windowSpec.actionButtonHeight + 4.dp)
            .testTag("submit_writing_btn"),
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
            Text("Grading Essay…", style = MaterialTheme.typography.labelLarge)
        } else {
            Text(
                text = if (state.canRecoverWithServerRetry) "Retry Grading" else "Submit for Band Report",
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}
