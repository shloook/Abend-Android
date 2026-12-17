package com.bandpilot.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "attempts")
data class AttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val authUid: String = "",
    val module: String,
    val promptId: String,
    val promptTitle: String,
    val responseText: String,
    val wordCount: Int,
    val durationSeconds: Int,
    val overallBand: Double,
    val taskResponseScore: Double,
    val taskResponseFeedback: String,
    val coherenceScore: Double,
    val coherenceFeedback: String,
    val lexicalScore: Double,
    val lexicalFeedback: String,
    val grammarScore: Double,
    val grammarFeedback: String,
    val topWeaknessesJson: String,
    val sentenceUpgradesJson: String,
    val examinerSummary: String,
    val createdAtEpochMs: Long
)

@Entity(tableName = "mistake_log")
data class MistakeLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val authUid: String = "",
    val attemptId: Long,
    val module: String,
    val criterionLabel: String,
    val originalText: String,
    val upgradedBand8Text: String,
    val reason: String,
    val createdAtEpochMs: Long
)
