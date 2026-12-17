package com.bandpilot.app.data.prompts

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
enum class WritingTaskType {
    TASK_1,
    TASK_2
}

@Serializable
data class ChartSummary(
    val unitNote: String,
    val headers: List<String>,
    val rows: List<List<String>>
)

@Serializable
data class WritingPrompt(
    val id: String,
    val taskType: WritingTaskType,
    val title: String,
    val category: String,
    val durationMinutes: Int,
    val minWords: Int,
    val instruction: String,
    val promptText: String,
    val chartSummary: ChartSummary? = null
)

@Serializable
data class CueCardPrompt(
    val topic: String,
    val bullets: List<String>
)

@Serializable
data class SpeakingPromptSet(
    val id: String,
    val title: String,
    val topicTag: String,
    val part1Questions: List<String>,
    val part2CueCard: CueCardPrompt,
    val part3Questions: List<String>
)

interface PromptRepository {
    suspend fun getWritingPrompts(): List<WritingPrompt>
    suspend fun getSpeakingPrompts(): List<SpeakingPromptSet>
    suspend fun getWritingPromptById(id: String): WritingPrompt?
    suspend fun getSpeakingPromptById(id: String): SpeakingPromptSet?
    fun clearCache() {}
}

object PromptJsonParser {
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    fun parseWritingPrompts(rawJson: String): List<WritingPrompt> =
        json.decodeFromString<List<WritingPrompt>>(rawJson)

    fun parseSpeakingPrompts(rawJson: String): List<SpeakingPromptSet> =
        json.decodeFromString<List<SpeakingPromptSet>>(rawJson)
}
