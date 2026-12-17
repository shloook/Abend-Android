package com.bandpilot.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val BandPilotTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 56.sp,
        lineHeight = 60.sp,
        letterSpacing = (-2.0).sp,
        fontFeatureSettings = "tnum"
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 46.sp,
        letterSpacing = (-1.2).sp,
        fontFeatureSettings = "tnum"
    ),
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 28.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 25.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 22.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum"
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.4.sp,
        fontFeatureSettings = "tnum"
    )
)

fun TextStyle.withTabularNums(): TextStyle = copy(fontFeatureSettings = "tnum")

fun adaptiveBandPilotTypography(tier: BandPilotWidthTier): Typography {
    if (tier == BandPilotWidthTier.COMPACT) return BandPilotTypography
    val factor = if (tier == BandPilotWidthTier.EXPANDED) 1.24f else 1.15f
    fun TextStyle.scaled(): TextStyle = copy(
        fontSize = (fontSize.value * factor).sp,
        lineHeight = (lineHeight.value * factor).sp
    )
    return BandPilotTypography.copy(
        displayLarge = BandPilotTypography.displayLarge.scaled(),
        displayMedium = BandPilotTypography.displayMedium.scaled(),
        displaySmall = BandPilotTypography.displaySmall.scaled(),
        headlineMedium = BandPilotTypography.headlineMedium.scaled(),
        headlineSmall = BandPilotTypography.headlineSmall.scaled(),
        titleLarge = BandPilotTypography.titleLarge.scaled(),
        titleMedium = BandPilotTypography.titleMedium.scaled(),
        titleSmall = BandPilotTypography.titleSmall.scaled(),
        bodyLarge = BandPilotTypography.bodyLarge.scaled(),
        bodyMedium = BandPilotTypography.bodyMedium.scaled(),
        bodySmall = BandPilotTypography.bodySmall.scaled(),
        labelLarge = BandPilotTypography.labelLarge.scaled(),
        labelMedium = BandPilotTypography.labelMedium.scaled(),
        labelSmall = BandPilotTypography.labelSmall.scaled()
    )
}
