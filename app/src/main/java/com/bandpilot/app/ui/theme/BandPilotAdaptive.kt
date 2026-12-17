package com.bandpilot.app.ui.theme

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class BandPilotWidthTier {
    COMPACT,
    MEDIUM,
    EXPANDED
}

/**
 * Window-driven adaptive layout metrics for phones, 4:3 iPads/tablets,
 * landscape Android tablets, foldables, and desktop/PC windows.
 */
@Immutable
data class BandPilotWindowSpec(
    val widthDp: Dp = 412.dp,
    val heightDp: Dp = 915.dp,
    val tier: BandPilotWidthTier = BandPilotWidthTier.COMPACT
) {
    val isCompact: Boolean get() = tier == BandPilotWidthTier.COMPACT
    val isTabletOrDesktop: Boolean get() = tier != BandPilotWidthTier.COMPACT
    val useTwoPaneWorkspace: Boolean get() = tier == BandPilotWidthTier.EXPANDED && heightDp >= 480.dp
    val useTwoPaneProfile: Boolean get() = widthDp >= 720.dp && heightDp >= 480.dp

    val horizontalPadding: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 18.dp
            BandPilotWidthTier.MEDIUM -> 24.dp
            BandPilotWidthTier.EXPANDED -> 36.dp
        }

    val sectionSpacing: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 14.dp
            BandPilotWidthTier.MEDIUM -> 18.dp
            BandPilotWidthTier.EXPANDED -> 22.dp
        }

    val gridGap: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 12.dp
            BandPilotWidthTier.MEDIUM -> 16.dp
            BandPilotWidthTier.EXPANDED -> 20.dp
        }

    val maxContentWidth: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> Dp.Unspecified
            BandPilotWidthTier.MEDIUM -> 820.dp
            BandPilotWidthTier.EXPANDED -> 1260.dp
        }

    val maxReaderWidth: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> Dp.Unspecified
            BandPilotWidthTier.MEDIUM -> 740.dp
            BandPilotWidthTier.EXPANDED -> 1120.dp
        }

    // Floating dock sizing (larger horizontally & vertically for iPad/Android Pad)
    val dockMaxWidth: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> Dp.Unspecified
            BandPilotWidthTier.MEDIUM -> 560.dp
            BandPilotWidthTier.EXPANDED -> 640.dp
        }

    val dockItemHeight: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 52.dp
            BandPilotWidthTier.MEDIUM -> 60.dp
            BandPilotWidthTier.EXPANDED -> 64.dp
        }

    val dockInnerPadding: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 4.dp
            BandPilotWidthTier.MEDIUM -> 5.dp
            BandPilotWidthTier.EXPANDED -> 5.dp
        }

    val dockOuterRadius: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 34.dp
            BandPilotWidthTier.MEDIUM -> 38.dp
            BandPilotWidthTier.EXPANDED -> 42.dp
        }

    val dockThumbRadius: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 30.dp
            BandPilotWidthTier.MEDIUM -> 34.dp
            BandPilotWidthTier.EXPANDED -> 36.dp
        }

    val dockOuterVerticalPadding: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 10.dp
            BandPilotWidthTier.MEDIUM -> 14.dp
            BandPilotWidthTier.EXPANDED -> 16.dp
        }

    val dockIconSize: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 26.dp
            BandPilotWidthTier.MEDIUM -> 30.dp
            BandPilotWidthTier.EXPANDED -> 32.dp
        }

    val dockAvatarSize: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 28.dp
            BandPilotWidthTier.MEDIUM -> 34.dp
            BandPilotWidthTier.EXPANDED -> 38.dp
        }

    val dockInitialBadgeSize: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 25.dp
            BandPilotWidthTier.MEDIUM -> 30.dp
            BandPilotWidthTier.EXPANDED -> 33.dp
        }

    val dockInitialFontSize: TextUnit
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 13.sp
            BandPilotWidthTier.MEDIUM -> 16.sp
            BandPilotWidthTier.EXPANDED -> 17.sp
        }

    val dialogMaxWidth: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> Dp.Unspecified
            BandPilotWidthTier.MEDIUM -> 460.dp
            BandPilotWidthTier.EXPANDED -> 490.dp
        }

    val pageTitleFontSize: TextUnit
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 31.sp
            BandPilotWidthTier.MEDIUM -> 38.sp
            BandPilotWidthTier.EXPANDED -> 42.sp
        }

    val pageTitleLineHeight: TextUnit
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 36.sp
            BandPilotWidthTier.MEDIUM -> 44.sp
            BandPilotWidthTier.EXPANDED -> 48.sp
        }

    val criteriaColumns: Int
        get() = if (tier == BandPilotWidthTier.COMPACT) 2 else 4

    val rewardColumns: Int
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 2
            BandPilotWidthTier.MEDIUM -> 3
            BandPilotWidthTier.EXPANDED -> 4
        }

    val historyColumns: Int
        get() = if (tier == BandPilotWidthTier.COMPACT) 1 else 2

    val activityRingSize: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 126.dp
            BandPilotWidthTier.MEDIUM -> 172.dp
            BandPilotWidthTier.EXPANDED -> if (widthDp >= 1100.dp) 220.dp else 192.dp
        }

    val activityOuterStroke: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 18.dp
            BandPilotWidthTier.MEDIUM -> 23.dp
            BandPilotWidthTier.EXPANDED -> if (widthDp >= 1100.dp) 27.dp else 24.dp
        }

    val activityInnerStroke: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 10.dp
            BandPilotWidthTier.MEDIUM -> 13.dp
            BandPilotWidthTier.EXPANDED -> if (widthDp >= 1100.dp) 15.dp else 14.dp
        }

    val heroBandRingSize: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 156.dp
            BandPilotWidthTier.MEDIUM -> 188.dp
            BandPilotWidthTier.EXPANDED -> 210.dp
        }

    val criterionRingSize: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 72.dp
            BandPilotWidthTier.MEDIUM -> 92.dp
            BandPilotWidthTier.EXPANDED -> 104.dp
        }

    val criterionStroke: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 7.5.dp
            BandPilotWidthTier.MEDIUM -> 9.dp
            BandPilotWidthTier.EXPANDED -> 10.dp
        }

    val rewardMedalSize: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 88.dp
            BandPilotWidthTier.MEDIUM -> 106.dp
            BandPilotWidthTier.EXPANDED -> 120.dp
        }

    val bentoMedalSize: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 108.dp
            BandPilotWidthTier.MEDIUM -> 128.dp
            BandPilotWidthTier.EXPANDED -> 142.dp
        }

    val bentoCardHeight: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 214.dp
            BandPilotWidthTier.MEDIUM -> 238.dp
            BandPilotWidthTier.EXPANDED -> 254.dp
        }

    val dashboardCardPaddingHorizontal: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 18.dp
            BandPilotWidthTier.MEDIUM -> 22.dp
            BandPilotWidthTier.EXPANDED -> 24.dp
        }

    val dashboardCardPaddingVertical: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 20.dp
            BandPilotWidthTier.MEDIUM -> 24.dp
            BandPilotWidthTier.EXPANDED -> 24.dp
        }

    val sparkChartHeight: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 48.dp
            BandPilotWidthTier.MEDIUM -> 58.dp
            BandPilotWidthTier.EXPANDED -> 64.dp
        }

    val chevronBadgeSize: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 24.dp
            BandPilotWidthTier.MEDIUM -> 30.dp
            BandPilotWidthTier.EXPANDED -> 32.dp
        }

    val chevronIconSize: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 16.dp
            BandPilotWidthTier.MEDIUM -> 20.dp
            BandPilotWidthTier.EXPANDED -> 22.dp
        }

    val backButtonSize: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 36.dp
            BandPilotWidthTier.MEDIUM -> 44.dp
            BandPilotWidthTier.EXPANDED -> 46.dp
        }

    val backIconSize: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 22.dp
            BandPilotWidthTier.MEDIUM -> 26.dp
            BandPilotWidthTier.EXPANDED -> 28.dp
        }

    val segmentedTabHeight: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 48.dp
            BandPilotWidthTier.MEDIUM -> 54.dp
            BandPilotWidthTier.EXPANDED -> 58.dp
        }

    val audioVisualizerHeight: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 48.dp
            BandPilotWidthTier.MEDIUM -> 58.dp
            BandPilotWidthTier.EXPANDED -> 64.dp
        }

    val profileAvatarSize: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 58.dp
            BandPilotWidthTier.MEDIUM -> 72.dp
            BandPilotWidthTier.EXPANDED -> 78.dp
        }

    val profileIconBadgeSize: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 34.dp
            BandPilotWidthTier.MEDIUM -> 42.dp
            BandPilotWidthTier.EXPANDED -> 44.dp
        }

    val profileRowIconSize: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 18.dp
            BandPilotWidthTier.MEDIUM -> 22.dp
            BandPilotWidthTier.EXPANDED -> 24.dp
        }

    val actionButtonHeight: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 44.dp
            BandPilotWidthTier.MEDIUM -> 50.dp
            BandPilotWidthTier.EXPANDED -> 52.dp
        }

    val miniRingSize: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 48.dp
            BandPilotWidthTier.MEDIUM -> 54.dp
            BandPilotWidthTier.EXPANDED -> 58.dp
        }

    val bottomDockClearance: Dp
        get() = when (tier) {
            BandPilotWidthTier.COMPACT -> 104.dp
            BandPilotWidthTier.MEDIUM -> 126.dp
            BandPilotWidthTier.EXPANDED -> 136.dp
        }
}

val LocalBandPilotWindowSpec = staticCompositionLocalOf { BandPilotWindowSpec() }

val MaterialTheme.windowSpec: BandPilotWindowSpec
    @Composable
    @ReadOnlyComposable
    get() = LocalBandPilotWindowSpec.current

@Composable
fun rememberBandPilotWindowSpec(): BandPilotWindowSpec {
    val windowInfo = LocalWindowInfo.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current

    val containerSize = windowInfo.containerSize
    val widthDp = if (containerSize.width > 0) {
        with(density) { containerSize.width.toDp() }
    } else {
        configuration.screenWidthDp.dp
    }
    val heightDp = if (containerSize.height > 0) {
        with(density) { containerSize.height.toDp() }
    } else {
        configuration.screenHeightDp.dp
    }

    val tier = when {
        widthDp >= 840.dp -> BandPilotWidthTier.EXPANDED
        widthDp >= 600.dp -> BandPilotWidthTier.MEDIUM
        else -> BandPilotWidthTier.COMPACT
    }

    return remember(widthDp, heightDp, tier) {
        BandPilotWindowSpec(
            widthDp = widthDp,
            heightDp = heightDp,
            tier = tier
        )
    }
}

fun Modifier.adaptiveWidth(maxWidth: Dp): Modifier = if (maxWidth != Dp.Unspecified) {
    this.widthIn(max = maxWidth).fillMaxWidth()
} else {
    this.fillMaxWidth()
}
