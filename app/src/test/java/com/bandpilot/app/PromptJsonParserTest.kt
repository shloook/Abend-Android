package com.bandpilot.app

import com.bandpilot.app.data.prompts.PromptJsonParser
import com.bandpilot.app.data.prompts.WritingTaskType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PromptJsonParserTest {

    private fun readServerPromptFile(relativePath: String): String {
        val candidates = listOf(
            File("../backend/data/prompts/$relativePath"),
            File("backend/data/prompts/$relativePath")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate backend prompt file $relativePath from ${File(".").absolutePath}")
        return file.readText()
    }

    @Test
    fun noStaticPromptAssetsShippedInAndroidClient() {
        val clientAssets = listOf(
            File("src/main/assets/prompts/writing_prompts.json"),
            File("app/src/main/assets/prompts/writing_prompts.json"),
            File("src/main/assets/prompts/speaking_prompts.json"),
            File("app/src/main/assets/prompts/speaking_prompts.json")
        )
        assertTrue(
            "Static IELTS prompt files must live exclusively on the BFF server, not in Android assets.",
            clientAssets.none { it.exists() }
        )
    }

    @Test
    fun writingPromptBank_contains15ValidAcademicPromptsOnBff() {
        val prompts = PromptJsonParser.parseWritingPrompts(readServerPromptFile("writing_prompts.json"))
        assertEquals(15, prompts.size)
        assertEquals(15, prompts.map { it.id }.distinct().size)

        val task1 = prompts.filter { it.taskType == WritingTaskType.TASK_1 }
        val task2 = prompts.filter { it.taskType == WritingTaskType.TASK_2 }
        assertTrue(task1.isNotEmpty())
        assertTrue(task2.isNotEmpty())

        task1.forEach { p ->
            assertEquals(20, p.durationMinutes)
            assertEquals(150, p.minWords)
            assertNotNull("Task 1 prompt ${p.id} must include structured chartSummary", p.chartSummary)
        }
        task2.forEach { p ->
            assertEquals(40, p.durationMinutes)
            assertEquals(250, p.minWords)
        }
    }

    @Test
    fun speakingPromptBank_contains15ValidCueCardSetsOnBff() {
        val sets = PromptJsonParser.parseSpeakingPrompts(readServerPromptFile("speaking_prompts.json"))
        assertEquals(15, sets.size)
        assertEquals(15, sets.map { it.id }.distinct().size)

        sets.forEach { set ->
            assertTrue(set.part1Questions.size >= 3)
            assertTrue(set.part2CueCard.topic.isNotBlank())
            assertTrue(set.part2CueCard.bullets.size >= 3)
            assertTrue(set.part3Questions.size >= 3)
        }
    }
}
