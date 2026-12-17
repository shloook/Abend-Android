package com.bandpilot.app

import com.bandpilot.app.data.remote.CriteriaAverageDto
import com.bandpilot.app.data.remote.DashboardSummaryDto
import com.bandpilot.app.data.remote.DigitalRewardDto
import com.bandpilot.app.data.remote.RewardDashboardDto
import com.bandpilot.app.data.remote.StreakSummaryDto
import com.bandpilot.app.data.remote.toDomain
import com.bandpilot.app.data.rewards.RewardCategory
import com.bandpilot.app.data.rewards.RewardVisualStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RewardEngineTest {

    @Test
    fun dashboardDto_keepsEmptyCriteriaNullAndMapsServerRewardsAccurately() {
        val empty = DashboardSummaryDto().toDomain()
        assertFalse(empty.criteriaSummary.hasEvaluatedData)
        assertNull(empty.criteriaSummary.taskResponse)
        assertNull(empty.criteriaSummary.cohesion)
        assertNull(empty.estimatedBand)

        val hydrated = DashboardSummaryDto(
            estimatedBand = 7.42,
            criteriaSummary = CriteriaAverageDto(
                taskResponse = 7.6,
                cohesion = 7.1,
                lexical = 7.4,
                grammar = 6.9,
                hasEvaluatedData = true
            ),
            rewardsState = RewardDashboardDto(
                streak = StreakSummaryDto(currentStreakDays = 3, longestStreakDays = 3, activeToday = true),
                rewards = listOf(
                    DigitalRewardDto(
                        id = "first_session",
                        title = "First Step",
                        subtitle = "Completed 1 mock",
                        requirementText = "Complete 1 mock",
                        category = "TASK",
                        visualStyle = "STAR_RING",
                        isUnlocked = true,
                        progressFraction = 1.0f,
                        progressLabel = "Completed",
                        unlockedAtEpochMs = 1_700_000_000_000L
                    ),
                    DigitalRewardDto(
                        id = "streak_3_days",
                        title = "3-Day Streak",
                        subtitle = "3-day cadence",
                        requirementText = "3 days",
                        category = "STREAK",
                        visualStyle = "STREAK_INTERLOCK",
                        isUnlocked = true,
                        progressFraction = 1.0f,
                        progressLabel = "3 of 3 days",
                        unlockedAtEpochMs = 1_700_086_400_000L
                    )
                ),
                unlockedCount = 2,
                featuredReward = null
            ),
            totalMocksCompleted = 3
        ).toDomain()

        assertTrue(hydrated.criteriaSummary.hasEvaluatedData)
        assertEquals(7.5, hydrated.estimatedBand!!, 0.001)
        assertEquals(7.5, hydrated.criteriaSummary.taskResponse!!, 0.001)
        assertEquals(7.0, hydrated.criteriaSummary.cohesion!!, 0.001)
        assertEquals(2, hydrated.rewardsState.unlockedCount)
        assertEquals(RewardCategory.STREAK, hydrated.rewardsState.featuredReward!!.category)
        assertEquals(RewardVisualStyle.STREAK_INTERLOCK, hydrated.rewardsState.featuredReward!!.visualStyle)
        assertEquals(3, hydrated.rewardsState.streak.currentStreakDays)
        assertTrue(hydrated.rewardsState.streak.activeToday)
    }
}
