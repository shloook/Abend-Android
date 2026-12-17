package com.bandpilot.app.data.rewards

enum class RewardCategory {
    TASK,
    GOAL,
    STREAK
}

enum class RewardVisualStyle {
    STAR_RING,
    NIB_CREST,
    CHART_COMPASS,
    WAVE_HEXAGON,
    BALANCE_SCALE,
    MARATHON_TORCH,
    WORD_LAUREL,
    BAND_CROWN,
    BAND_DIAMOND,
    PRECISION_SEAL,
    STREAK_INTERLOCK,
    STREAK_SHIELD,
    STREAK_FLAME,
    STREAK_NOVA,
    UPGRADE_GEM,
    LEXICON_CREST
}

data class DigitalReward(
    val id: String,
    val title: String,
    val subtitle: String,
    val requirementText: String,
    val category: RewardCategory,
    val visualStyle: RewardVisualStyle,
    val isUnlocked: Boolean,
    val progressFraction: Float,
    val progressLabel: String,
    val unlockedAtEpochMs: Long? = null
)

data class StreakSummary(
    val currentStreakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val activeToday: Boolean = false
)

data class RewardDashboardState(
    val streak: StreakSummary = StreakSummary(),
    val rewards: List<DigitalReward> = emptyList()
) {
    val unlockedCount: Int
        get() = rewards.count { it.isUnlocked }

    val featuredReward: DigitalReward?
        get() = rewards.lastOrNull { it.isUnlocked }
            ?: rewards.firstOrNull { it.id == "streak_3_days" }
            ?: rewards.firstOrNull()
}

data class CriteriaDashboardSummary(
    val taskResponse: Double? = null,
    val cohesion: Double? = null,
    val lexical: Double? = null,
    val grammar: Double? = null,
    val hasEvaluatedData: Boolean = false
)

data class DashboardSummarySnapshot(
    val estimatedBand: Double? = null,
    val criteriaSummary: CriteriaDashboardSummary = CriteriaDashboardSummary(),
    val rewardsState: RewardDashboardState = RewardDashboardState(),
    val newlyUnlockedReward: DigitalReward? = null,
    val writingTrendBars: List<Float> = emptyList(),
    val speakingTrendBars: List<Float> = emptyList(),
    val totalMocksCompleted: Int = 0,
    val writingMocksCount: Int = 0,
    val speakingMocksCount: Int = 0,
    val latestWritingBand: Double? = null,
    val latestSpeakingBand: Double? = null,
    val latestAttemptDurationSec: Int = 0
)
