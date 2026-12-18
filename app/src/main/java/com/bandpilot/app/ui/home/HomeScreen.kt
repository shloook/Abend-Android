package com.bandpilot.app.ui.home

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bandpilot.app.audio.LocalSoundFeedback
import com.bandpilot.app.data.local.GradedAttempt
import com.bandpilot.app.data.local.MistakeLogEntity
import com.bandpilot.app.data.local.UserEntitlementState
import com.bandpilot.app.data.remote.BandScoreMath
import com.bandpilot.app.di.AppContainer
import com.bandpilot.app.ui.components.ActivityBandRingCard
import com.bandpilot.app.ui.components.AwardsBentoCard
import com.bandpilot.app.ui.components.BandPilotButton
import com.bandpilot.app.ui.components.BandPilotIconButton
import com.bandpilot.app.ui.components.BandPilotSegmentedTabs
import com.bandpilot.app.ui.components.CriteriaRingsGrid
import com.bandpilot.app.ui.components.CriterionRingMetric
import com.bandpilot.app.ui.components.DigitalRewardSpotlightDialog
import com.bandpilot.app.ui.components.FreeMockStatusBadge
import com.bandpilot.app.ui.components.LiquidGlassCard
import com.bandpilot.app.ui.components.MiniBarSparkCard
import com.bandpilot.app.ui.components.MiniProgressRing
import com.bandpilot.app.ui.components.RecoveryHealthBannerCard
import com.bandpilot.app.ui.components.SessionsBentoCard
import com.bandpilot.app.ui.components.pressableScale
import com.bandpilot.app.ui.components.staggeredEntrance
import com.bandpilot.app.ui.theme.adaptiveWidth
import com.bandpilot.app.ui.theme.bandScoreColor
import com.bandpilot.app.ui.theme.ieltsColors
import com.bandpilot.app.ui.theme.windowSpec
import com.bandpilot.app.ui.theme.withTabularNums
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeRoute(
    appContainer: AppContainer,
    suppressAutoRewardDialog: Boolean = false,
    scrollToTopSignal: Int = 0,
    criteriaEntranceSignal: Int = 0,
    onNavigateToWriting: () -> Unit,
    onNavigateToSpeaking: () -> Unit,
    onNavigateToReport: (Long) -> Unit,
    onOpenRewards: () -> Unit,
    onOpenRecoverySheet: () -> Unit = {},
    onOpenPaywall: () -> Unit
) {
    val viewModel: HomeViewModel = viewModel(
        factory = HomeViewModel.Factory(
            attemptRepository = appContainer.attemptRepository,
            preferencesRepository = appContainer.userPreferencesRepository,
            billingGateway = appContainer.billingGateway,
            sessionCoordinator = appContainer.sessionCoordinator
        )
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                HomeEvent.NavigateToWriting -> onNavigateToWriting()
                HomeEvent.NavigateToSpeaking -> onNavigateToSpeaking()
                is HomeEvent.NavigateToReport -> onNavigateToReport(event.attemptId)
                is HomeEvent.OpenPaywall -> onOpenPaywall()
            }
        }
    }

    HomeScreen(
        state = state,
        suppressAutoRewardDialog = suppressAutoRewardDialog,
        scrollToTopSignal = scrollToTopSignal,
        criteriaEntranceSignal = criteriaEntranceSignal,
        onTimedWritingClick = viewModel::onTimedWritingClicked,
        onSpeakingClick = viewModel::onSpeakingClicked,
        onSelectTab = viewModel::selectTab,
        onAttemptClick = viewModel::onAttemptClicked,
        onDeleteMistake = viewModel::onDeleteMistake,
        onAcknowledgeReward = viewModel::onAcknowledgeReward,
        onDismissRecoveryBanner = viewModel::onDismissRecoveryBanner,
        onRetrySync = viewModel::refreshFromServer,
        onOpenRewards = onOpenRewards,
        onOpenRecoverySheet = onOpenRecoverySheet,
        onOpenPaywall = onOpenPaywall
    )
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    suppressAutoRewardDialog: Boolean = false,
    scrollToTopSignal: Int = 0,
    criteriaEntranceSignal: Int = 0,
    onTimedWritingClick: () -> Unit,
    onSpeakingClick: () -> Unit,
    onSelectTab: (HomeHistoryTab) -> Unit,
    onAttemptClick: (Long) -> Unit,
    onDeleteMistake: (Long) -> Unit,
    onAcknowledgeReward: (String) -> Unit = {},
    onDismissRecoveryBanner: () -> Unit = {},
    onRetrySync: () -> Unit = {},
    onOpenRewards: () -> Unit = {},
    onOpenRecoverySheet: () -> Unit = {},
    onOpenPaywall: () -> Unit
) {
    val sound = LocalSoundFeedback.current
    val ieltsColors = MaterialTheme.ieltsColors
    val windowSpec = MaterialTheme.windowSpec
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val showRecoveryBanner = state.entitlement.needsRecoveryEnrichment &&
        !state.entitlement.recoveryPromptDismissed

    LaunchedEffect(showRecoveryBanner) {
        if (showRecoveryBanner &&
            !listState.isScrollInProgress &&
            listState.firstVisibleItemIndex <= 1 &&
            listState.firstVisibleItemScrollOffset == 0
        ) {
            listState.scrollToItem(0)
        }
    }

    LaunchedEffect(scrollToTopSignal) {
        if (scrollToTopSignal > 0) {
            listState.animateScrollToItem(0)
        }
    }

    val writingStatus = when {
        state.entitlement.hasExamPass -> "Unlimited"
        !UserEntitlementState.MODULE_PAYWALL_ENABLED -> "Active"
        !state.entitlement.freeWritingUsed -> "1 Free"
        else -> "Unlock"
    }
    val speakingStatus = when {
        state.entitlement.hasExamPass -> "Unlimited"
        !UserEntitlementState.MODULE_PAYWALL_ENABLED -> "Active"
        !state.entitlement.freeSpeakingUsed -> "1 Free"
        else -> "Unlock"
    }
    val latestAttempt = state.recentAttempts.firstOrNull()
    val latestDateLabel = remember(latestAttempt?.id, latestAttempt?.createdAtEpochMs) {
        latestAttempt?.let {
            SimpleDateFormat("MM/dd/yy", Locale.getDefault()).format(Date(it.createdAtEpochMs))
        } ?: "Start 1st session"
    }
    val historyColumns = windowSpec.historyColumns
    val animatedCriteriaThisVisit = remember(criteriaEntranceSignal) { mutableSetOf<String>() }

    Scaffold(
        containerColor = Color.Transparent
    ) { innerPadding ->
        val headerItemOffset =
            (if (state.syncError != null) 1 else 0) +
                (if (showRecoveryBanner) 1 else 0)
        val compactHistoryScrollIndex = 4 + headerItemOffset
        val expandedHistoryScrollIndex = 2 + headerItemOffset
        Box(
            modifier = Modifier
                .fillMaxSize()
                .consumeWindowInsets(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .adaptiveWidth(windowSpec.maxContentWidth)
            ) {
                HomeHeaderRow(
                    targetBand = state.entitlement.targetBand,
                    hasExamPass = state.entitlement.hasExamPass,
                    remainingFreeMocks = state.entitlement.totalRemainingFreeMocks,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = windowSpec.horizontalPadding,
                            end = windowSpec.horizontalPadding,
                            top = innerPadding.calculateTopPadding() + 14.dp,
                            bottom = if (windowSpec.isCompact) 10.dp else windowSpec.sectionSpacing
                        )
                )

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clipToBounds(),
                    contentPadding = PaddingValues(
                        start = windowSpec.horizontalPadding,
                        end = windowSpec.horizontalPadding,
                        top = 4.dp,
                        bottom = innerPadding.calculateBottomPadding() + windowSpec.bottomDockClearance
                    ),
                    verticalArrangement = Arrangement.spacedBy(windowSpec.sectionSpacing)
                ) {
                    if (state.syncError != null) {
                        item(key = "sync_error", contentType = "sync_error") {
                            MinimalEmptyHint(
                                title = "Server sync unavailable",
                                subtitle = "${state.syncError}",
                                actionLabel = "Retry Server Sync",
                                onActionClick = onRetrySync
                            )
                        }
                    }

                    if (showRecoveryBanner) {
                        item(key = "recovery_banner", contentType = "recovery_banner") {
                            RecoveryHealthBannerCard(
                                entitlement = state.entitlement,
                                onOpenSheet = onOpenRecoverySheet,
                                onDismiss = onDismissRecoveryBanner,
                                modifier = Modifier.animateItem(
                                    fadeInSpec = tween(220),
                                    fadeOutSpec = tween(180),
                                    placementSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                )
                            )
                        }
                    }

                if (windowSpec.useTwoPaneWorkspace) {
                    item(key = "expanded_dashboard_hero", contentType = "expanded_hero") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(windowSpec.gridGap)
                        ) {
                            ActivityBandRingCard(
                                estimatedBand = state.estimatedBand,
                                streak = state.rewardsState.streak,
                                totalMocks = state.totalMocksCompleted,
                                targetBand = state.entitlement.targetBand,
                                ringSize = windowSpec.activityRingSize,
                                modifier = Modifier
                                    .weight(0.98f)
                                    .fillMaxHeight()
                                    .staggeredEntrance(1)
                            )

                            Column(
                                modifier = Modifier
                                    .weight(1.32f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(windowSpec.gridGap)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(windowSpec.gridGap)
                                ) {
                                    MiniBarSparkCard(
                                        title = "Writing",
                                        eyebrow = "Task 1 · 2",
                                        heroValue = state.latestWritingBand?.let { BandScoreMath.formatBand(it) } ?: "—",
                                        heroUnit = if (state.latestWritingBand != null) "BAND" else "READY",
                                        badgeLabel = writingStatus,
                                        badgeAvailable = state.entitlement.canStartWriting(),
                                        accentColor = MaterialTheme.colorScheme.primary,
                                        barHeights = state.writingTrendBars,
                                        onClick = onTimedWritingClick,
                                        testTag = "start_writing_card_cta",
                                        modifier = Modifier
                                            .weight(1f)
                                            .staggeredEntrance(2)
                                    )

                                    MiniBarSparkCard(
                                        title = "Speaking",
                                        eyebrow = "Part 1 · 2 · 3",
                                        heroValue = state.latestSpeakingBand?.let { BandScoreMath.formatBand(it) } ?: "—",
                                        heroUnit = if (state.latestSpeakingBand != null) "BAND" else "READY",
                                        badgeLabel = speakingStatus,
                                        badgeAvailable = state.entitlement.canStartSpeaking(),
                                        accentColor = ieltsColors.aiGlow,
                                        barHeights = state.speakingTrendBars,
                                        onClick = onSpeakingClick,
                                        testTag = "start_speaking_card_cta",
                                        modifier = Modifier
                                            .weight(1f)
                                            .staggeredEntrance(3)
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(windowSpec.gridGap)
                                ) {
                                    SessionsBentoCard(
                                        totalMocks = state.totalMocksCompleted,
                                        latestDurationSec = state.latestAttemptDurationSec,
                                        latestLabel = latestDateLabel,
                                        onClick = {
                                            onSelectTab(HomeHistoryTab.RECENT_MOCKS)
                                            coroutineScope.launch { listState.animateScrollToItem(expandedHistoryScrollIndex) }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )

                                    AwardsBentoCard(
                                        featuredReward = state.rewardsState.featuredReward,
                                        unlockedCount = state.rewardsState.unlockedCount,
                                        totalCount = state.rewardsState.rewards.size,
                                        medalSize = windowSpec.bentoMedalSize,
                                        onClick = {
                                            sound.playTabChange()
                                            onOpenRewards()
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    item(key = "activity_ring", contentType = "activity_ring") {
                        ActivityBandRingCard(
                            estimatedBand = state.estimatedBand,
                            streak = state.rewardsState.streak,
                            totalMocks = state.totalMocksCompleted,
                            targetBand = state.entitlement.targetBand,
                            ringSize = windowSpec.activityRingSize,
                            modifier = Modifier.staggeredEntrance(1)
                        )
                    }

                    item(key = "module_cards", contentType = "module_pair") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(windowSpec.gridGap)
                        ) {
                            MiniBarSparkCard(
                                title = "Writing",
                                eyebrow = "Task 1 · 2",
                                heroValue = state.latestWritingBand?.let { BandScoreMath.formatBand(it) } ?: "—",
                                heroUnit = if (state.latestWritingBand != null) "BAND" else "READY",
                                badgeLabel = writingStatus,
                                badgeAvailable = state.entitlement.canStartWriting(),
                                accentColor = MaterialTheme.colorScheme.primary,
                                barHeights = state.writingTrendBars,
                                onClick = onTimedWritingClick,
                                testTag = "start_writing_card_cta",
                                modifier = Modifier
                                    .weight(1f)
                                    .staggeredEntrance(2)
                            )

                            MiniBarSparkCard(
                                title = "Speaking",
                                eyebrow = "Part 1 · 2 · 3",
                                heroValue = state.latestSpeakingBand?.let { BandScoreMath.formatBand(it) } ?: "—",
                                heroUnit = if (state.latestSpeakingBand != null) "BAND" else "READY",
                                badgeLabel = speakingStatus,
                                badgeAvailable = state.entitlement.canStartSpeaking(),
                                accentColor = ieltsColors.aiGlow,
                                barHeights = state.speakingTrendBars,
                                onClick = onSpeakingClick,
                                testTag = "start_speaking_card_cta",
                                modifier = Modifier
                                    .weight(1f)
                                    .staggeredEntrance(3)
                            )
                        }
                    }

                    item(key = "sessions_awards", contentType = "sessions_awards") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(windowSpec.gridGap)
                        ) {
                            SessionsBentoCard(
                                totalMocks = state.totalMocksCompleted,
                                latestDurationSec = state.latestAttemptDurationSec,
                                latestLabel = latestDateLabel,
                                onClick = {
                                    onSelectTab(HomeHistoryTab.RECENT_MOCKS)
                                    coroutineScope.launch { listState.animateScrollToItem(compactHistoryScrollIndex) }
                                },
                                modifier = Modifier.weight(1f)
                            )

                            AwardsBentoCard(
                                featuredReward = state.rewardsState.featuredReward,
                                unlockedCount = state.rewardsState.unlockedCount,
                                totalCount = state.rewardsState.rewards.size,
                                onClick = {
                                    sound.playTabChange()
                                    onOpenRewards()
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                item(key = "criteria_rings", contentType = "criteria_rings") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Criteria Rings",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            val targetBandLabel = BandScoreMath.formatBand(state.entitlement.targetBand)
                            Text(
                                text = if (!state.criteriaSummary.hasEvaluatedData) {
                                    "No Sessions Yet · Goal $targetBandLabel"
                                } else {
                                    "Avg across ${state.totalMocksCompleted}"
                                },
                                style = MaterialTheme.typography.labelMedium.withTabularNums(),
                                color = ieltsColors.textMuted
                            )
                        }

                        val ringCaption = if (!state.criteriaSummary.hasEvaluatedData) {
                            "Awaiting session"
                        } else {
                            "Goal ${BandScoreMath.formatBand(state.entitlement.targetBand)}"
                        }
                        CriteriaRingsGrid(
                            columns = windowSpec.criteriaColumns,
                            ringSize = windowSpec.criterionRingSize,
                            gap = windowSpec.gridGap,
                            entranceKey = criteriaEntranceSignal,
                            shouldAnimateMetric = { key -> key !in animatedCriteriaThisVisit },
                            onMetricAnimated = { key -> animatedCriteriaThisVisit.add(key) },
                            metrics = listOf(
                                CriterionRingMetric(
                                    key = "task",
                                    title = "Task Response",
                                    score = state.criteriaSummary.taskResponse,
                                    ringColor = ieltsColors.activityPink,
                                    caption = ringCaption
                                ),
                                CriterionRingMetric(
                                    key = "cohesion",
                                    title = "Cohesion",
                                    score = state.criteriaSummary.cohesion,
                                    ringColor = ieltsColors.aiGlow,
                                    caption = ringCaption
                                ),
                                CriterionRingMetric(
                                    key = "lexical",
                                    title = "Lexical Resource",
                                    score = state.criteriaSummary.lexical,
                                    ringColor = ieltsColors.bandHigh,
                                    caption = ringCaption
                                ),
                                CriterionRingMetric(
                                    key = "grammar",
                                    title = "Grammar",
                                    score = state.criteriaSummary.grammar,
                                    ringColor = ieltsColors.bandMid,
                                    caption = ringCaption
                                )
                            )
                        )
                    }
                }

                item(key = "history_tabs", contentType = "segmented_tabs") {
                    Spacer(modifier = Modifier.height(2.dp))
                    BandPilotSegmentedTabs(
                        labels = listOf(
                            "Recent (${state.recentAttempts.size})",
                            "Mistakes (${state.mistakeLog.size})"
                        ),
                        selectedIndex = if (state.selectedTab == HomeHistoryTab.RECENT_MOCKS) 0 else 1,
                        onSelect = { index ->
                            onSelectTab(
                                if (index == 0) HomeHistoryTab.RECENT_MOCKS else HomeHistoryTab.MISTAKE_LOG
                            )
                        }
                    )
                }

                when (state.selectedTab) {
                    HomeHistoryTab.RECENT_MOCKS -> {
                        if (state.recentAttempts.isEmpty()) {
                            item(key = "empty_recent", contentType = "empty_hint") {
                                MinimalEmptyHint(
                                    title = "Ready for your first session",
                                    subtitle = "Choose Writing or Speaking above to start calibrating your rings and earning digital awards.",
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = tween(220),
                                        fadeOutSpec = tween(160),
                                        placementSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                    )
                                )
                            }
                        } else if (historyColumns <= 1) {
                            items(
                                items = state.recentAttempts,
                                key = { "attempt_${it.id}" },
                                contentType = { "attempt_row" }
                            ) { attempt ->
                                MinimalAttemptRow(
                                    attempt = attempt,
                                    onClick = { onAttemptClick(attempt.id) },
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = tween(220),
                                        fadeOutSpec = tween(160),
                                        placementSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                    )
                                )
                            }
                        } else {
                            items(
                                items = state.recentAttempts.chunked(historyColumns),
                                key = { row -> "attempt_row_${row.first().id}" },
                                contentType = { "attempt_grid_row" }
                            ) { rowAttempts ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateItem(
                                            fadeInSpec = tween(220),
                                            fadeOutSpec = tween(160),
                                            placementSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                        ),
                                    horizontalArrangement = Arrangement.spacedBy(windowSpec.gridGap)
                                ) {
                                    rowAttempts.forEach { attempt ->
                                        MinimalAttemptRow(
                                            attempt = attempt,
                                            onClick = { onAttemptClick(attempt.id) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    repeat(historyColumns - rowAttempts.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    HomeHistoryTab.MISTAKE_LOG -> {
                        if (state.mistakeLog.isEmpty()) {
                            item(key = "empty_mistakes", contentType = "empty_hint") {
                                MinimalEmptyHint(
                                    title = "No saved upgrades yet",
                                    subtitle = "Tap \"Save to Mistake Log\" on any Band 8+ rewrite in your report.",
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = tween(220),
                                        fadeOutSpec = tween(160),
                                        placementSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                    )
                                )
                            }
                        } else if (historyColumns <= 1) {
                            items(
                                items = state.mistakeLog,
                                key = { "mistake_${it.id}" },
                                contentType = { "mistake_card" }
                            ) { entry ->
                                MinimalMistakeCard(
                                    entry = entry,
                                    onDelete = { onDeleteMistake(entry.id) },
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = tween(220),
                                        fadeOutSpec = tween(160),
                                        placementSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                    )
                                )
                            }
                        } else {
                            items(
                                items = state.mistakeLog.chunked(historyColumns),
                                key = { row -> "mistake_row_${row.first().id}" },
                                contentType = { "mistake_grid_row" }
                            ) { rowEntries ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateItem(
                                            fadeInSpec = tween(220),
                                            fadeOutSpec = tween(160),
                                            placementSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                        ),
                                    horizontalArrangement = Arrangement.spacedBy(windowSpec.gridGap)
                                ) {
                                    rowEntries.forEach { entry ->
                                        MinimalMistakeCard(
                                            entry = entry,
                                            onDelete = { onDeleteMistake(entry.id) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    repeat(historyColumns - rowEntries.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }
    val freshReward = if (!suppressAutoRewardDialog) state.newlyUnlockedReward else null
    if (freshReward != null) {
        DigitalRewardSpotlightDialog(
            reward = freshReward,
            isFreshUnlock = true,
            onDismiss = { onAcknowledgeReward(freshReward.id) }
        )
    }
}

@Composable
private fun HomeHeaderRow(
    targetBand: Double,
    hasExamPass: Boolean,
    remainingFreeMocks: Int,
    modifier: Modifier = Modifier
) {
    val windowSpec = MaterialTheme.windowSpec
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Summary",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = windowSpec.pageTitleFontSize,
                    lineHeight = windowSpec.pageTitleLineHeight,
                    letterSpacing = (-0.8).sp
                ),
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.testTag("home_title")
            )
            Text(
                text = "Abend · Target ${BandScoreMath.formatBand(targetBand)}",
                style = MaterialTheme.typography.labelMedium.withTabularNums(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        FreeMockStatusBadge(
            hasExamPass = hasExamPass,
            remainingFreeMocks = remainingFreeMocks,
            modifier = Modifier.testTag("free_mock_badge")
        )
    }
}

@Composable
private fun MinimalAttemptRow(
    attempt: GradedAttempt,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val windowSpec = MaterialTheme.windowSpec
    val scoreColor = bandScoreColor(attempt.grade.overallBand)
    val dateLabel = remember(attempt.createdAtEpochMs) {
        SimpleDateFormat("MMM d · HH:mm", Locale.getDefault())
            .format(Date(attempt.createdAtEpochMs))
    }

    LiquidGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .pressableScale(interactionSource)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            MiniProgressRing(
                progress = (attempt.grade.overallBand / 9.0).toFloat(),
                color = scoreColor,
                centerText = BandScoreMath.formatBand(attempt.grade.overallBand),
                size = windowSpec.miniRingSize,
                strokeWidth = if (windowSpec.isCompact) 4.5.dp else 5.5.dp
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = attempt.module.displayTitle(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = attempt.promptTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$dateLabel · ${attempt.wordCount} words",
                    style = MaterialTheme.typography.bodyMedium.withTabularNums(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.ieltsColors.textMuted,
                modifier = Modifier.size(windowSpec.chevronIconSize)
            )
        }
    }
}

@Composable
private fun MinimalMistakeCard(
    entry: MistakeLogEntity,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ieltsColors = MaterialTheme.ieltsColors
    val windowSpec = MaterialTheme.windowSpec
    LiquidGlassCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoFixHigh,
                        contentDescription = null,
                        tint = ieltsColors.bandHigh,
                        modifier = Modifier.size(if (windowSpec.isCompact) 16.dp else 20.dp)
                    )
                    Text(
                        text = entry.criterionLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = ieltsColors.bandHigh
                    )
                }
                BandPilotIconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(if (windowSpec.isCompact) 30.dp else 36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Remove mistake log entry",
                        tint = ieltsColors.textMuted,
                        modifier = Modifier.size(if (windowSpec.isCompact) 18.dp else 22.dp)
                    )
                }
            }
            Text(
                text = entry.originalText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textDecoration = TextDecoration.LineThrough
            )
            Surface(
                color = ieltsColors.highlightVocabBg,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = entry.upgradedBand8Text,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(12.dp)
                )
            }
            Text(
                text = entry.reason,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MinimalEmptyHint(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    LiquidGlassCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onActionClick != null) {
                Spacer(modifier = Modifier.height(2.dp))
                BandPilotButton(
                    onClick = onActionClick,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(42.dp)
                ) {
                    Text(actionLabel, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
