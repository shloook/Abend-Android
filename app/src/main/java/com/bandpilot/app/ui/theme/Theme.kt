package com.bandpilot.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.bandpilot.app.audio.LocalSoundFeedback
import com.bandpilot.app.audio.NoOpSoundFeedback
import com.bandpilot.app.audio.SoundFeedback

private val DarkColorScheme = darkColorScheme(
    primary = FitnessLimeDark,
    onPrimary = Color.Black,
    primaryContainer = FitnessLimeDark.copy(alpha = 0.14f),
    onPrimaryContainer = FitnessDockLimeDark,
    secondary = Sky400,
    onSecondary = Color.Black,
    secondaryContainer = DarkSurfaceElevated,
    onSecondaryContainer = DarkTextPrimary,
    tertiary = EmeraldDark,
    onTertiary = Color.Black,
    tertiaryContainer = EmeraldDark.copy(alpha = 0.14f),
    onTertiaryContainer = EmeraldDark,
    background = DarkBg,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = DarkBg,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceElevated,
    surfaceContainerHighest = DarkSurfaceElevated,
    outline = DarkBorder,
    outlineVariant = DarkBorder,
    error = RoseDark,
    onError = Color.White,
    errorContainer = RoseDark.copy(alpha = 0.16f),
    onErrorContainer = RoseDark
)

private val LightColorScheme = lightColorScheme(
    primary = FitnessGreenLight,
    onPrimary = Color.White,
    primaryContainer = FitnessGreenLight.copy(alpha = 0.12f),
    onPrimaryContainer = FitnessGreenLight,
    secondary = Sky600,
    onSecondary = Color.White,
    secondaryContainer = LightSurfaceElevated,
    onSecondaryContainer = LightTextPrimary,
    tertiary = EmeraldLight,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldLight.copy(alpha = 0.12f),
    onTertiaryContainer = EmeraldLight,
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = LightBg,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurfaceElevated,
    surfaceContainerHighest = LightSurfaceElevated,
    outline = LightBorder,
    outlineVariant = LightBorder,
    error = RoseLight,
    onError = Color.White,
    errorContainer = RoseLight.copy(alpha = 0.12f),
    onErrorContainer = RoseLight
)

@Immutable
data class IeltsExtendedColors(
    val borderSubtle: Color,
    val textMuted: Color,
    val aiGlow: Color,
    val bandHigh: Color,
    val bandMid: Color,
    val bandLow: Color,
    val highlightVocabBg: Color,
    val highlightCohesionBg: Color,
    val highlightGrammarBg: Color,
    val highlightAiRewriteBg: Color,
    val activityPink: Color = bandLow,
    val dockActiveLime: Color = bandHigh,
    val fogCard: Color = DarkFogCard,
    val fogMistTop: Color = DarkFogMistTop,
    val fogMistBottom: Color = DarkFogMistBottom,
    val awardGoldBright: Color = AwardGoldBright,
    val awardGold: Color = AwardGold,
    val awardGoldDeep: Color = AwardGoldDeep,
    val awardSilverBright: Color = AwardSilverBright,
    val awardSilver: Color = AwardSilver,
    val awardSilverDeep: Color = AwardSilverDeep,
    val awardBronzeBright: Color = AwardBronzeBright,
    val awardBronze: Color = AwardBronze,
    val awardBronzeDeep: Color = AwardBronzeDeep,
    val awardLockedBezel: Color = AwardLockedBezel,
    val awardLockedBody: Color = AwardLockedBody,
    val awardLockedWell: Color = AwardLockedWell,
    val authCardSurface: Color = AuthCardDark,
    val authTrackSurface: Color = AuthTrackDark,
    val authThumbSurface: Color = AuthThumbDark,
    val tactileButtonSurface: Color = TactileButtonDark,
    val tactileButtonContent: Color = FitnessDockLimeDark,
    val secondaryButtonSurface: Color = TactileButtonDark,
    val secondaryButtonContent: Color = DarkTextPrimary,
    val progressTrackSurface: Color = DarkBg,
    val switchCheckedTrack: Color = SwitchTrackDark,
    val switchCheckedThumb: Color = EmeraldDark,
    val switchUncheckedTrack: Color = DarkSurfaceElevated,
    val switchUncheckedThumb: Color = DarkTextSecondary,
    val neutralIconBox: Color = NeutralIconBoxDark,
    val accentWellSurface: Color = DarkBg,
    val authAccent: Color = FitnessLimeDark
)

private val DarkIeltsColors = IeltsExtendedColors(
    borderSubtle = DarkBorder,
    textMuted = DarkTextMuted,
    aiGlow = Sky400,
    bandHigh = EmeraldDark,
    bandMid = AmberDark,
    bandLow = RoseDark,
    highlightVocabBg = EmeraldDark.copy(alpha = 0.14f),
    highlightCohesionBg = AmberDark.copy(alpha = 0.14f),
    highlightGrammarBg = RoseDark.copy(alpha = 0.16f),
    highlightAiRewriteBg = FitnessLimeDark.copy(alpha = 0.14f),
    activityPink = FitnessCrimsonDark,
    dockActiveLime = FitnessDockLimeDark,
    fogCard = DarkFogCard,
    fogMistTop = DarkFogMistTop,
    fogMistBottom = DarkFogMistBottom,
    authCardSurface = AuthCardDark,
    authTrackSurface = AuthTrackDark,
    authThumbSurface = AuthThumbDark,
    tactileButtonSurface = TactileButtonDark,
    tactileButtonContent = FitnessDockLimeDark,
    secondaryButtonSurface = TactileButtonDark,
    secondaryButtonContent = DarkTextPrimary,
    progressTrackSurface = DarkBg,
    switchCheckedTrack = SwitchTrackDark,
    switchCheckedThumb = EmeraldDark,
    switchUncheckedTrack = DarkSurfaceElevated,
    switchUncheckedThumb = DarkTextSecondary,
    neutralIconBox = NeutralIconBoxDark,
    accentWellSurface = DarkBg,
    authAccent = FitnessLimeDark
)

private val LightIeltsColors = IeltsExtendedColors(
    borderSubtle = LightBorder,
    textMuted = LightTextMuted,
    aiGlow = Sky600,
    bandHigh = EmeraldLight,
    bandMid = AmberLight,
    bandLow = RoseLight,
    highlightVocabBg = EmeraldLight.copy(alpha = 0.12f),
    highlightCohesionBg = AmberLight.copy(alpha = 0.12f),
    highlightGrammarBg = RoseLight.copy(alpha = 0.12f),
    highlightAiRewriteBg = FitnessGreenLight.copy(alpha = 0.12f),
    activityPink = FitnessCrimsonLight,
    dockActiveLime = FitnessGreenLight,
    fogCard = LightFogCard,
    fogMistTop = LightFogMistTop,
    fogMistBottom = LightFogMistBottom,
    authCardSurface = AuthCardLight,
    authTrackSurface = AuthTrackLight,
    authThumbSurface = AuthThumbLight,
    tactileButtonSurface = TactileButtonLight,
    tactileButtonContent = Color.White,
    secondaryButtonSurface = LightSurfaceElevated,
    secondaryButtonContent = LightTextPrimary,
    progressTrackSurface = LightSurfaceElevated,
    switchCheckedTrack = SwitchTrackLight,
    switchCheckedThumb = Color.White,
    switchUncheckedTrack = LightBorder,
    switchUncheckedThumb = Color.White,
    neutralIconBox = NeutralIconBoxLight,
    accentWellSurface = EmeraldLight.copy(alpha = 0.14f),
    authAccent = EmeraldLight
)

val LocalIeltsColors = staticCompositionLocalOf { DarkIeltsColors }

val MaterialTheme.ieltsColors: IeltsExtendedColors
    @Composable
    @ReadOnlyComposable
    get() = LocalIeltsColors.current

fun bandScoreColor(score: Double, colors: IeltsExtendedColors): Color = when {
    score >= 7.5 -> colors.bandHigh
    score >= 6.0 -> colors.bandMid
    else -> colors.bandLow
}

@Composable
@ReadOnlyComposable
fun bandScoreColor(score: Double): Color = bandScoreColor(score, MaterialTheme.ieltsColors)

@Composable
fun BandPilotTheme(
    darkTheme: Boolean = true,
    soundFeedback: SoundFeedback = NoOpSoundFeedback,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkIeltsColors else LightIeltsColors
    val windowSpec = rememberBandPilotWindowSpec()
    val typography = remember(windowSpec.tier) { adaptiveBandPilotTypography(windowSpec.tier) }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    val overscrollFactory = rememberSnappyBounceOverscrollFactory()

    CompositionLocalProvider(
        LocalIeltsColors provides extendedColors,
        LocalBandPilotWindowSpec provides windowSpec,
        LocalSoundFeedback provides soundFeedback,
        LocalOverscrollFactory provides overscrollFactory
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = BandPilotShapes,
            content = content
        )
    }
}
