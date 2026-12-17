package com.bandpilot.app.ui.rewards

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bandpilot.app.data.rewards.DigitalReward
import com.bandpilot.app.data.rewards.RewardCategory
import com.bandpilot.app.di.AppContainer
import com.bandpilot.app.ui.components.DigitalRewardCard
import com.bandpilot.app.ui.components.DigitalRewardSpotlightDialog
import com.bandpilot.app.ui.components.FixedStreakBannerCard
import com.bandpilot.app.ui.components.staggeredEntrance
import com.bandpilot.app.ui.theme.adaptiveWidth
import com.bandpilot.app.ui.theme.ieltsColors
import com.bandpilot.app.ui.theme.windowSpec
import com.bandpilot.app.ui.theme.withTabularNums

@Composable
fun RewardsRoute(
    appContainer: AppContainer,
    scrollToTopSignal: Int = 0,
    onBackToSummary: () -> Unit
) {
    val viewModel: RewardsViewModel = viewModel(
        factory = RewardsViewModel.Factory(
            sessionCoordinator = appContainer.sessionCoordinator,
            preferencesRepository = appContainer.userPreferencesRepository
        )
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    RewardsScreen(
        state = state,
        scrollToTopSignal = scrollToTopSignal,
        onBackToSummary = onBackToSummary
    )
}

@Composable
fun RewardsScreen(
    state: RewardsUiState,
    scrollToTopSignal: Int = 0,
    onBackToSummary: () -> Unit
) {
    val ieltsColors = MaterialTheme.ieltsColors
    val windowSpec = MaterialTheme.windowSpec
    val listState = rememberLazyListState()
    var inspectedReward by remember { mutableStateOf<DigitalReward?>(null) }

    LaunchedEffect(scrollToTopSignal) {
        if (scrollToTopSignal > 0) {
            listState.animateScrollToItem(0)
        }
    }

    val streakRewards = remember(state.rewardsState.rewards) {
        state.rewardsState.rewards.filter { it.category == RewardCategory.STREAK }
    }
    val taskRewards = remember(state.rewardsState.rewards) {
        state.rewardsState.rewards.filter { it.category == RewardCategory.TASK }
    }
    val goalRewards = remember(state.rewardsState.rewards) {
        state.rewardsState.rewards.filter { it.category == RewardCategory.GOAL }
    }

    Scaffold(
        containerColor = Color.Transparent
    ) { innerPadding ->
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
                RewardsHeaderRow(
                    unlockedCount = state.rewardsState.unlockedCount,
                    totalCount = state.rewardsState.rewards.size,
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
                    verticalArrangement = Arrangement.spacedBy(windowSpec.gridGap)
                ) {
                    item(key = "streak_banner", contentType = "streak_banner") {
                        FixedStreakBannerCard(
                            streak = state.rewardsState.streak
                        )
                    }

                rewardCategorySection(
                    sectionKey = "streak",
                    title = "Fixed-Day Streaks",
                    rewards = streakRewards,
                    columns = windowSpec.rewardColumns,
                    gridGap = windowSpec.gridGap,
                    medalSize = windowSpec.rewardMedalSize,
                    onRewardClick = { inspectedReward = it }
                )

                rewardCategorySection(
                    sectionKey = "task",
                    title = "Task Completions",
                    rewards = taskRewards,
                    columns = windowSpec.rewardColumns,
                    gridGap = windowSpec.gridGap,
                    medalSize = windowSpec.rewardMedalSize,
                    onRewardClick = { inspectedReward = it }
                )

                rewardCategorySection(
                    sectionKey = "goal",
                    title = "Score & Word Goals",
                    rewards = goalRewards,
                    columns = windowSpec.rewardColumns,
                    gridGap = windowSpec.gridGap,
                    medalSize = windowSpec.rewardMedalSize,
                    onRewardClick = { inspectedReward = it }
                )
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

@Composable
private fun RewardsHeaderRow(
    unlockedCount: Int,
    totalCount: Int,
    modifier: Modifier = Modifier
) {
    val ieltsColors = MaterialTheme.ieltsColors
    val windowSpec = MaterialTheme.windowSpec
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Awards",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = windowSpec.pageTitleFontSize,
                    lineHeight = windowSpec.pageTitleLineHeight,
                    letterSpacing = (-0.8).sp
                ),
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.testTag("rewards_title")
            )
            Text(
                text = "Digital Rewards & Fixed Streaks",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Surface(
            color = ieltsColors.highlightVocabBg,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.testTag("rewards_count_badge")
        ) {
            Text(
                text = "$unlockedCount/$totalCount Earned",
                style = MaterialTheme.typography.labelMedium.withTabularNums(),
                fontWeight = FontWeight.Bold,
                color = ieltsColors.bandHigh,
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
            )
        }
    }
}

private fun LazyListScope.rewardCategorySection(
    sectionKey: String,
    title: String,
    rewards: List<DigitalReward>,
    columns: Int,
    gridGap: Dp,
    medalSize: Dp,
    onRewardClick: (DigitalReward) -> Unit
) {
    val unlockedCount = rewards.count { it.isUnlocked }
    val safeCols = columns.coerceAtLeast(1)
    val rows = rewards.chunked(safeCols)

    item(key = "header_$sectionKey", contentType = "category_header") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    top = if (MaterialTheme.windowSpec.isCompact) 12.dp else 16.dp,
                    bottom = 2.dp
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp)
            )
            Text(
                text = "$unlockedCount/${rewards.size}",
                style = MaterialTheme.typography.labelMedium.withTabularNums(),
                color = MaterialTheme.ieltsColors.textMuted
            )
        }
    }

    items(
        items = rows,
        key = { row -> "${sectionKey}_${safeCols}_${row.first().id}" },
        contentType = { "reward_pair" }
    ) { rowItems ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gridGap)
        ) {
            rowItems.forEach { reward ->
                DigitalRewardCard(
                    reward = reward,
                    medalSize = medalSize,
                    onClick = { onRewardClick(reward) },
                    modifier = Modifier.weight(1f)
                )
            }
            repeat(safeCols - rowItems.size) {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}
