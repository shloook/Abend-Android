package com.bandpilot.app.ui.report

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bandpilot.app.audio.LocalSoundFeedback
import com.bandpilot.app.data.local.UserEntitlementState
import com.bandpilot.app.data.remote.BandScoreMath
import com.bandpilot.app.data.remote.SentenceUpgradeDto
import com.bandpilot.app.data.rewards.DigitalReward
import com.bandpilot.app.di.AppContainer
import com.bandpilot.app.ui.components.BandPilotButton
import com.bandpilot.app.ui.components.BandPilotTextButton
import com.bandpilot.app.ui.components.CriteriaRingsGrid
import com.bandpilot.app.ui.components.CriterionRingMetric
import com.bandpilot.app.ui.components.DigitalAwardMedal
import com.bandpilot.app.ui.components.DigitalRewardSpotlightDialog
import com.bandpilot.app.ui.components.FitnessBackButton
import com.bandpilot.app.ui.components.HeroBandScoreRing
import com.bandpilot.app.ui.components.LiquidGlassCard
import com.bandpilot.app.ui.components.staggeredEntrance
import com.bandpilot.app.ui.theme.adaptiveWidth
import com.bandpilot.app.ui.theme.ieltsColors
import com.bandpilot.app.ui.theme.windowSpec
import com.bandpilot.app.ui.theme.withTabularNums

@Composable
fun ReportRoute(
    attemptId: Long,
    showPostFreeMockPaywall: Boolean,
    appContainer: AppContainer,
    onDone: (shouldTriggerPaywall: Boolean) -> Unit
) {
    val viewModel: ReportViewModel = viewModel(
        factory = ReportViewModel.Factory(
            attemptId = attemptId,
            attemptRepository = appContainer.attemptRepository,
            preferencesRepository = appContainer.userPreferencesRepository,
            sessionCoordinator = appContainer.sessionCoordinator
        )
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val sound = LocalSoundFeedback.current

    LaunchedEffect(state.attempt?.id) {
        if (state.attempt != null) {
            sound.playSuccess()
        }
    }

    val finishAction = {
        val shouldTriggerPaywall = UserEntitlementState.MODULE_PAYWALL_ENABLED && showPostFreeMockPaywall && !state.hasExamPass
        onDone(shouldTriggerPaywall)
    }

    BackHandler(onBack = finishAction)

    ReportScreen(
        state = state,
        onBackOrDone = finishAction,
        onSaveUpgrade = {
            sound.playSuccess()
            viewModel.saveUpgradeToMistakeLog(it)
        },
        onSaveAllUpgrades = {
            sound.playSuccess()
            viewModel.saveAllUpgradesToMistakeLog()
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportScreen(
    state: ReportUiState,
    onBackOrDone: () -> Unit,
    onSaveUpgrade: (SentenceUpgradeDto) -> Unit,
    onSaveAllUpgrades: () -> Unit
) {
    val attempt = state.attempt
    val ieltsColors = MaterialTheme.ieltsColors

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
                        onClick = onBackOrDone,
                        contentDescription = "Back to Home",
                        modifier = Modifier.padding(start = 10.dp)
                    )
                },
                title = {
                    Text(
                        text = "Instant Band Report",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.testTag("report_title")
                    )
                }
            )
        }
    ) { innerPadding ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
            return@Scaffold
        }

        if (attempt == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Report not found.",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    BandPilotButton(onClick = onBackOrDone) {
                        Text("Back to Hub")
                    }
                }
            }
            return@Scaffold
        }

        val grade = attempt.grade
        val sound = LocalSoundFeedback.current
        val windowSpec = MaterialTheme.windowSpec
        var selectedCriterionKey by rememberSaveable(attempt.id) { mutableStateOf("task") }
        var inspectedReward by remember { mutableStateOf<DigitalReward?>(null) }

        val criteriaEntries = listOf(
            ReportCriterionEntry(
                metric = CriterionRingMetric(
                    key = "task",
                    title = attempt.module.primaryCriterionLabel(),
                    score = grade.criteria.taskResponse.score,
                    ringColor = MaterialTheme.colorScheme.primary,
                    caption = "Tap for note"
                ),
                feedback = grade.criteria.taskResponse.feedback
            ),
            ReportCriterionEntry(
                metric = CriterionRingMetric(
                    key = "cohesion",
                    title = "Cohesion",
                    score = grade.criteria.coherenceCohesion.score,
                    ringColor = ieltsColors.aiGlow,
                    caption = "Tap for note"
                ),
                feedback = grade.criteria.coherenceCohesion.feedback
            ),
            ReportCriterionEntry(
                metric = CriterionRingMetric(
                    key = "lexical",
                    title = "Lexical Resource",
                    score = grade.criteria.lexicalResource.score,
                    ringColor = ieltsColors.bandHigh,
                    caption = "Tap for note"
                ),
                feedback = grade.criteria.lexicalResource.feedback
            ),
            ReportCriterionEntry(
                metric = CriterionRingMetric(
                    key = "grammar",
                    title = "Grammar",
                    score = grade.criteria.grammarAccuracy.score,
                    ringColor = ieltsColors.bandMid,
                    caption = "Tap for note"
                ),
                feedback = grade.criteria.grammarAccuracy.feedback
            )
        )
        val activeCriterion = criteriaEntries.firstOrNull { it.metric.key == selectedCriterionKey }
            ?: criteriaEntries.first()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .consumeWindowInsets(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxHeight()
                    .adaptiveWidth(windowSpec.maxContentWidth),
                contentPadding = PaddingValues(
                    start = windowSpec.horizontalPadding,
                    end = windowSpec.horizontalPadding,
                    top = 8.dp,
                    bottom = innerPadding.calculateBottomPadding() + 16.dp
                ),
                verticalArrangement = Arrangement.spacedBy(windowSpec.sectionSpacing)
            ) {
                item {
                    LiquidGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggeredEntrance(0)
                            .testTag("report_overall_band_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HeroBandScoreRing(
                                bandScore = grade.overallBand,
                                topLabel = "SESSION BAND",
                                size = windowSpec.heroBandRingSize,
                                strokeWidth = 14.dp
                            )
                            Text(
                                text = when {
                                    grade.overallBand >= 7.5 -> "Peak Performance"
                                    grade.overallBand >= 6.5 -> "Strong Session"
                                    else -> "Solid Baseline"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = attempt.promptTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "${attempt.module.displayTitle()} · ${attempt.wordCount} words · ${BandScoreMath.formatTimerSeconds(attempt.durationSeconds)}",
                                style = MaterialTheme.typography.labelMedium.withTabularNums(),
                                color = ieltsColors.textMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Criteria Rings",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Tap any ring to inspect",
                            style = MaterialTheme.typography.labelMedium,
                            color = ieltsColors.textMuted
                        )
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CriteriaRingsGrid(
                            metrics = criteriaEntries.map { it.metric },
                            selectedKey = activeCriterion.metric.key,
                            columns = windowSpec.criteriaColumns,
                            ringSize = windowSpec.criterionRingSize,
                            gap = windowSpec.gridGap,
                            entranceKey = attempt.id,
                            onSelectMetric = { clicked ->
                                if (clicked.key != selectedCriterionKey) {
                                    sound.playTabChange()
                                    selectedCriterionKey = clicked.key
                                }
                            }
                        )

                        AnimatedContent(
                            targetState = activeCriterion,
                            transitionSpec = {
                                (slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 4 } +
                                    fadeIn(tween(220))) togetherWith
                                    (slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { -it / 4 } +
                                        fadeOut(tween(160)))
                            },
                            label = "selected_criterion_note"
                        ) { focused ->
                            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(9.dp)
                                                    .clip(CircleShape)
                                                    .background(focused.metric.ringColor)
                                            )
                                            Text(
                                                text = focused.metric.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Text(
                                            text = "${BandScoreMath.formatBand(focused.metric.score ?: 0.0)} / 9.0",
                                            style = MaterialTheme.typography.labelLarge.withTabularNums(),
                                            color = focused.metric.ringColor
                                        )
                                    }
                                    Text(
                                        text = focused.feedback,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                if (grade.top3Weaknesses.isNotEmpty() && windowSpec.useTwoPaneWorkspace) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(windowSpec.gridGap),
                            verticalAlignment = Alignment.Top
                        ) {
                            ReportWeaknessesCard(
                                weaknesses = grade.top3Weaknesses,
                                modifier = Modifier
                                    .weight(1f)
                                    .staggeredEntrance(5)
                            )
                            ReportCoachSummaryCard(
                                examinerSummary = grade.examinerSummary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    if (grade.top3Weaknesses.isNotEmpty()) {
                        item {
                            ReportWeaknessesCard(
                                weaknesses = grade.top3Weaknesses,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .staggeredEntrance(5)
                            )
                        }
                    }
                }

                if (grade.sentenceUpgrades.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Band 8+ Upgrades",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            val allSaved = grade.sentenceUpgrades.all { state.savedOriginals.contains(it.original) }
                            if (!allSaved) {
                                BandPilotTextButton(onClick = onSaveAllUpgrades) {
                                    Text("Save All", color = MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                            }
                        }
                    }

                    if (windowSpec.historyColumns <= 1) {
                        itemsIndexed(grade.sentenceUpgrades) { index, upgrade ->
                            val isSaved = state.savedOriginals.contains(upgrade.original)
                            SentenceUpgradeCard(
                                upgrade = upgrade,
                                isSaved = isSaved,
                                onSaveClick = { onSaveUpgrade(upgrade) },
                                testTag = "save_mistake_$index"
                            )
                        }
                    } else {
                        itemsIndexed(grade.sentenceUpgrades.chunked(windowSpec.historyColumns)) { rowIdx, rowUpgrades ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(windowSpec.gridGap)
                            ) {
                                rowUpgrades.forEachIndexed { colIdx, upgrade ->
                                    val absoluteIdx = rowIdx * windowSpec.historyColumns + colIdx
                                    val isSaved = state.savedOriginals.contains(upgrade.original)
                                    SentenceUpgradeCard(
                                        upgrade = upgrade,
                                        isSaved = isSaved,
                                        onSaveClick = { onSaveUpgrade(upgrade) },
                                        testTag = "save_mistake_$absoluteIdx",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(windowSpec.historyColumns - rowUpgrades.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                if (grade.top3Weaknesses.isEmpty() || !windowSpec.useTwoPaneWorkspace) {
                    item {
                        ReportCoachSummaryCard(
                            examinerSummary = grade.examinerSummary,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (state.unlockedRewards.isNotEmpty()) {
                    item {
                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("report_rewards_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Digital Rewards Earned",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ieltsColors.bandHigh
                                    )
                                    if (state.streakDays > 0) {
                                        Text(
                                            text = "${state.streakDays}d Streak",
                                            style = MaterialTheme.typography.labelMedium.withTabularNums(),
                                            color = ieltsColors.bandMid
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    state.unlockedRewards.forEach { reward ->
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { inspectedReward = reward }
                                                .padding(6.dp)
                                        ) {
                                            DigitalAwardMedal(
                                                reward = reward,
                                                size = if (MaterialTheme.windowSpec.isCompact) 56.dp else 72.dp
                                            )
                                            Text(
                                                text = reward.title,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    BandPilotButton(
                        onClick = onBackOrDone,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("report_done_btn"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text("Done · Back to Hub", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        val activeReward = inspectedReward
        if (activeReward != null) {
            DigitalRewardSpotlightDialog(
                reward = activeReward,
                isFreshUnlock = false,
                onDismiss = { inspectedReward = null }
            )
        }
    }
}

@Composable
private fun ReportWeaknessesCard(
    weaknesses: List<String>,
    modifier: Modifier = Modifier
) {
    val ieltsColors = MaterialTheme.ieltsColors
    LiquidGlassCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Next Band Gains",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            weaknesses.forEachIndexed { idx, weakness ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    val badgeDiameter = if (MaterialTheme.windowSpec.isCompact) 22.dp else 28.dp
                    Box(
                        modifier = Modifier
                            .size(badgeDiameter)
                            .clip(CircleShape)
                            .background(ieltsColors.highlightAiRewriteBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${idx + 1}",
                            style = MaterialTheme.typography.labelMedium.withTabularNums(),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Text(
                        text = weakness,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun ReportCoachSummaryCard(
    examinerSummary: String,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Coach Summary",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = examinerSummary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun SentenceUpgradeCard(
    upgrade: SentenceUpgradeDto,
    isSaved: Boolean,
    onSaveClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val ieltsColors = MaterialTheme.ieltsColors
    LiquidGlassCard(
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "ORIGINAL",
                style = MaterialTheme.typography.labelSmall,
                color = ieltsColors.textMuted
            )
            Text(
                text = upgrade.original,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textDecoration = TextDecoration.LineThrough
            )

            Text(
                text = "BAND 8+ REWRITE",
                style = MaterialTheme.typography.labelSmall,
                color = ieltsColors.bandHigh
            )
            Surface(
                color = ieltsColors.highlightVocabBg,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = upgrade.upgradedBand8,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(13.dp)
                )
            }

            Text(
                text = upgrade.reason,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            BandPilotButton(
                onClick = onSaveClick,
                enabled = !isSaved,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag(testTag),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isSaved) ieltsColors.highlightVocabBg else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (isSaved) ieltsColors.bandHigh else MaterialTheme.colorScheme.onSurface,
                    disabledContainerColor = ieltsColors.highlightVocabBg,
                    disabledContentColor = ieltsColors.bandHigh
                )
            ) {
                AnimatedContent(
                    targetState = isSaved,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                    label = "save_state"
                ) { saved ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (saved) Icons.Outlined.BookmarkAdded else Icons.Outlined.BookmarkAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (saved) "Saved to Mistake Log" else "Save to Mistake Log",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

private data class ReportCriterionEntry(
    val metric: CriterionRingMetric,
    val feedback: String
)
