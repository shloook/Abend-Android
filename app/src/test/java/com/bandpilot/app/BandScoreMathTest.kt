package com.bandpilot.app

import com.bandpilot.app.data.remote.BandScoreMath
import com.bandpilot.app.ui.theme.AmberDark
import com.bandpilot.app.ui.theme.DarkBorder
import com.bandpilot.app.ui.theme.DarkTextMuted
import com.bandpilot.app.ui.theme.EmeraldDark
import com.bandpilot.app.ui.theme.IeltsExtendedColors
import com.bandpilot.app.ui.theme.FitnessLimeDark
import com.bandpilot.app.ui.theme.RoseDark
import com.bandpilot.app.ui.theme.Sky400
import com.bandpilot.app.ui.theme.bandScoreColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BandScoreMathTest {

    @Test
    fun roundToHalfBand_roundsToNearestHalfWithinBounds() {
        assertEquals(6.5, BandScoreMath.roundToHalfBand(6.4), 0.001)
        assertEquals(6.5, BandScoreMath.roundToHalfBand(6.62), 0.001)
        assertEquals(7.0, BandScoreMath.roundToHalfBand(6.75), 0.001)
        assertEquals(0.0, BandScoreMath.roundToHalfBand(-1.5), 0.001)
        assertEquals(9.0, BandScoreMath.roundToHalfBand(10.0), 0.001)
    }

    @Test
    fun computeEstimatedBand_averagesAndRounds() {
        assertNull(BandScoreMath.computeEstimatedBand(emptyList()))
        assertEquals(6.5, BandScoreMath.computeEstimatedBand(listOf(6.0, 6.5, 7.0))!!, 0.001)
        assertEquals(7.0, BandScoreMath.computeEstimatedBand(listOf(6.5, 7.0, 7.0))!!, 0.001)
    }

    @Test
    fun countWords_handlesWhitespaceAndEmptyStrings() {
        assertEquals(0, BandScoreMath.countWords(""))
        assertEquals(0, BandScoreMath.countWords("   \n\t  "))
        assertEquals(4, BandScoreMath.countWords("Remote   work reduces\ncommutes."))
    }

    @Test
    fun formatTimerSeconds_formatsMinutesAndSeconds() {
        assertEquals("00:00", BandScoreMath.formatTimerSeconds(-5))
        assertEquals("01:00", BandScoreMath.formatTimerSeconds(60))
        assertEquals("19:42", BandScoreMath.formatTimerSeconds(19 * 60 + 42))
        assertEquals("40:00", BandScoreMath.formatTimerSeconds(40 * 60))
    }

    @Test
    fun bandScoreColor_mapsOfficialThresholdsCorrectly() {
        val colors = IeltsExtendedColors(
            borderSubtle = DarkBorder,
            textMuted = DarkTextMuted,
            aiGlow = Sky400,
            bandHigh = EmeraldDark,
            bandMid = AmberDark,
            bandLow = RoseDark,
            highlightVocabBg = EmeraldDark.copy(alpha = 0.14f),
            highlightCohesionBg = AmberDark.copy(alpha = 0.14f),
            highlightGrammarBg = RoseDark.copy(alpha = 0.14f),
            highlightAiRewriteBg = FitnessLimeDark.copy(alpha = 0.15f)
        )
        assertEquals(EmeraldDark, bandScoreColor(9.0, colors))
        assertEquals(EmeraldDark, bandScoreColor(7.5, colors))
        assertEquals(AmberDark, bandScoreColor(7.4, colors))
        assertEquals(AmberDark, bandScoreColor(6.0, colors))
        assertEquals(RoseDark, bandScoreColor(5.5, colors))
        assertEquals(RoseDark, bandScoreColor(0.0, colors))
    }
}
