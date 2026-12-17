package com.bandpilot.app.data.prompts

import com.bandpilot.app.data.remote.BffGateway

class BffPromptRepository(
    private val bffGateway: BffGateway
) : PromptRepository {

    override suspend fun getWritingPrompts(): List<WritingPrompt> =
        bffGateway.fetchPrompts().writingPrompts

    override suspend fun getSpeakingPrompts(): List<SpeakingPromptSet> =
        bffGateway.fetchPrompts().speakingPrompts

    override suspend fun getWritingPromptById(id: String): WritingPrompt? =
        getWritingPrompts().firstOrNull { it.id == id }

    override suspend fun getSpeakingPromptById(id: String): SpeakingPromptSet? =
        getSpeakingPrompts().firstOrNull { it.id == id }
}
