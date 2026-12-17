package com.bandpilot.app

import androidx.compose.ui.unit.dp
import com.bandpilot.app.ui.theme.BandPilotWidthTier
import com.bandpilot.app.ui.theme.BandPilotWindowSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BandPilotSmokeTest {
    @Test
    fun smokeCheckPasses() {
        assertEquals("com.bandpilot.app", BuildConfig.APPLICATION_ID)
    }

    @Test
    fun adaptiveWindowSpec_scalesAcrossPhoneIpadTabletAndDesktop() {
        val phone = BandPilotWindowSpec(widthDp = 412.dp, heightDp = 915.dp, tier = BandPilotWidthTier.COMPACT)
        assertEquals(2, phone.criteriaColumns)
        assertEquals(2, phone.rewardColumns)
        assertFalse(phone.useTwoPaneWorkspace)
        assertFalse(phone.useTwoPaneProfile)
        assertEquals(52.dp, phone.dockItemHeight)

        val ipadPortrait = BandPilotWindowSpec(widthDp = 768.dp, heightDp = 1024.dp, tier = BandPilotWidthTier.MEDIUM)
        assertEquals(4, ipadPortrait.criteriaColumns)
        assertEquals(3, ipadPortrait.rewardColumns)
        assertEquals(2, ipadPortrait.historyColumns)
        assertFalse(ipadPortrait.useTwoPaneWorkspace)
        assertTrue(ipadPortrait.useTwoPaneProfile)
        assertEquals(560.dp, ipadPortrait.dockMaxWidth)
        assertEquals(60.dp, ipadPortrait.dockItemHeight)

        val desktopLandscape = BandPilotWindowSpec(widthDp = 1280.dp, heightDp = 800.dp, tier = BandPilotWidthTier.EXPANDED)
        assertEquals(4, desktopLandscape.criteriaColumns)
        assertEquals(4, desktopLandscape.rewardColumns)
        assertEquals(2, desktopLandscape.historyColumns)
        assertTrue(desktopLandscape.useTwoPaneWorkspace)
        assertTrue(desktopLandscape.useTwoPaneProfile)
        assertEquals(640.dp, desktopLandscape.dockMaxWidth)
        assertEquals(64.dp, desktopLandscape.dockItemHeight)
    }
}
