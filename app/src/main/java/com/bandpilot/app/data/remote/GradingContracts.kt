package com.bandpilot.app.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

@Serializable
enum class ExamModule {
    WRITING_TASK_1,
    WRITING_TASK_2,
    SPEAKING;

    fun primaryCriterionLabel(): String = when (this) {
        WRITING_TASK_1 -> "Task Achievement"
        WRITING_TASK_2 -> "Task Response"
        SPEAKING -> "Fluency & Pronunciation"
    }

    fun displayTitle(): String = when (this) {
        WRITING_TASK_1 -> "Writing Task 1"
        WRITING_TASK_2 -> "Writing Task 2"
        SPEAKING -> "Speaking"
    }
}

@Serializable
data class GradeRequestDto(
    val module: ExamModule,
    val prompt: String,
    val response: String,
    @SerialName("word_count") val wordCount: Int? = null,
    @SerialName("duration_seconds") val durationSeconds: Int? = null
)

@Serializable
data class CriterionScoreDto(
    val score: Double,
    val feedback: String
)

@Serializable
data class CriteriaBreakdownDto(
    @SerialName("task_response") val taskResponse: CriterionScoreDto,
    @SerialName("coherence_cohesion") val coherenceCohesion: CriterionScoreDto,
    @SerialName("lexical_resource") val lexicalResource: CriterionScoreDto,
    @SerialName("grammar_accuracy") val grammarAccuracy: CriterionScoreDto
)

@Serializable
data class SentenceUpgradeDto(
    val original: String,
    @SerialName("upgraded_band_8") val upgradedBand8: String,
    val reason: String
)

@Serializable
data class GradeResponseDto(
    @SerialName("overall_band") val overallBand: Double,
    val criteria: CriteriaBreakdownDto,
    @SerialName("top_3_weaknesses") val top3Weaknesses: List<String>,
    @SerialName("sentence_upgrades") val sentenceUpgrades: List<SentenceUpgradeDto>,
    @SerialName("examiner_summary") val examinerSummary: String
)

object BandScoreMath {
    private val whitespaceRegex = Regex("\\s+")

    fun roundToHalfBand(score: Double): Double {
        if (score.isNaN() || score.isInfinite()) return 0.0
        val clamped = score.coerceIn(0.0, 9.0)
        return (clamped * 2.0).roundToInt() / 2.0
    }

    fun formatBand(score: Double): String {
        val rounded = roundToHalfBand(score)
        return String.format(java.util.Locale.US, "%.1f", rounded)
    }

    fun computeEstimatedBand(scores: List<Double>): Double? {
        if (scores.isEmpty()) return null
        return roundToHalfBand(scores.average())
    }

    fun countWords(text: String): Int {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return 0
        return trimmed.split(whitespaceRegex).count { it.isNotBlank() }
    }

    fun formatTimerSeconds(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val minutes = safe / 60
        val seconds = safe % 60
        return String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
    }
}
