package com.bandpilot.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.bandpilot.app.audio.LocalSoundFeedback
import com.bandpilot.app.data.remote.BandScoreMath
import com.bandpilot.app.data.rewards.DigitalReward
import com.bandpilot.app.data.rewards.RewardCategory
import com.bandpilot.app.data.rewards.RewardVisualStyle
import com.bandpilot.app.data.rewards.StreakSummary
import com.bandpilot.app.ui.theme.bandScoreColor
import com.bandpilot.app.ui.theme.ieltsColors
import com.bandpilot.app.ui.theme.windowSpec
import com.bandpilot.app.ui.theme.withTabularNums
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun BentoChevronBadge(modifier: Modifier = Modifier) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val windowSpec = MaterialTheme.windowSpec
    Box(
        modifier = modifier
            .size(windowSpec.chevronBadgeSize)
            .clip(CircleShape)
            .background(
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.85f else 0.95f)
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(windowSpec.chevronIconSize)
        )
    }
}

@Composable
fun ActivityBandRingCard(
    estimatedBand: Double?,
    streak: StreakSummary,
    totalMocks: Int,
    targetBand: Double? = null,
    onClick: (() -> Unit)? = null,
    ringSize: Dp = MaterialTheme.windowSpec.activityRingSize,
    modifier: Modifier = Modifier
) {
    val ieltsColors = MaterialTheme.ieltsColors
    val windowSpec = MaterialTheme.windowSpec
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val ringColor = ieltsColors.activityPink
    val secondaryRingColor = ieltsColors.bandHigh
    val effectiveTargetBand = (targetBand ?: 7.5).coerceIn(5.0, 9.0)
    val formattedTarget = BandScoreMath.formatBand(effectiveTargetBand)
    val resolvedTargetBand = estimatedBand?.let {
        (it / 9.0).toFloat().coerceIn(0.08f, 1f)
    } ?: 0f
    val streakSweep = (streak.currentStreakDays / 3f).coerceIn(0f, 1f)

    var didAnimateRings by rememberSaveable { mutableStateOf(false) }
    val animatedBand = remember { Animatable(if (didAnimateRings) resolvedTargetBand else 0f) }
    val animatedStreak = remember { Animatable(if (didAnimateRings) streakSweep else 0f) }
    LaunchedEffect(resolvedTargetBand, streakSweep) {
        if (!didAnimateRings || abs(animatedBand.value - resolvedTargetBand) > 0.002f) {
            animatedBand.animateTo(
                targetValue = resolvedTargetBand,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        if (!didAnimateRings || abs(animatedStreak.value - streakSweep) > 0.002f) {
            animatedStreak.animateTo(
                targetValue = streakSweep,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        didAnimateRings = true
    }

    val interactionSource = remember { MutableInteractionSource() }
    val useHeroTwoPane = windowSpec.useTwoPaneWorkspace
    val cardModifier = modifier
        .fillMaxWidth()
        .testTag("estimated_band_card")
        .let { base ->
            if (onClick != null) {
                base
                    .pressableScale(interactionSource)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
            } else {
                base
            }
        }

    val outerStrokeDp = windowSpec.activityOuterStroke
    val innerStrokeDp = windowSpec.activityInnerStroke

    val ringGraphic: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .size(ringSize)
                .semantics {
                    contentDescription = if (estimatedBand != null) {
                        "Estimated Band score ${BandScoreMath.formatBand(estimatedBand)}"
                    } else {
                        "Target Band goal $formattedTarget"
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Spacer(
                modifier = Modifier
                    .size(ringSize)
                    .drawWithCache {
                        val outerStroke = outerStrokeDp.toPx()
                        val outerInset = outerStroke / 2f
                        val outerSize = Size(size.width - outerStroke, size.height - outerStroke)
                        val outerTrackColor = ringColor.copy(alpha = if (isDark) 0.16f else 0.14f)
                        val arrowColor = if (isDark) Color.Black.copy(alpha = 0.72f) else Color.White
                        val arrowStroke = if (ringSize >= 190.dp) 2.2.dp.toPx() else 1.8.dp.toPx()
                        val arrowExtent = outerStroke * 0.22f
                        val tipRadius = (size.width - outerStroke) / 2f

                        val innerGap = if (ringSize >= 170.dp) 6.dp.toPx() else 5.dp.toPx()
                        val innerStroke = innerStrokeDp.toPx()
                        val innerInset = outerStroke + innerGap + innerStroke / 2f
                        val innerSpan = size.width - innerInset * 2f
                        val innerSize = Size(innerSpan, innerSpan)
                        val innerTrackColor = secondaryRingColor.copy(alpha = if (isDark) 0.14f else 0.12f)

                        onDrawBehind {
                            drawArc(
                                color = outerTrackColor,
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(outerInset, outerInset),
                                size = outerSize,
                                style = Stroke(width = outerStroke, cap = StrokeCap.Round)
                            )

                            val outerSweep = 360f * animatedBand.value
                            if (outerSweep > 1f) {
                                drawArc(
                                    color = ringColor,
                                    startAngle = -90f,
                                    sweepAngle = outerSweep,
                                    useCenter = false,
                                    topLeft = Offset(outerInset, outerInset),
                                    size = outerSize,
                                    style = Stroke(width = outerStroke, cap = StrokeCap.Round)
                                )

                                val tipRad = (-90f + outerSweep) * (PI / 180.0)
                                val tipX = (size.width / 2f) + (tipRadius * cos(tipRad)).toFloat()
                                val tipY = (size.height / 2f) + (tipRadius * sin(tipRad)).toFloat()

                                drawCircle(
                                    color = ringColor,
                                    radius = outerStroke * 0.44f,
                                    center = Offset(tipX, tipY)
                                )
                                drawLine(
                                    color = arrowColor,
                                    start = Offset(tipX - arrowExtent, tipY),
                                    end = Offset(tipX + arrowExtent, tipY),
                                    strokeWidth = arrowStroke,
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = arrowColor,
                                    start = Offset(tipX + arrowExtent * 0.2f, tipY - arrowExtent * 0.75f),
                                    end = Offset(tipX + arrowExtent, tipY),
                                    strokeWidth = arrowStroke,
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = arrowColor,
                                    start = Offset(tipX + arrowExtent * 0.2f, tipY + arrowExtent * 0.75f),
                                    end = Offset(tipX + arrowExtent, tipY),
                                    strokeWidth = arrowStroke,
                                    cap = StrokeCap.Round
                                )
                            }

                            if (innerSpan > 20f) {
                                drawArc(
                                    color = innerTrackColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = Offset(innerInset, innerInset),
                                    size = innerSize,
                                    style = Stroke(width = innerStroke, cap = StrokeCap.Round)
                                )
                                val streakArc = 360f * animatedStreak.value
                                if (streakArc > 1f) {
                                    drawArc(
                                        color = secondaryRingColor,
                                        startAngle = -90f,
                                        sweepAngle = streakArc,
                                        useCenter = false,
                                        topLeft = Offset(innerInset, innerInset),
                                        size = innerSize,
                                        style = Stroke(width = innerStroke, cap = StrokeCap.Round)
                                    )
                                }
                            }
                        }
                    }
            )

            val bandTextStyle = when {
                ringSize >= 190.dp -> MaterialTheme.typography.displaySmall
                ringSize >= 158.dp -> MaterialTheme.typography.headlineMedium
                ringSize >= 136.dp -> MaterialTheme.typography.headlineSmall
                else -> MaterialTheme.typography.titleLarge
            }
            Text(
                text = estimatedBand?.let { BandScoreMath.formatBand(it) } ?: "—",
                style = bandTextStyle.withTabularNums(),
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }

    val primaryBandLabel = if (estimatedBand != null) "Estimated Band" else "Target Band"
    val primaryBandValue = if (estimatedBand != null) {
        "${BandScoreMath.formatBand(estimatedBand)}/$formattedTarget GOAL"
    } else {
        "$formattedTarget/9.0 GOAL"
    }
    val streakValueText = "${streak.currentStreakDays}/3 DAYS"
    val goalBandText = "$formattedTarget BAND"
    val bestStreakText = "${streak.longestStreakDays} DAY${if (streak.longestStreakDays == 1) "" else "S"}"

    LiquidGlassCard(
        modifier = cardModifier,
        fillContentHeight = useHeroTwoPane
    ) {
        Column(
            modifier = if (useHeroTwoPane) {
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 22.dp)
            } else {
                Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = windowSpec.dashboardCardPaddingHorizontal,
                        vertical = windowSpec.dashboardCardPaddingVertical
                    )
            },
            verticalArrangement = if (useHeroTwoPane) {
                Arrangement.SpaceBetween
            } else {
                Arrangement.spacedBy(if (windowSpec.isCompact) 14.dp else 18.dp)
            }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Band Activity Ring",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (totalMocks == 0) {
                        "No Sessions"
                    } else {
                        "$totalMocks Session${if (totalMocks == 1) "" else "s"}"
                    },
                    style = MaterialTheme.typography.labelMedium.withTabularNums(),
                    color = ieltsColors.textMuted
                )
            }

            if (useHeroTwoPane) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    ringGraphic()
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    ActivityMetricBlock(
                        label = primaryBandLabel,
                        value = primaryBandValue,
                        valueColor = ringColor,
                        alignment = Alignment.Start,
                        valueTestTag = "activity_band_goal_value"
                    )
                    ActivityMetricBlock(
                        label = "Fixed Streak",
                        value = streakValueText,
                        valueColor = secondaryRingColor,
                        alignment = Alignment.CenterHorizontally
                    )
                    ActivityMetricBlock(
                        label = "Target Goal",
                        value = goalBandText,
                        valueColor = MaterialTheme.colorScheme.primary,
                        alignment = Alignment.End
                    )
                }
            } else if (windowSpec.isTabletOrDesktop) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    ringGraphic()

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ActivityMetricBlock(
                            label = primaryBandLabel,
                            value = primaryBandValue,
                            valueColor = ringColor,
                            valueStyle = MaterialTheme.typography.titleLarge,
                            valueTestTag = "activity_band_goal_value"
                        )
                        ActivityMetricBlock(
                            label = "Fixed Streak",
                            value = streakValueText,
                            valueColor = secondaryRingColor
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(84.dp)
                            .background(ieltsColors.borderSubtle)
                    )

                    Column(
                        modifier = Modifier.weight(0.9f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ActivityMetricBlock(
                            label = "Target Goal",
                            value = goalBandText,
                            valueColor = MaterialTheme.colorScheme.primary,
                            valueStyle = MaterialTheme.typography.titleLarge
                        )
                        ActivityMetricBlock(
                            label = "Best Streak",
                            value = bestStreakText,
                            valueColor = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    ringGraphic()

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ActivityMetricBlock(
                            label = primaryBandLabel,
                            value = primaryBandValue,
                            valueColor = ringColor,
                            valueStyle = MaterialTheme.typography.titleLarge,
                            valueTestTag = "activity_band_goal_value"
                        )
                        ActivityMetricBlock(
                            label = "Fixed Streak",
                            value = streakValueText,
                            valueColor = secondaryRingColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityMetricBlock(
    label: String,
    value: String,
    valueColor: Color,
    alignment: Alignment.Horizontal = Alignment.Start,
    valueStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.titleMedium,
    valueTestTag: String? = null
) {
    Column(
        horizontalAlignment = alignment,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Text(
            text = value,
            style = valueStyle.withTabularNums(),
            fontWeight = FontWeight.ExtraBold,
            color = valueColor,
            maxLines = 1,
            modifier = if (valueTestTag != null) Modifier.testTag(valueTestTag) else Modifier
        )
    }
}

@Composable
fun MiniBarSparkCard(
    title: String,
    eyebrow: String,
    heroValue: String,
    heroUnit: String,
    badgeLabel: String,
    badgeAvailable: Boolean,
    accentColor: Color,
    barHeights: List<Float>,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val ieltsColors = MaterialTheme.ieltsColors
    val interactionSource = remember { MutableInteractionSource() }
    val slotColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    val bars = remember(barHeights) {
        val padded = MutableList(8) { 0f }
        barHeights.takeLast(8).forEachIndexed { idx, value ->
            val targetIdx = (8 - barHeights.size.coerceAtMost(8)) + idx
            padded[targetIdx] = value.coerceIn(0f, 1f)
        }
        padded
    }

    LiquidGlassCard(
        modifier = modifier
            .pressableScale(interactionSource)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .testTag(testTag)
    ) {
        val windowSpec = MaterialTheme.windowSpec
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = windowSpec.dashboardCardPaddingHorizontal,
                    vertical = windowSpec.dashboardCardPaddingVertical
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                BentoChevronBadge()
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = eyebrow,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    color = if (badgeAvailable) ieltsColors.highlightVocabBg else ieltsColors.highlightCohesionBg,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (badgeAvailable) ieltsColors.bandHigh else ieltsColors.bandMid,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = heroValue,
                    style = MaterialTheme.typography.headlineMedium.withTabularNums(),
                    fontWeight = FontWeight.ExtraBold,
                    color = accentColor,
                    maxLines = 1
                )
                if (heroUnit.isNotEmpty()) {
                    Text(
                        text = heroUnit,
                        style = MaterialTheme.typography.labelLarge.withTabularNums(),
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val chartHeight = MaterialTheme.windowSpec.sparkChartHeight
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeight)
                ) {
                    val count = bars.size
                    val trackWidth = 3.dp.toPx()
                    val step = size.width / count
                    for (i in 0 until count) {
                        val centerX = i * step + step / 2f
                        drawLine(
                            color = slotColor,
                            start = Offset(centerX, 0f),
                            end = Offset(centerX, size.height),
                            strokeWidth = 1.dp.toPx()
                        )
                        val fraction = bars[i]
                        if (fraction > 0.02f) {
                            val barH = (size.height * fraction).coerceAtLeast(8.dp.toPx())
                            drawRoundRect(
                                color = accentColor,
                                topLeft = Offset(centerX - trackWidth / 2f, size.height - barH),
                                size = Size(trackWidth, barH),
                                cornerRadius = CornerRadius(trackWidth / 2f, trackWidth / 2f)
                            )
                        } else if (i == count - 1) {
                            drawCircle(
                                color = accentColor.copy(alpha = 0.45f),
                                radius = 2.5.dp.toPx(),
                                center = Offset(centerX, size.height - 3.dp.toPx())
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "S1",
                        style = MaterialTheme.typography.labelSmall,
                        color = ieltsColors.textMuted
                    )
                    Text(
                        text = "S4",
                        style = MaterialTheme.typography.labelSmall,
                        color = ieltsColors.textMuted
                    )
                    Text(
                        text = "NOW",
                        style = MaterialTheme.typography.labelSmall,
                        color = ieltsColors.textMuted
                    )
                }
            }
        }
    }
}

@Composable
fun SessionsBentoCard(
    totalMocks: Int,
    latestDurationSec: Int,
    latestLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ieltsColors = MaterialTheme.ieltsColors
    val windowSpec = MaterialTheme.windowSpec
    val badgeSize = if (windowSpec.isCompact) 38.dp else 46.dp
    val iconSize = if (windowSpec.isCompact) 18.dp else 22.dp
    val interactionSource = remember { MutableInteractionSource() }

    LiquidGlassCard(
        modifier = modifier
            .pressableScale(interactionSource)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .testTag("sessions_bento_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = windowSpec.bentoCardHeight)
                .padding(
                    horizontal = windowSpec.dashboardCardPaddingHorizontal,
                    vertical = windowSpec.dashboardCardPaddingVertical
                ),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Sessions",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                BentoChevronBadge()
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(badgeSize)
                        .clip(CircleShape)
                        .background(ieltsColors.highlightVocabBg),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(iconSize)) {
                        val stroke = 2.2.dp.toPx()
                        val midY = size.height / 2f
                        drawLine(
                            color = ieltsColors.bandHigh,
                            start = Offset(2.dp.toPx(), midY),
                            end = Offset(size.width - 3.dp.toPx(), midY),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = ieltsColors.bandHigh,
                            start = Offset(size.width * 0.45f, midY - 4.dp.toPx()),
                            end = Offset(size.width - 3.dp.toPx(), midY),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = ieltsColors.bandHigh,
                            start = Offset(size.width * 0.45f, midY + 4.dp.toPx()),
                            end = Offset(size.width - 3.dp.toPx(), midY),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round
                        )
                    }
                }
                Text(
                    text = if (totalMocks == 0) "First Mock" else "$totalMocks Graded",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = BandScoreMath.formatTimerSeconds(latestDurationSec),
                    style = MaterialTheme.typography.headlineMedium.withTabularNums(),
                    fontWeight = FontWeight.ExtraBold,
                    color = ieltsColors.bandHigh,
                    maxLines = 1
                )
            }

            Text(
                text = latestLabel,
                style = MaterialTheme.typography.labelSmall,
                color = ieltsColors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AwardsBentoCard(
    featuredReward: DigitalReward?,
    unlockedCount: Int,
    totalCount: Int,
    onClick: () -> Unit,
    medalSize: Dp = MaterialTheme.windowSpec.bentoMedalSize,
    modifier: Modifier = Modifier
) {
    val ieltsColors = MaterialTheme.ieltsColors
    val windowSpec = MaterialTheme.windowSpec
    val interactionSource = remember { MutableInteractionSource() }

    LiquidGlassCard(
        modifier = modifier
            .pressableScale(interactionSource)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .testTag("awards_bento_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = windowSpec.bentoCardHeight)
                .padding(
                    horizontal = windowSpec.dashboardCardPaddingHorizontal,
                    vertical = if (windowSpec.isCompact) 18.dp else 22.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Awards",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                BentoChevronBadge()
            }

            if (featuredReward != null) {
                DigitalAwardMedal(
                    reward = featuredReward,
                    size = medalSize
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = featuredReward.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$unlockedCount of $totalCount earned",
                        style = MaterialTheme.typography.labelSmall.withTabularNums(),
                        color = if (unlockedCount > 0) ieltsColors.bandHigh else ieltsColors.textMuted,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun DigitalAwardMedal(
    reward: DigitalReward,
    size: Dp = 76.dp,
    shimmerOffset: Float = 0f,
    modifier: Modifier = Modifier,
    shimmerProvider: (() -> Float)? = null
) {
    val ieltsColors = MaterialTheme.ieltsColors
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.5f

    // Curated Apple Fitness metallic & jewel enamel pairings (Gold, Platinum, Bronze, Emerald, Sapphire, Crimson)
    val accentPair: Pair<Color, Color> = when (reward.visualStyle) {
        RewardVisualStyle.STAR_RING -> colorScheme.primary to ieltsColors.awardGold
        RewardVisualStyle.NIB_CREST -> ieltsColors.bandHigh to ieltsColors.awardGold
        RewardVisualStyle.CHART_COMPASS -> ieltsColors.aiGlow to ieltsColors.awardSilver
        RewardVisualStyle.WAVE_HEXAGON -> ieltsColors.aiGlow to colorScheme.primary
        RewardVisualStyle.BALANCE_SCALE -> colorScheme.primary to ieltsColors.bandHigh
        RewardVisualStyle.MARATHON_TORCH -> ieltsColors.activityPink to ieltsColors.awardBronze
        RewardVisualStyle.WORD_LAUREL -> ieltsColors.awardGold to ieltsColors.bandHigh
        RewardVisualStyle.BAND_CROWN -> ieltsColors.awardGold to ieltsColors.bandMid
        RewardVisualStyle.BAND_DIAMOND -> ieltsColors.awardSilver to ieltsColors.aiGlow
        RewardVisualStyle.PRECISION_SEAL -> ieltsColors.bandHigh to ieltsColors.awardSilver
        RewardVisualStyle.STREAK_INTERLOCK -> ieltsColors.activityPink to ieltsColors.bandHigh
        RewardVisualStyle.STREAK_SHIELD -> ieltsColors.bandHigh to ieltsColors.awardGold
        RewardVisualStyle.STREAK_FLAME -> ieltsColors.activityPink to ieltsColors.awardGold
        RewardVisualStyle.STREAK_NOVA -> ieltsColors.awardGold to ieltsColors.activityPink
        RewardVisualStyle.UPGRADE_GEM -> ieltsColors.bandHigh to ieltsColors.aiGlow
        RewardVisualStyle.LEXICON_CREST -> ieltsColors.awardGold to colorScheme.primary
    }
    val accentA = accentPair.first
    val accentB = accentPair.second
    val useWarmGoldRim = when (reward.visualStyle) {
        RewardVisualStyle.WORD_LAUREL,
        RewardVisualStyle.BAND_CROWN,
        RewardVisualStyle.STREAK_SHIELD,
        RewardVisualStyle.STREAK_FLAME,
        RewardVisualStyle.STREAK_NOVA,
        RewardVisualStyle.LEXICON_CREST,
        RewardVisualStyle.NIB_CREST -> true
        else -> false
    }

    val unlocked = reward.isUnlocked
    val surfaceColor = colorScheme.surface
    val surfaceVariantColor = colorScheme.surfaceVariant
    val mutedColor = colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .size(size)
            .semantics {
                contentDescription = "${reward.title} digital reward (${if (unlocked) "unlocked" else reward.progressLabel})"
            },
        contentAlignment = Alignment.Center
    ) {
        Spacer(
            modifier = Modifier
                .size(size)
                .drawWithCache {
                    val w = this.size.width
                    val h = this.size.height
                    val cx = w / 2f
                    val cy = h / 2f
                    val outerR = (w.coerceAtMost(h) / 2f) - 1.5.dp.toPx()
                    val silhouetteKind = medalSilhouetteKind(reward.visualStyle)
                    val isPolygonShape = silhouetteKind != 0
                    val bodyR = outerR * if (!unlocked && reward.progressFraction > 0.02f) {
                        if (isPolygonShape) 0.85f else 0.88f
                    } else {
                        0.94f
                    }
                    val wellR = bodyR * 0.74f
                    val extrudeDepth = outerR * 0.082f
                    val shadowOffset = Offset(0f, outerR * 0.12f)
                    val reliefShift = outerR * 0.045f

                    // Machined Apple Fitness metallic palette (Gold / Platinum / Matte Graphite Titanium)
                    val rimHighTone = when {
                        unlocked && useWarmGoldRim -> ieltsColors.awardGoldBright
                        unlocked -> lerp(accentA, ieltsColors.awardSilverBright, 0.55f)
                        isDark -> lerp(ieltsColors.awardLockedBezel, Color.White, 0.22f)
                        else -> lerp(surfaceColor, mutedColor, 0.14f)
                    }
                    val rimMidTone = when {
                        unlocked && useWarmGoldRim -> ieltsColors.awardGold
                        unlocked -> lerp(accentA, ieltsColors.awardSilver, 0.40f)
                        isDark -> ieltsColors.awardLockedBody
                        else -> surfaceVariantColor
                    }
                    val rimDeepTone = when {
                        unlocked && useWarmGoldRim -> ieltsColors.awardGoldDeep
                        unlocked -> lerp(accentB, ieltsColors.awardSilverDeep, 0.45f)
                        isDark -> ieltsColors.awardLockedWell
                        else -> lerp(mutedColor, Color.Black, 0.16f)
                    }

                    val sideRimBrush = Brush.linearGradient(
                        colors = listOf(
                            lerp(rimDeepTone, Color.Black, 0.40f),
                            rimDeepTone,
                            lerp(rimMidTone, Color.Black, 0.46f)
                        ),
                        start = Offset(cx - bodyR, cy),
                        end = Offset(cx + bodyR, cy + bodyR)
                    )

                    val bevelSweepBrush = Brush.sweepGradient(
                        colorStops = arrayOf(
                            0.00f to rimMidTone,
                            0.12f to rimDeepTone,
                            0.26f to lerp(rimDeepTone, Color.Black, 0.28f),
                            0.42f to rimMidTone,
                            0.58f to rimHighTone,
                            0.72f to Color.White.copy(alpha = if (unlocked) 0.94f else if (isDark) 0.36f else 0.72f),
                            0.84f to rimHighTone,
                            1.00f to rimMidTone
                        ),
                        center = Offset(cx, cy)
                    )

                    val wellFillBrush = if (unlocked) {
                        Brush.radialGradient(
                            colors = listOf(
                                lerp(accentA, rimDeepTone, 0.46f),
                                lerp(accentB, Color.Black, 0.52f),
                                lerp(accentB, Color.Black, 0.78f)
                            ),
                            center = Offset(cx - wellR * 0.24f, cy - wellR * 0.26f),
                            radius = wellR * 1.48f
                        )
                    } else {
                        Brush.radialGradient(
                            colors = if (isDark) {
                                listOf(
                                    ieltsColors.awardLockedBody,
                                    ieltsColors.awardLockedWell
                                )
                            } else {
                                listOf(
                                    lerp(surfaceVariantColor, surfaceColor, 0.35f),
                                    lerp(mutedColor, Color.Black, 0.14f)
                                )
                            },
                            center = Offset(cx - wellR * 0.22f, cy - wellR * 0.22f),
                            radius = wellR * 1.4f
                        )
                    }

                    val outerGlowBrush = if (unlocked) {
                        Brush.radialGradient(
                            colors = listOf(
                                accentA.copy(alpha = 0.22f),
                                accentB.copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            center = Offset(cx, cy),
                            radius = outerR * 1.16f
                        )
                    } else {
                        null
                    }

                    val dropShadowBrush = Brush.radialGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = if (isDark) 0.58f else 0.20f),
                            Color.Black.copy(alpha = if (isDark) 0.22f else 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy + shadowOffset.y),
                        radius = bodyR * 1.06f
                    )

                    val glyphFaceBrush = if (unlocked) {
                        Brush.linearGradient(
                            colors = listOf(
                                Color.White,
                                lerp(rimHighTone, Color.White, 0.42f),
                                lerp(accentA, rimMidTone, 0.45f)
                            ),
                            start = Offset(cx - wellR * 0.52f, cy - wellR * 0.62f),
                            end = Offset(cx + wellR * 0.52f, cy + wellR * 0.62f)
                        )
                    } else {
                        Brush.linearGradient(
                            colors = listOf(
                                mutedColor.copy(alpha = if (isDark) 0.74f else 0.60f),
                                lerp(mutedColor, Color.Black, 0.35f).copy(alpha = 0.50f)
                            ),
                            start = Offset(cx - wellR * 0.5f, cy - wellR * 0.5f),
                            end = Offset(cx + wellR * 0.5f, cy + wellR * 0.5f)
                        )
                    }
                    val glyphSplitShadowBrush = if (unlocked) {
                        Brush.linearGradient(
                            colors = listOf(
                                lerp(accentA, rimMidTone, 0.48f),
                                lerp(accentB, Color.Black, 0.38f)
                            ),
                            start = Offset(cx, cy - wellR * 0.5f),
                            end = Offset(cx + wellR * 0.5f, cy + wellR * 0.5f)
                        )
                    } else {
                        Brush.linearGradient(
                            colors = listOf(
                                lerp(mutedColor, Color.Black, 0.32f).copy(alpha = 0.52f),
                                Color.Black.copy(alpha = 0.42f)
                            ),
                            start = Offset(cx, cy - wellR * 0.5f),
                            end = Offset(cx + wellR * 0.5f, cy + wellR * 0.5f)
                        )
                    }

                    val glyphShadowColor = Color.Black.copy(alpha = if (unlocked) 0.58f else 0.42f)
                    val glyphExtrudeColor = if (unlocked) {
                        lerp(rimDeepTone, Color.Black, 0.35f)
                    } else {
                        Color.Black.copy(alpha = 0.28f)
                    }

                    val frontPath = if (silhouetteKind != 0) {
                        buildMedalSilhouettePath(cx, cy, bodyR, silhouetteKind)
                    } else {
                        null
                    }
                    val extrudePath = if (silhouetteKind != 0) {
                        buildMedalSilhouettePath(cx, cy + extrudeDepth, bodyR, silhouetteKind)
                    } else {
                        null
                    }
                    val innerWellPath = if (silhouetteKind != 0) {
                        buildMedalSilhouettePath(cx, cy, wellR, silhouetteKind)
                    } else {
                        null
                    }
                    val glyphShapePath = buildMedalCenterGlyphPath(
                        style = reward.visualStyle,
                        cx = cx,
                        cy = cy,
                        r = outerR * 0.40f
                    )
                    val glyphShadowPath = buildMedalCenterGlyphPath(
                        style = reward.visualStyle,
                        cx = cx + reliefShift * 0.45f,
                        cy = cy + reliefShift,
                        r = outerR * 0.40f
                    )
                    val glyphExtrudePath = buildMedalCenterGlyphPath(
                        style = reward.visualStyle,
                        cx = cx,
                        cy = cy + reliefShift * 0.45f,
                        r = outerR * 0.40f
                    )

                    val trackStroke = (w * 0.048f).coerceAtLeast(2.dp.toPx())
                    val rimLineStroke = (w * 0.020f).coerceAtLeast(1.dp.toPx())
                    val glyphStrokeW = (w * 0.042f).coerceAtLeast(1.5.dp.toPx())
                    val knurlStroke = (w * 0.011f).coerceAtLeast(0.75.dp.toPx())
                    val coreAccentColor = if (unlocked) {
                        lerp(rimHighTone, accentA, 0.45f)
                    } else {
                        mutedColor.copy(alpha = 0.45f)
                    }

                    onDrawBehind {
                        if (outerGlowBrush != null) {
                            drawCircle(
                                brush = outerGlowBrush,
                                radius = outerR * 1.16f,
                                center = Offset(cx, cy)
                            )
                        }

                        // Cast floor drop shadow for sculptural lift
                        drawCircle(
                            brush = dropShadowBrush,
                            radius = bodyR * 1.06f,
                            center = Offset(cx, cy + shadowOffset.y)
                        )

                        // Progress arc framing locked milestone coins
                        if (!unlocked && reward.progressFraction > 0.02f) {
                            val trackR = outerR * 1.01f
                            drawArc(
                                color = accentA.copy(alpha = 0.88f),
                                startAngle = -90f,
                                sweepAngle = 360f * reward.progressFraction,
                                useCenter = false,
                                topLeft = Offset(cx - trackR, cy - trackR),
                                size = Size(trackR * 2f, trackR * 2f),
                                style = Stroke(width = trackStroke, cap = StrokeCap.Round)
                            )
                        }

                        if (reward.visualStyle == RewardVisualStyle.STREAK_INTERLOCK) {
                            drawSculptedInterlockEmblem(
                                center = Offset(cx, cy),
                                outerR = outerR,
                                unlocked = unlocked,
                                sideRimBrush = sideRimBrush,
                                bevelSweepBrush = bevelSweepBrush,
                                wellFillBrush = wellFillBrush,
                                ringPrimary = accentA,
                                ringSecondary = accentB,
                                bevelHighlight = rimHighTone,
                                isDark = isDark
                            )
                        } else {
                            // 1) Extruded 3D thickness slab
                            if (extrudePath != null && frontPath != null && innerWellPath != null) {
                                drawPath(path = extrudePath, brush = sideRimBrush)
                                // 2) Chamfered Apple Fitness machined bezel face
                                drawPath(path = frontPath, brush = bevelSweepBrush)
                                drawPath(
                                    path = frontPath,
                                    color = Color.White.copy(alpha = if (unlocked) 0.56f else 0.16f),
                                    style = Stroke(width = rimLineStroke, join = StrokeJoin.Round)
                                )
                                // 3) Recessed inner enamel dish
                                drawPath(path = innerWellPath, brush = wellFillBrush)
                                drawPath(
                                    path = innerWellPath,
                                    color = Color.Black.copy(alpha = 0.52f),
                                    style = Stroke(width = rimLineStroke * 1.25f, join = StrokeJoin.Round)
                                )
                                // Subtle fine inner ring hairline inside polygonal dish
                                drawCircle(
                                    color = Color.White.copy(alpha = if (unlocked) 0.10f else 0.04f),
                                    radius = wellR * 0.85f,
                                    center = Offset(cx, cy),
                                    style = Stroke(width = 0.8.dp.toPx())
                                )
                            } else {
                                // Circular Apple Fitness machined coin + radial bezel knurling
                                drawCircle(
                                    brush = sideRimBrush,
                                    radius = bodyR,
                                    center = Offset(cx, cy + extrudeDepth)
                                )
                                drawCircle(
                                    brush = bevelSweepBrush,
                                    radius = bodyR,
                                    center = Offset(cx, cy)
                                )
                                // Watchmaker radial knurl ticks on chamfered outer bezel
                                val knurlInner = bodyR * 0.81f
                                val knurlOuter = bodyR * 0.94f
                                val tickCount = 48
                                for (i in 0 until tickCount) {
                                    val rad = (i * (360.0 / tickCount)) * (PI / 180.0)
                                    val c = cos(rad).toFloat()
                                    val s = sin(rad).toFloat()
                                    drawLine(
                                        color = Color.White.copy(alpha = if (unlocked) 0.14f else 0.06f),
                                        start = Offset(cx + knurlInner * c, cy + knurlInner * s),
                                        end = Offset(cx + knurlOuter * c, cy + knurlOuter * s),
                                        strokeWidth = knurlStroke
                                    )
                                }
                                // Upper-left rim catchlight
                                drawArc(
                                    color = Color.White.copy(alpha = if (unlocked) 0.74f else 0.20f),
                                    startAngle = -155f,
                                    sweepAngle = 115f,
                                    useCenter = false,
                                    topLeft = Offset(cx - bodyR * 0.96f, cy - bodyR * 0.96f),
                                    size = Size(bodyR * 1.92f, bodyR * 1.92f),
                                    style = Stroke(width = rimLineStroke * 1.15f, cap = StrokeCap.Round)
                                )
                                // Recessed central bowl
                                drawCircle(
                                    brush = wellFillBrush,
                                    radius = wellR,
                                    center = Offset(cx, cy)
                                )
                                // Concentric machined lathe rings inside satin dish
                                drawCircle(
                                    color = Color.White.copy(alpha = if (unlocked) 0.11f else 0.04f),
                                    radius = wellR * 0.82f,
                                    center = Offset(cx, cy),
                                    style = Stroke(width = 0.8.dp.toPx())
                                )
                                drawCircle(
                                    color = Color.White.copy(alpha = if (unlocked) 0.06f else 0.025f),
                                    radius = wellR * 0.62f,
                                    center = Offset(cx, cy),
                                    style = Stroke(width = 0.7.dp.toPx())
                                )
                                // Inner bowl depth shadow & bottom bounce light
                                drawArc(
                                    color = Color.Black.copy(alpha = 0.56f),
                                    startAngle = -170f,
                                    sweepAngle = 160f,
                                    useCenter = false,
                                    topLeft = Offset(cx - wellR, cy - wellR),
                                    size = Size(wellR * 2f, wellR * 2f),
                                    style = Stroke(width = rimLineStroke * 1.35f, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = Color.White.copy(alpha = if (unlocked) 0.30f else 0.10f),
                                    startAngle = 25f,
                                    sweepAngle = 130f,
                                    useCenter = false,
                                    topLeft = Offset(cx - wellR, cy - wellR),
                                    size = Size(wellR * 2f, wellR * 2f),
                                    style = Stroke(width = rimLineStroke, cap = StrokeCap.Round)
                                )
                            }

                            // 4) Sculpted Apple Fitness 3D relief emblem
                            drawMedalCenterGlyph3D(
                                style = reward.visualStyle,
                                cx = cx,
                                cy = cy,
                                r = outerR * 0.40f,
                                reliefShift = reliefShift,
                                strokeWidth = glyphStrokeW,
                                shapePath = glyphShapePath,
                                shadowPath = glyphShadowPath,
                                extrudePath = glyphExtrudePath,
                                faceBrush = glyphFaceBrush,
                                splitShadowBrush = glyphSplitShadowBrush,
                                coreAccentColor = coreAccentColor,
                                shadowColor = glyphShadowColor,
                                extrudeColor = glyphExtrudeColor,
                                unlocked = unlocked
                            )
                        }

                        // 5) Crisp top-left lens reflection & linear shine ONLY across award face
                        val gleamProvider = shimmerProvider
                        val clipSilhouette = frontPath ?: Path().apply {
                            addOval(
                                androidx.compose.ui.geometry.Rect(
                                    cx - bodyR,
                                    cy - bodyR,
                                    cx + bodyR,
                                    cy + bodyR
                                )
                            )
                        }
                        clipPath(clipSilhouette) {
                            drawArc(
                                color = Color.White.copy(alpha = if (unlocked) 0.16f else 0.05f),
                                startAngle = -165f,
                                sweepAngle = 120f,
                                useCenter = false,
                                topLeft = Offset(cx - bodyR * 0.88f, cy - bodyR * 0.88f),
                                size = Size(bodyR * 1.76f, bodyR * 1.48f),
                                style = Stroke(width = bodyR * 0.16f, cap = StrokeCap.Round)
                            )
                            if (unlocked && (gleamProvider != null || shimmerOffset != 0f)) {
                                val phase = (gleamProvider?.invoke() ?: shimmerOffset).coerceIn(0f, 1f)
                                val periodX = w * 1.45f
                                val periodY = h * 1.10f
                                val start = Offset(phase * periodX, phase * periodY)
                                val end = Offset((phase + 1f) * periodX, (phase + 1f) * periodY)
                                drawRect(
                                    brush = Brush.linearGradient(
                                        colorStops = arrayOf(
                                            0.00f to Color.Transparent,
                                            0.34f to Color.Transparent,
                                            0.46f to Color.White.copy(alpha = 0.16f),
                                            0.50f to Color.White.copy(alpha = 0.34f),
                                            0.54f to Color.White.copy(alpha = 0.16f),
                                            0.66f to Color.Transparent,
                                            1.00f to Color.Transparent
                                        ),
                                        start = start,
                                        end = end,
                                        tileMode = TileMode.Repeated
                                    )
                                )
                            }
                        }
                    }
                }
        )
    }
}

private fun medalSilhouetteKind(style: RewardVisualStyle): Int = when (style) {
    RewardVisualStyle.WAVE_HEXAGON,
    RewardVisualStyle.MARATHON_TORCH -> 6
    RewardVisualStyle.PRECISION_SEAL -> 12
    RewardVisualStyle.NIB_CREST,
    RewardVisualStyle.WORD_LAUREL -> 10
    RewardVisualStyle.BAND_CROWN,
    RewardVisualStyle.BAND_DIAMOND,
    RewardVisualStyle.STREAK_NOVA,
    RewardVisualStyle.CHART_COMPASS -> 8
    RewardVisualStyle.STREAK_SHIELD,
    RewardVisualStyle.STREAK_FLAME,
    RewardVisualStyle.LEXICON_CREST -> -1
    else -> 0
}

private fun buildMedalSilhouettePath(
    cx: Float,
    cy: Float,
    radius: Float,
    kind: Int
): Path {
    val path = Path()
    if (kind == -1) {
        // Apple Fitness chamfered heraldic shield
        path.moveTo(cx, cy - radius * 0.96f)
        path.quadraticTo(
            cx + radius * 0.48f,
            cy - radius * 0.84f,
            cx + radius * 0.84f,
            cy - radius * 0.62f
        )
        path.quadraticTo(
            cx + radius * 0.90f,
            cy + radius * 0.28f,
            cx,
            cy + radius * 0.98f
        )
        path.quadraticTo(
            cx - radius * 0.90f,
            cy + radius * 0.28f,
            cx - radius * 0.84f,
            cy - radius * 0.62f
        )
        path.quadraticTo(
            cx - radius * 0.48f,
            cy - radius * 0.84f,
            cx,
            cy - radius * 0.96f
        )
        path.close()
        return path
    }
    if (kind == 12) {
        // Apple Challenge fluted 12-lobe scalloped rosette
        val lobes = 12
        val innerR = radius * 0.90f
        val outerR = radius * 1.00f
        for (i in 0 until lobes) {
            val a1 = (-90.0 + i * (360.0 / lobes)) * (PI / 180.0)
            val aMid = (-90.0 + (i + 0.5) * (360.0 / lobes)) * (PI / 180.0)
            val a2 = (-90.0 + (i + 1) * (360.0 / lobes)) * (PI / 180.0)
            val x1 = cx + (innerR * cos(a1)).toFloat()
            val y1 = cy + (innerR * sin(a1)).toFloat()
            val xm = cx + (outerR * 1.04f * cos(aMid)).toFloat()
            val ym = cy + (outerR * 1.04f * sin(aMid)).toFloat()
            val x2 = cx + (innerR * cos(a2)).toFloat()
            val y2 = cy + (innerR * sin(a2)).toFloat()
            if (i == 0) path.moveTo(x1, y1)
            path.quadraticTo(xm, ym, x2, y2)
        }
        path.close()
        return path
    }
    // Rounded chamfered polygon (Apple Fitness Hexagon / Octagon / Decagon)
    val sides = kind.coerceAtLeast(6)
    val startOffset = when (sides) {
        8 -> -90.0 + 22.5
        10 -> -90.0 + 18.0
        else -> -90.0
    }
    val vertices = Array(sides) { i ->
        val angle = (startOffset + i * (360.0 / sides)) * (PI / 180.0)
        Offset(
            cx + (radius * cos(angle)).toFloat(),
            cy + (radius * sin(angle)).toFloat()
        )
    }
    val cornerBlend = if (sides >= 10) 0.24f else 0.18f
    for (i in 0 until sides) {
        val prev = vertices[(i - 1 + sides) % sides]
        val curr = vertices[i]
        val next = vertices[(i + 1) % sides]
        val startEdge = Offset(
            curr.x + (prev.x - curr.x) * cornerBlend,
            curr.y + (prev.y - curr.y) * cornerBlend
        )
        val endEdge = Offset(
            curr.x + (next.x - curr.x) * cornerBlend,
            curr.y + (next.y - curr.y) * cornerBlend
        )
        if (i == 0) path.moveTo(startEdge.x, startEdge.y) else path.lineTo(startEdge.x, startEdge.y)
        path.quadraticTo(curr.x, curr.y, endEdge.x, endEdge.y)
    }
    path.close()
    return path
}

private fun buildMedalCenterGlyphPath(
    style: RewardVisualStyle,
    cx: Float,
    cy: Float,
    r: Float
): Path? = when (style) {
    RewardVisualStyle.STAR_RING -> Path().apply {
        // 4-point faceted compass star
        val inner = r * 0.32f
        for (i in 0 until 8) {
            val angle = (-90.0 + i * 45.0) * (PI / 180.0)
            val rad = if (i % 2 == 0) r * 1.02f else inner
            val px = cx + (rad * cos(angle)).toFloat()
            val py = cy + (rad * sin(angle)).toFloat()
            if (i == 0) moveTo(px, py) else lineTo(px, py)
        }
        close()
    }
    RewardVisualStyle.NIB_CREST -> Path().apply {
        // Sculpted fountain pen nib silhouette
        moveTo(cx, cy - r * 1.05f)
        lineTo(cx + r * 0.72f, cy + r * 0.10f)
        lineTo(cx + r * 0.36f, cy + r * 0.92f)
        lineTo(cx - r * 0.36f, cy + r * 0.92f)
        lineTo(cx - r * 0.72f, cy + r * 0.10f)
        close()
    }
    RewardVisualStyle.BAND_CROWN -> Path().apply {
        // 3-peak solid royal crown
        moveTo(cx - r * 0.88f, cy + r * 0.62f)
        lineTo(cx - r * 0.80f, cy - r * 0.36f)
        lineTo(cx - r * 0.30f, cy + r * 0.08f)
        lineTo(cx, cy - r * 0.70f)
        lineTo(cx + r * 0.30f, cy + r * 0.08f)
        lineTo(cx + r * 0.80f, cy - r * 0.36f)
        lineTo(cx + r * 0.88f, cy + r * 0.62f)
        close()
    }
    RewardVisualStyle.STREAK_SHIELD -> Path().apply {
        // Inner heraldic crest shield
        moveTo(cx, cy - r * 0.94f)
        lineTo(cx + r * 0.76f, cy - r * 0.48f)
        lineTo(cx + r * 0.62f, cy + r * 0.42f)
        lineTo(cx, cy + r * 0.96f)
        lineTo(cx - r * 0.62f, cy + r * 0.42f)
        lineTo(cx - r * 0.76f, cy - r * 0.48f)
        close()
    }
    RewardVisualStyle.UPGRADE_GEM,
    RewardVisualStyle.BAND_DIAMOND -> Path().apply {
        // Cut brilliance diamond gem
        moveTo(cx - r * 0.54f, cy - r * 0.64f)
        lineTo(cx + r * 0.54f, cy - r * 0.64f)
        lineTo(cx + r * 0.94f, cy - r * 0.10f)
        lineTo(cx, cy + r * 0.88f)
        lineTo(cx - r * 0.94f, cy - r * 0.10f)
        close()
    }
    RewardVisualStyle.STREAK_FLAME,
    RewardVisualStyle.MARATHON_TORCH -> Path().apply {
        // Sculpted rising flame crest
        moveTo(cx + r * 0.06f, cy - r * 1.02f)
        quadraticTo(cx + r * 0.78f, cy - r * 0.26f, cx + r * 0.56f, cy + r * 0.42f)
        quadraticTo(cx + r * 0.36f, cy + r * 0.92f, cx, cy + r * 0.92f)
        quadraticTo(cx - r * 0.58f, cy + r * 0.88f, cx - r * 0.62f, cy + r * 0.22f)
        quadraticTo(cx - r * 0.64f, cy - r * 0.36f, cx + r * 0.06f, cy - r * 1.02f)
        close()
    }
    RewardVisualStyle.STREAK_NOVA -> Path().apply {
        // 8-point sculpted nova starburst
        val inner = r * 0.42f
        for (i in 0 until 16) {
            val angle = (-90.0 + i * 22.5) * (PI / 180.0)
            val rad = if (i % 2 == 0) r * 1.02f else inner
            val px = cx + (rad * cos(angle)).toFloat()
            val py = cy + (rad * sin(angle)).toFloat()
            if (i == 0) moveTo(px, py) else lineTo(px, py)
        }
        close()
    }
    RewardVisualStyle.PRECISION_SEAL -> Path().apply {
        // Checkmark ribbon emblem
        moveTo(cx - r * 0.80f, cy + r * 0.06f)
        lineTo(cx - r * 0.48f, cy - r * 0.26f)
        lineTo(cx - r * 0.14f, cy + r * 0.14f)
        lineTo(cx + r * 0.54f, cy - r * 0.60f)
        lineTo(cx + r * 0.84f, cy - r * 0.28f)
        lineTo(cx - r * 0.14f, cy + r * 0.72f)
        close()
    }
    RewardVisualStyle.LEXICON_CREST -> Path().apply {
        // Open academic compendium crest
        moveTo(cx, cy - r * 0.52f)
        lineTo(cx + r * 0.86f, cy - r * 0.80f)
        lineTo(cx + r * 0.86f, cy + r * 0.48f)
        lineTo(cx, cy + r * 0.82f)
        lineTo(cx - r * 0.86f, cy + r * 0.48f)
        lineTo(cx - r * 0.86f, cy - r * 0.80f)
        close()
    }
    else -> null
}

private fun DrawScope.drawSculptedInterlockEmblem(
    center: Offset,
    outerR: Float,
    unlocked: Boolean,
    sideRimBrush: Brush,
    bevelSweepBrush: Brush,
    wellFillBrush: Brush,
    ringPrimary: Color,
    ringSecondary: Color,
    bevelHighlight: Color,
    isDark: Boolean
) {
    val bodyR = outerR * 0.90f
    val wellR = outerR * 0.71f
    val depth = outerR * 0.085f

    // 3D beveled circular housing
    drawCircle(brush = sideRimBrush, radius = bodyR, center = Offset(center.x, center.y + depth))
    drawCircle(brush = bevelSweepBrush, radius = bodyR, center = center)
    drawCircle(brush = wellFillBrush, radius = wellR, center = center)
    drawArc(
        color = Color.Black.copy(alpha = 0.52f),
        startAngle = -170f,
        sweepAngle = 160f,
        useCenter = false,
        topLeft = Offset(center.x - wellR, center.y - wellR),
        size = Size(wellR * 2f, wellR * 2f),
        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
    )

    // Interlocking 3D toroidal rings
    val ringR = outerR * 0.35f
    val offsetX = outerR * 0.21f
    val offsetY = outerR * 0.06f
    val tubeW = (outerR * 0.16f).coerceAtLeast(2.4.dp.toPx())
    val leftC = Offset(center.x - offsetX, center.y + offsetY)
    val rightC = Offset(center.x + offsetX, center.y - offsetY)

    fun drawTorusRing(ringCenter: Offset, baseColor: Color) {
        val lit = if (unlocked) lerp(baseColor, Color.White, 0.54f) else bevelHighlight.copy(alpha = 0.52f)
        val dark = if (unlocked) lerp(baseColor, Color.Black, 0.52f) else Color.Black.copy(alpha = 0.42f)
        val mid = if (unlocked) baseColor else bevelHighlight.copy(alpha = if (isDark) 0.28f else 0.34f)

        // Drop shadow under ring
        drawCircle(
            color = Color.Black.copy(alpha = 0.48f),
            radius = ringR,
            center = Offset(ringCenter.x, ringCenter.y + tubeW * 0.22f),
            style = Stroke(width = tubeW * 1.12f)
        )
        // Outer tubular shading sweep
        drawCircle(
            brush = Brush.sweepGradient(
                colorStops = arrayOf(
                    0.00f to mid,
                    0.22f to dark,
                    0.50f to mid,
                    0.74f to lit,
                    1.00f to mid
                ),
                center = ringCenter
            ),
            radius = ringR,
            center = ringCenter,
            style = Stroke(width = tubeW)
        )
        // Specular ridge running around top edge of torus
        drawArc(
            color = Color.White.copy(alpha = if (unlocked) 0.65f else 0.22f),
            startAngle = -150f,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(ringCenter.x - ringR, ringCenter.y - ringR),
            size = Size(ringR * 2f, ringR * 2f),
            style = Stroke(width = tubeW * 0.28f, cap = StrokeCap.Round)
        )
    }

    drawTorusRing(leftC, ringPrimary)
    drawTorusRing(rightC, ringSecondary)
}

private fun DrawScope.drawMedalCenterGlyph3D(
    style: RewardVisualStyle,
    cx: Float,
    cy: Float,
    r: Float,
    reliefShift: Float,
    strokeWidth: Float,
    shapePath: Path?,
    shadowPath: Path?,
    extrudePath: Path?,
    faceBrush: Brush,
    splitShadowBrush: Brush,
    coreAccentColor: Color,
    shadowColor: Color,
    extrudeColor: Color,
    unlocked: Boolean
) {
    when (style) {
        RewardVisualStyle.CHART_COMPASS -> {
            val heights = listOf(0.42f, 0.72f, 1.0f)
            val gap = r * 0.56f
            val startX = cx - gap
            heights.forEachIndexed { idx, h ->
                val x = startX + idx * gap
                val bottomY = cy + r * 0.66f
                val topY = bottomY - r * 1.32f * h
                drawLine(
                    color = shadowColor,
                    start = Offset(x + reliefShift * 0.4f, bottomY + reliefShift),
                    end = Offset(x + reliefShift * 0.4f, topY + reliefShift),
                    strokeWidth = strokeWidth * 1.42f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    brush = faceBrush,
                    start = Offset(x, bottomY),
                    end = Offset(x, topY),
                    strokeWidth = strokeWidth * 1.32f,
                    cap = StrokeCap.Round
                )
            }
        }
        RewardVisualStyle.BALANCE_SCALE -> {
            val orbitOffset = r * 0.48f
            val miniR = r * 0.36f
            listOf(cx - orbitOffset, cx + orbitOffset).forEach { ox ->
                drawCircle(
                    color = shadowColor,
                    radius = miniR,
                    center = Offset(ox + reliefShift * 0.35f, cy + reliefShift * 0.6f),
                    style = Stroke(width = strokeWidth * 0.95f)
                )
                drawCircle(
                    brush = faceBrush,
                    radius = miniR,
                    center = Offset(ox, cy),
                    style = Stroke(width = strokeWidth * 0.88f)
                )
            }
            drawLine(
                brush = faceBrush,
                start = Offset(cx - orbitOffset, cy),
                end = Offset(cx + orbitOffset, cy),
                strokeWidth = strokeWidth * 0.75f,
                cap = StrokeCap.Round
            )
        }
        RewardVisualStyle.WAVE_HEXAGON -> {
            val heights = listOf(0.45f, 0.96f, 0.66f, 0.92f, 0.42f)
            val gap = (r * 1.48f) / (heights.size - 1)
            val startX = cx - r * 0.74f
            heights.forEachIndexed { idx, h ->
                val x = startX + idx * gap
                val half = r * 0.85f * h
                drawLine(
                    color = shadowColor,
                    start = Offset(x + reliefShift * 0.4f, cy - half + reliefShift),
                    end = Offset(x + reliefShift * 0.4f, cy + half + reliefShift),
                    strokeWidth = strokeWidth * 1.12f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    brush = faceBrush,
                    start = Offset(x, cy - half),
                    end = Offset(x, cy + half),
                    strokeWidth = strokeWidth * 1.05f,
                    cap = StrokeCap.Round
                )
            }
        }
        RewardVisualStyle.WORD_LAUREL -> {
            // Apple Fitness sculpted gold laurel leaves curving symmetrically around a central faceted diamond
            val leafCount = 4
            for (side in listOf(-1f, 1f)) {
                for (idx in 0 until leafCount) {
                    val t = idx / (leafCount - 1f)
                    val angleDeg = (-45f + t * 88f) * side - 90f
                    val rad = angleDeg * (PI / 180.0)
                    val leafR = r * 0.86f
                    val lx = cx + (leafR * cos(rad)).toFloat()
                    val ly = cy + (leafR * sin(rad)).toFloat()
                    val leafLen = r * 0.34f
                    val tipX = lx + side * leafLen * 0.25f
                    val tipY = ly - leafLen * 0.72f
                    val leafPath = Path().apply {
                        moveTo(lx, ly + leafLen * 0.32f)
                        quadraticTo(
                            lx - side * leafLen * 0.45f,
                            ly - leafLen * 0.15f,
                            tipX,
                            tipY
                        )
                        quadraticTo(
                            lx + side * leafLen * 0.55f,
                            ly - leafLen * 0.05f,
                            lx,
                            ly + leafLen * 0.32f
                        )
                        close()
                    }
                    drawPath(path = leafPath, brush = if (side < 0f) faceBrush else splitShadowBrush)
                    drawPath(
                        path = leafPath,
                        color = Color.White.copy(alpha = if (unlocked) 0.42f else 0.14f),
                        style = Stroke(width = 0.8.dp.toPx())
                    )
                }
            }
            val crest = Path().apply {
                moveTo(cx, cy - r * 0.44f)
                lineTo(cx + r * 0.32f, cy)
                lineTo(cx, cy + r * 0.44f)
                lineTo(cx - r * 0.32f, cy)
                close()
            }
            drawPath(path = crest, color = shadowColor)
            drawPath(path = crest, brush = faceBrush)
        }
        RewardVisualStyle.STREAK_INTERLOCK -> Unit
        else -> {
            if (shadowPath != null && extrudePath != null && shapePath != null) {
                drawPath(path = shadowPath, color = shadowColor, style = Fill)
                drawPath(path = extrudePath, color = extrudeColor, style = Fill)
                drawPath(path = shapePath, brush = faceBrush, style = Fill)

                // Split-lit right bevel facet matching sculpted Apple Fitness awards
                clipPath(shapePath) {
                    drawRect(
                        brush = splitShadowBrush,
                        topLeft = Offset(cx, cy - r * 1.25f),
                        size = Size(r * 1.25f, r * 2.5f)
                    )
                }

                drawPath(
                    path = shapePath,
                    color = Color.White.copy(alpha = if (unlocked) 0.58f else 0.18f),
                    style = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Round)
                )

                // Sculpted interior relief details per award
                if (style == RewardVisualStyle.NIB_CREST) {
                    drawLine(
                        color = extrudeColor.copy(alpha = 0.72f),
                        start = Offset(cx, cy - r * 0.62f),
                        end = Offset(cx, cy + r * 0.42f),
                        strokeWidth = strokeWidth * 0.46f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = coreAccentColor,
                        radius = r * 0.14f,
                        center = Offset(cx, cy - r * 0.08f)
                    )
                } else if (style == RewardVisualStyle.STREAK_SHIELD) {
                    drawLine(
                        color = shadowColor.copy(alpha = 0.76f),
                        start = Offset(cx - r * 0.30f, cy + r * 0.06f),
                        end = Offset(cx - r * 0.04f, cy + r * 0.34f),
                        strokeWidth = strokeWidth * 0.68f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = shadowColor.copy(alpha = 0.76f),
                        start = Offset(cx - r * 0.04f, cy + r * 0.34f),
                        end = Offset(cx + r * 0.36f, cy - r * 0.22f),
                        strokeWidth = strokeWidth * 0.68f,
                        cap = StrokeCap.Round
                    )
                } else if (style == RewardVisualStyle.BAND_CROWN) {
                    listOf(
                        Offset(cx - r * 0.80f, cy - r * 0.38f),
                        Offset(cx, cy - r * 0.74f),
                        Offset(cx + r * 0.80f, cy - r * 0.38f)
                    ).forEach { orb ->
                        drawCircle(color = Color.White.copy(alpha = if (unlocked) 0.92f else 0.35f), radius = r * 0.10f, center = orb)
                    }
                } else if (style == RewardVisualStyle.UPGRADE_GEM || style == RewardVisualStyle.BAND_DIAMOND) {
                    drawLine(
                        color = Color.White.copy(alpha = if (unlocked) 0.62f else 0.16f),
                        start = Offset(cx - r * 0.92f, cy - r * 0.10f),
                        end = Offset(cx + r * 0.92f, cy - r * 0.10f),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawLine(
                        color = Color.White.copy(alpha = if (unlocked) 0.48f else 0.12f),
                        start = Offset(cx - r * 0.32f, cy - r * 0.10f),
                        end = Offset(cx, cy + r * 0.86f),
                        strokeWidth = 0.9.dp.toPx()
                    )
                    drawLine(
                        color = Color.White.copy(alpha = if (unlocked) 0.42f else 0.10f),
                        start = Offset(cx + r * 0.32f, cy - r * 0.10f),
                        end = Offset(cx, cy + r * 0.86f),
                        strokeWidth = 0.9.dp.toPx()
                    )
                } else if (style == RewardVisualStyle.STREAK_FLAME || style == RewardVisualStyle.MARATHON_TORCH) {
                    val innerFlame = Path().apply {
                        moveTo(cx, cy - r * 0.26f)
                        quadraticTo(cx + r * 0.34f, cy + r * 0.20f, cx, cy + r * 0.72f)
                        quadraticTo(cx - r * 0.34f, cy + r * 0.20f, cx, cy - r * 0.26f)
                        close()
                    }
                    drawPath(path = innerFlame, color = coreAccentColor.copy(alpha = if (unlocked) 0.92f else 0.4f))
                } else if (style == RewardVisualStyle.LEXICON_CREST) {
                    drawLine(
                        color = extrudeColor.copy(alpha = 0.72f),
                        start = Offset(cx, cy - r * 0.48f),
                        end = Offset(cx, cy + r * 0.78f),
                        strokeWidth = strokeWidth * 0.5f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

@Composable
fun DigitalRewardCard(
    reward: DigitalReward,
    onClick: () -> Unit,
    staggerIndex: Int = 0,
    medalSize: Dp = MaterialTheme.windowSpec.rewardMedalSize,
    modifier: Modifier = Modifier
) {
    val ieltsColors = MaterialTheme.ieltsColors
    val interactionSource = remember { MutableInteractionSource() }
    val hasMist = ieltsColors.fogMistTop.alpha > 0f || ieltsColors.fogMistBottom.alpha > 0f
    val colModifier = if (hasMist) {
        val fogBrush = remember(ieltsColors.fogMistTop, ieltsColors.fogMistBottom) {
            Brush.verticalGradient(
                colors = listOf(ieltsColors.fogMistTop, ieltsColors.fogMistBottom)
            )
        }
        Modifier
            .fillMaxWidth()
            .background(brush = fogBrush)
            .padding(horizontal = 16.dp, vertical = 20.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 20.dp)
    }

    Surface(
        modifier = modifier
            .pressableScale(interactionSource)
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .testTag("reward_card_${reward.id}"),
        color = ieltsColors.fogCard,
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = colModifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DigitalAwardMedal(
                reward = reward,
                size = medalSize
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = reward.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = reward.progressLabel,
                    style = MaterialTheme.typography.labelSmall.withTabularNums(),
                    color = if (reward.isUnlocked) ieltsColors.bandHigh else ieltsColors.textMuted,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun DigitalRewardSpotlightDialog(
    reward: DigitalReward,
    isFreshUnlock: Boolean = false,
    onDismiss: () -> Unit
) {
    val sound = LocalSoundFeedback.current
    val ieltsColors = MaterialTheme.ieltsColors
    val coroutineScope = rememberCoroutineScope()

    val infiniteTransition = rememberInfiniteTransition(label = "award_spotlight_continuous")
    val overlayPhaseState = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "continuous_linear_medal_shine"
    )

    val zoomOutEasing = remember { CubicBezierEasing(0.16f, 1f, 0.3f, 1f) }
    val dialogProgress = remember(reward.id) { Animatable(0f) }
    val medalZoomProgress = remember(reward.id) { Animatable(0f) }
    var isClosing by remember(reward.id) { mutableStateOf(false) }

    val triggerDismiss: () -> Unit = {
        if (!isClosing) {
            isClosing = true
            sound.playPopupDismiss()
            coroutineScope.launch {
                dialogProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 190, easing = LinearEasing)
                )
                onDismiss()
            }
        }
    }

    LaunchedEffect(reward.id) {
        if (isFreshUnlock) sound.playSuccess() else sound.playPopupOpen()
        launch {
            dialogProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 360, easing = zoomOutEasing)
            )
        }
        medalZoomProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.84f,
                stiffness = 320f
            )
        )
    }

    Dialog(
        onDismissRequest = triggerDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val windowView = LocalView.current
        LaunchedEffect(windowView) {
            (windowView.parent as? DialogWindowProvider)?.window?.setDimAmount(0f)
        }

        val windowSpec = MaterialTheme.windowSpec
        val dialogShape = RoundedCornerShape(24.dp)
        val dimAlpha = dialogProgress.value * 0.72f
        val dialogScale = 1.16f - (0.16f * dialogProgress.value)
        val dialogAlpha = (dialogProgress.value / 0.65f).coerceIn(0f, 1f)
        val medalExtraScale = 1.20f - (0.20f * medalZoomProgress.value)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = dimAlpha))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = triggerDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            LiquidGlassCard(
                tintAlpha = 0.99f,
                shape = dialogShape,
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .let {
                        if (windowSpec.dialogMaxWidth != Dp.Unspecified) it.widthIn(max = windowSpec.dialogMaxWidth) else it
                    }
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = dialogScale
                        scaleY = dialogScale
                        alpha = dialogAlpha
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .testTag("digital_reward_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        color = if (reward.isUnlocked) ieltsColors.highlightVocabBg else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text(
                            text = when {
                                isFreshUnlock -> "NEW DIGITAL REWARD"
                                reward.isUnlocked -> "DIGITAL REWARD UNLOCKED"
                                else -> reward.category.name + " MILESTONE"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            letterSpacing = 1.sp,
                            color = if (reward.isUnlocked) ieltsColors.bandHigh else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }

                    val spotlightMedalSize = if (MaterialTheme.windowSpec.isCompact) 160.dp else 196.dp
                    DigitalAwardMedal(
                        reward = reward,
                        size = spotlightMedalSize,
                        shimmerOffset = 0f,
                        shimmerProvider = if (reward.isUnlocked) {
                            { overlayPhaseState.value }
                        } else {
                            null
                        },
                        modifier = Modifier.graphicsLayer {
                            scaleX = medalExtraScale
                            scaleY = medalExtraScale
                        }
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = reward.title,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = reward.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = reward.requirementText,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            val unlockedDate = remember(reward.unlockedAtEpochMs) {
                                reward.unlockedAtEpochMs?.let {
                                    SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(it))
                                }
                            }
                            val statusText = if (reward.isUnlocked && unlockedDate != null) {
                                "Earned $unlockedDate · ${reward.progressLabel}"
                            } else {
                                "Progress: ${reward.progressLabel}"
                            }
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall.withTabularNums(),
                                color = if (reward.isUnlocked) ieltsColors.bandHigh else ieltsColors.textMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    BandPilotButton(
                        onClick = triggerDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("reward_dialog_collect_btn"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text(
                            text = if (isFreshUnlock) "Collect Digital Reward" else "Done",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FixedStreakBannerCard(
    streak: StreakSummary,
    modifier: Modifier = Modifier
) {
    val ieltsColors = MaterialTheme.ieltsColors
    val windowSpec = MaterialTheme.windowSpec
    val streakBadgeSize = if (windowSpec.isCompact) 34.dp else 42.dp
    val streakIconSize = if (windowSpec.isCompact) 18.dp else 22.dp
    val streakRingSize = if (windowSpec.isCompact) 40.dp else 48.dp
    LiquidGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("fixed_streak_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(streakBadgeSize)
                            .clip(CircleShape)
                            .background(ieltsColors.activityPink.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocalFireDepartment,
                            contentDescription = null,
                            tint = ieltsColors.activityPink,
                            modifier = Modifier.size(streakIconSize)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Fixed-Day Streaks",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (streak.activeToday) {
                                "Today's study session complete"
                            } else {
                                "Complete 1 mock today to extend your streak"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = "${streak.currentStreakDays}d",
                    style = MaterialTheme.typography.titleLarge.withTabularNums(),
                    fontWeight = FontWeight.ExtraBold,
                    color = ieltsColors.bandHigh,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf(3, 7, 14).forEach { targetDays ->
                    val reached = streak.longestStreakDays >= targetDays
                    val progress = (streak.longestStreakDays / targetDays.toFloat()).coerceIn(0f, 1f)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MiniProgressRing(
                                progress = progress,
                                color = if (reached) ieltsColors.bandHigh else ieltsColors.activityPink,
                                centerText = "${targetDays}d",
                                size = streakRingSize,
                                strokeWidth = if (windowSpec.isCompact) 4.dp else 5.dp
                            )
                            Text(
                                text = if (reached) "Earned" else "${streak.longestStreakDays}/$targetDays days",
                                style = MaterialTheme.typography.labelSmall.withTabularNums(),
                                color = if (reached) ieltsColors.bandHigh else ieltsColors.textMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

private val RewardsSealIcon: ImageVector by lazy {
    val cx = 12f
    val cy = 9.35f
    val lobes = 16
    val rValley = 6.75f
    val rControl = 8.95f
    val rCutOuter = 4.85f
    val rCutInner = 3.55f

    ImageVector.Builder(
        name = "RewardsSeal",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Scalloped rosette + white ring cutout + inner solid disk + inner checkmark cutout
        path(
            fill = SolidColor(Color.Black),
            pathFillType = PathFillType.EvenOdd
        ) {
            val step = (2.0 * PI) / lobes
            val startAngle = -PI / 2.0 - step / 2.0
            moveTo(
                cx + (rValley * cos(startAngle)).toFloat(),
                cy + (rValley * sin(startAngle)).toFloat()
            )
            for (i in 0 until lobes) {
                val midAngle = -PI / 2.0 + i * step
                val endAngle = midAngle + step / 2.0
                quadTo(
                    cx + (rControl * cos(midAngle)).toFloat(),
                    cy + (rControl * sin(midAngle)).toFloat(),
                    cx + (rValley * cos(endAngle)).toFloat(),
                    cy + (rValley * sin(endAngle)).toFloat()
                )
            }
            close()

            // Outer ring cutout
            moveTo(cx + rCutOuter, cy)
            arcTo(rCutOuter, rCutOuter, 0f, isMoreThanHalf = false, isPositiveArc = true, cx - rCutOuter, cy)
            arcTo(rCutOuter, rCutOuter, 0f, isMoreThanHalf = false, isPositiveArc = true, cx + rCutOuter, cy)
            close()

            // Solid inner disk
            moveTo(cx + rCutInner, cy)
            arcTo(rCutInner, rCutInner, 0f, isMoreThanHalf = false, isPositiveArc = true, cx - rCutInner, cy)
            arcTo(rCutInner, rCutInner, 0f, isMoreThanHalf = false, isPositiveArc = true, cx + rCutInner, cy)
            close()

            // Bold rounded checkmark cutout inside inner disk
            moveTo(cx - 1.24f, cy - 0.34f)
            lineTo(cx - 0.35f, cy + 0.56f)
            lineTo(cx + 1.32f, cy - 1.44f)
            quadTo(cx + 1.94f, cy - 1.72f, cx + 2.12f, cy - 0.80f)
            lineTo(cx - 0.02f, cy + 1.88f)
            quadTo(cx - 0.35f, cy + 2.24f, cx - 0.68f, cy + 1.88f)
            lineTo(cx - 1.98f, cy + 0.38f)
            quadTo(cx - 2.30f, cy - 0.04f, cx - 1.24f, cy - 0.34f)
            close()
        }

        // Left angled ribbon tail
        path(fill = SolidColor(Color.Black)) {
            moveTo(7.70f, 16.90f)
            quadTo(9.10f, 17.65f, 10.55f, 17.85f)
            lineTo(9.05f, 21.55f)
            quadTo(8.85f, 22.05f, 8.35f, 22.02f)
            lineTo(6.95f, 21.82f)
            quadTo(6.50f, 21.74f, 6.28f, 21.30f)
            lineTo(5.88f, 20.42f)
            quadTo(5.72f, 20.06f, 5.92f, 19.65f)
            close()
        }

        // Right angled ribbon tail
        path(fill = SolidColor(Color.Black)) {
            moveTo(16.30f, 16.90f)
            lineTo(18.08f, 19.65f)
            quadTo(18.28f, 20.06f, 18.12f, 20.42f)
            lineTo(17.72f, 21.30f)
            quadTo(17.50f, 21.74f, 17.05f, 21.82f)
            lineTo(15.65f, 22.02f)
            quadTo(15.15f, 22.05f, 14.95f, 21.55f)
            lineTo(13.45f, 17.85f)
            quadTo(14.90f, 17.65f, 16.30f, 16.90f)
            close()
        }
    }.build()
}

@Composable
fun rememberProfileAvatarBitmap(photoPath: String?): ImageBitmap? {
    val context = LocalContext.current
    val bitmapState by produceState<ImageBitmap?>(initialValue = null, photoPath, context) {
        value = if (photoPath.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val bitmap: Bitmap? = when {
                        photoPath.startsWith("data:image/", ignoreCase = true) -> {
                            val base64Part = photoPath.substringAfter("base64,", "")
                            if (base64Part.isBlank()) {
                                null
                            } else {
                                val bytes = Base64.decode(base64Part, Base64.DEFAULT)
                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            }
                        }
                        photoPath.startsWith("content://") || photoPath.startsWith("file://") -> {
                            val uri = Uri.parse(photoPath)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                                val src = ImageDecoder.createSource(context.contentResolver, uri)
                                ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                                    val maxDim = maxOf(info.size.width, info.size.height).coerceAtLeast(1)
                                    if (maxDim > 768) {
                                        val ratio = 768f / maxDim
                                        decoder.setTargetSize(
                                            (info.size.width * ratio).roundToInt().coerceAtLeast(1),
                                            (info.size.height * ratio).roundToInt().coerceAtLeast(1)
                                        )
                                    }
                                }
                            } else {
                                context.contentResolver.openInputStream(uri)?.use { stream ->
                                    BitmapFactory.decodeStream(stream)
                                }
                            }
                        }
                        else -> {
                            val file = File(photoPath)
                            if (!file.exists()) {
                                null
                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                                val src = ImageDecoder.createSource(file)
                                ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                                    val maxDim = maxOf(info.size.width, info.size.height).coerceAtLeast(1)
                                    if (maxDim > 768) {
                                        val ratio = 768f / maxDim
                                        decoder.setTargetSize(
                                            (info.size.width * ratio).roundToInt().coerceAtLeast(1),
                                            (info.size.height * ratio).roundToInt().coerceAtLeast(1)
                                        )
                                    }
                                }
                            } else {
                                BitmapFactory.decodeFile(file.absolutePath)
                            }
                        }
                    }
                    bitmap?.asImageBitmap()
                }.getOrNull()
            }
        }
    }
    return bitmapState
}

internal val ProfileSilhouetteIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "ProfileSilhouette",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Solid head circle
        path(fill = SolidColor(Color.Black)) {
            val headR = 3.95f
            val headCy = 7.15f
            moveTo(12f + headR, headCy)
            arcTo(headR, headR, 0f, isMoreThanHalf = false, isPositiveArc = true, 12f - headR, headCy)
            arcTo(headR, headR, 0f, isMoreThanHalf = false, isPositiveArc = true, 12f + headR, headCy)
            close()
        }

        // Smooth curved torso & shoulders matching reference silhouette
        path(fill = SolidColor(Color.Black)) {
            moveTo(12f, 13.05f)
            curveTo(13.25f, 13.05f, 13.95f, 12.25f, 15.35f, 12.30f)
            curveTo(17.95f, 12.40f, 20.15f, 15.10f, 20.15f, 18.20f)
            curveTo(20.15f, 19.45f, 19.30f, 20.15f, 17.95f, 20.45f)
            curveTo(15.90f, 20.92f, 13.90f, 21.12f, 12f, 21.12f)
            curveTo(10.10f, 21.12f, 8.10f, 20.92f, 6.05f, 20.45f)
            curveTo(4.70f, 20.15f, 3.85f, 19.45f, 3.85f, 18.20f)
            curveTo(3.85f, 15.10f, 6.05f, 12.40f, 8.65f, 12.30f)
            curveTo(10.05f, 12.25f, 10.75f, 13.05f, 12f, 13.05f)
            close()
        }
    }.build()
}

enum class FitnessDockTab(
    val label: String,
    val icon: ImageVector,
    val testTag: String
) {
    SUMMARY("Summary", Icons.Outlined.DonutLarge, "dock_summary_tab"),
    WRITING("Writing", Icons.Outlined.EditNote, "dock_writing_tab"),
    SPEAKING("Speaking", Icons.Outlined.GraphicEq, "dock_speaking_tab"),
    AWARDS("Rewards", RewardsSealIcon, "dock_awards_tab"),
    PROFILE("Profile", ProfileSilhouetteIcon, "dock_profile_tab")
}

@Composable
fun FitnessFloatingBottomDock(
    selectedTab: FitnessDockTab,
    onSelect: (FitnessDockTab) -> Unit,
    isCompact: Boolean = false,
    profileInitial: String? = null,
    profilePhotoPath: String? = null,
    backdropLayer: GraphicsLayer? = null,
    backdropOriginProvider: () -> Offset = { Offset.Zero },
    modifier: Modifier = Modifier
) {
    val sound = LocalSoundFeedback.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val colorScheme = MaterialTheme.colorScheme
    val ieltsColors = MaterialTheme.ieltsColors
    val isDark = colorScheme.background.luminance() < 0.5f
    val dockContainerTint = if (isDark) {
        colorScheme.background.copy(alpha = 0.34f)
    } else {
        Color.White.copy(alpha = 0.68f)
    }
    val activeButtonBg = if (isDark) {
        Color.Black
    } else {
        Color.White
    }
    val activeLime = ieltsColors.dockActiveLime
    val inactiveTint = colorScheme.onBackground.copy(alpha = if (isDark) 0.78f else 0.68f)
    val profileBitmap = rememberProfileAvatarBitmap(profilePhotoPath)

    val tabs = FitnessDockTab.entries
    val selectedIndex = selectedTab.ordinal
    val currentSelectedTab by rememberUpdatedState(selectedTab)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val slidePosition = remember { Animatable(selectedIndex.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }
    var trackWidthPx by remember { mutableIntStateOf(0) }
    val dockPositionHolder = remember { object { var value: Offset? = null } }
    var lastHapticTabIndex by remember { mutableIntStateOf(selectedIndex) }

    val focusedIndex by remember {
        derivedStateOf {
            slidePosition.value.roundToInt().coerceIn(0, tabs.lastIndex)
        }
    }

    LaunchedEffect(selectedIndex, isDragging) {
        if (!isDragging) {
            lastHapticTabIndex = selectedIndex
            slidePosition.animateTo(
                targetValue = selectedIndex.toFloat(),
                animationSpec = spring(
                    dampingRatio = 0.86f,
                    stiffness = 320f
                )
            )
        }
    }

    val activeThumbScale = remember { Animatable(1f) }
    LaunchedEffect(isDragging) {
        activeThumbScale.animateTo(
            targetValue = if (isDragging) 1.045f else 1f,
            animationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = Spring.StiffnessMedium
            )
        )
    }

    val windowSpec = MaterialTheme.windowSpec
    val compactFractionState = androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isCompact) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.94f,
            stiffness = 220f
        ),
        label = "dock_scroll_compact"
    )
    // Keep layout dimensions constant so scrolling never triggers dock recomposition,
    // relayout, or AGSL LiquidGlassShaderCache rebuilds; shrink smoothly on the GPU.
    val dockPadding = windowSpec.dockInnerPadding
    val itemHeight = windowSpec.dockItemHeight
    val outerHorizontalPadding = if (windowSpec.isCompact) 16.dp else windowSpec.horizontalPadding
    val outerVerticalPadding = windowSpec.dockOuterVerticalPadding
    val maxDockWidth = windowSpec.dockMaxWidth
    val targetCompactScaleX = if (windowSpec.isCompact) 0.85f else 0.88f
    val targetCompactScaleY = if (windowSpec.isCompact) 0.78f else 0.82f
    val dockShape = CircleShape
    val thumbShape = CircleShape
    val glassFillBrush = remember(isDark) {
        if (isDark) {
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color.White.copy(alpha = 0.068f),
                    0.16f to Color.Transparent,
                    0.78f to Color.Black.copy(alpha = 0.03f),
                    0.96f to Color.Black.copy(alpha = 0.13f),
                    1.00f to Color.White.copy(alpha = 0.025f)
                )
            )
        } else {
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color.White.copy(alpha = 0.28f),
                    0.22f to Color.White.copy(alpha = 0.06f),
                    0.80f to Color.White.copy(alpha = 0.08f),
                    1.00f to Color.White.copy(alpha = 0.22f)
                )
            )
        }
    }
    val glassShaderCache = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            LiquidGlassShaderCache()
        } else {
            null
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                horizontal = outerHorizontalPadding,
                vertical = outerVerticalPadding
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .let {
                    if (maxDockWidth != Dp.Unspecified) {
                        it.widthIn(max = maxDockWidth)
                    } else {
                        it
                    }
                }
                .fillMaxWidth()
                .onGloballyPositioned { coords ->
                    dockPositionHolder.value = coords.positionInRoot()
                }
                .graphicsLayer {
                    val f = compactFractionState.value
                    val sx = 1f - (1f - targetCompactScaleX) * f
                    val sy = 1f - (1f - targetCompactScaleY) * f
                    scaleX = sx
                    scaleY = sy
                    translationY = (size.height * (1f - sy) * 0.5f) + (4.dp.toPx() * f)
                }
                .clip(dockShape)
        ) {
            if (backdropLayer != null) {
                Spacer(
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            clip = true
                            shape = dockShape
                            if (
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                glassShaderCache != null &&
                                size.width > 2f &&
                                size.height > 2f
                            ) {
                                val blurPx = 2.4.dp.toPx()
                                val bevelPx = minOf(10.dp.toPx(), size.height * 0.26f)
                                val dispersionPx = 1.4.dp.toPx()
                                renderEffect = glassShaderCache.obtainEffect(
                                    widthPx = size.width,
                                    heightPx = size.height,
                                    blurPx = blurPx,
                                    bevelPx = bevelPx,
                                    dispersionPx = dispersionPx
                                )
                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                val blurPx = 2.6.dp.toPx()
                                renderEffect = BlurEffect(
                                    radiusX = blurPx,
                                    radiusY = blurPx,
                                    edgeTreatment = TileMode.Clamp
                                )
                            }
                        }
                        .drawBehind {
                            val dockOrigin = dockPositionHolder.value ?: return@drawBehind
                            val relative = dockOrigin - backdropOriginProvider()
                            // 1:1 true spatial coordinate mapping so interior text & rings align across the glass border
                            translate(left = -relative.x, top = -relative.y) {
                                drawLayer(backdropLayer)
                            }
                        }
                )
            }

            Spacer(
                modifier = Modifier
                    .matchParentSize()
                    .background(dockContainerTint)
                    .background(brush = glassFillBrush)
            )

            val slotWidthDp = with(density) {
                if (trackWidthPx > 0) (trackWidthPx.toFloat() / tabs.size).toDp() else 0.dp
            }

                    val currentTrackWidthPx by androidx.compose.runtime.rememberUpdatedState(trackWidthPx)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = dockPadding, vertical = dockPadding)
                            .onSizeChanged { trackWidthPx = it.width }
                            .pointerInput(tabs.size) {
                                val maxIdx = (tabs.size - 1).toFloat()
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val initialWidth = currentTrackWidthPx
                                    if (initialWidth <= 0) return@awaitEachGesture
                                    val initialSlotWidth = initialWidth.toFloat() / tabs.size
                                    val downFraction = (down.position.x / initialSlotWidth) - 0.5f
                                    val grabStartThumb = slidePosition.value
                                    val grabbedActivePill = abs(downFraction - grabStartThumb) < 0.6f
                                    var lastX = down.position.x

                                    val dragStart = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                                        change.consume()
                                        lastX = change.position.x
                                    }
                                    if (dragStart != null) {
                                        isDragging = true
                                        val startSlotWidth = (currentTrackWidthPx.toFloat() / tabs.size).coerceAtLeast(1f)
                                        var latestFraction = if (grabbedActivePill) {
                                            (grabStartThumb + (lastX - down.position.x) / startSlotWidth)
                                                .coerceIn(0f, maxIdx)
                                        } else {
                                            ((lastX / startSlotWidth) - 0.5f).coerceIn(0f, maxIdx)
                                        }
                                        coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                                            slidePosition.snapTo(latestFraction)
                                        }
                                        lastHapticTabIndex = latestFraction.roundToInt()

                                        var completedUp = false
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val pointerChange = event.changes.firstOrNull { it.id == dragStart.id }
                                                ?: event.changes.firstOrNull()
                                                ?: break
                                            val liveSlotWidth = (currentTrackWidthPx.toFloat() / tabs.size).coerceAtLeast(1f)
                                            if (pointerChange.changedToUpIgnoreConsumed() || !pointerChange.pressed) {
                                                lastX = pointerChange.position.x
                                                pointerChange.consume()
                                                latestFraction = if (grabbedActivePill) {
                                                    (grabStartThumb + (lastX - down.position.x) / liveSlotWidth)
                                                        .coerceIn(0f, maxIdx)
                                                } else {
                                                    ((lastX / liveSlotWidth) - 0.5f).coerceIn(0f, maxIdx)
                                                }
                                                completedUp = true
                                                break
                                            }
                                            if (pointerChange.positionChanged()) {
                                                lastX = pointerChange.position.x
                                                pointerChange.consume()
                                                latestFraction = if (grabbedActivePill) {
                                                    (grabStartThumb + (lastX - down.position.x) / liveSlotWidth)
                                                        .coerceIn(0f, maxIdx)
                                                } else {
                                                    ((lastX / liveSlotWidth) - 0.5f).coerceIn(0f, maxIdx)
                                                }
                                                coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                    slidePosition.snapTo(latestFraction)
                                                }
                                                val crossedIdx = latestFraction.roundToInt().coerceIn(0, tabs.lastIndex)
                                                if (crossedIdx != lastHapticTabIndex) {
                                                    lastHapticTabIndex = crossedIdx
                                                    sound.playTabChange()
                                                }
                                            }
                                        }

                                        if (completedUp) {
                                            coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                slidePosition.snapTo(latestFraction)
                                            }
                                            val targetIndex = latestFraction.roundToInt().coerceIn(0, tabs.lastIndex)
                                            isDragging = false
                                            val targetTab = tabs[targetIndex]
                                            if (targetTab != currentSelectedTab) {
                                                sound.playTabChange()
                                                currentOnSelect(targetTab)
                                            }
                                        } else {
                                            isDragging = false
                                        }
                                    }
                                }
                            }
                    ) {
                        // Continuous GPU-translated pure black sliding pill button (zero reflection)
                        if (trackWidthPx > 0) {
                            val slotWidthPx = trackWidthPx.toFloat() / tabs.size
                            Box(
                                modifier = Modifier
                                    .width(slotWidthDp)
                                    .height(itemHeight)
                                    .graphicsLayer {
                                translationX = slidePosition.value * slotWidthPx
                                val lensScale = activeThumbScale.value
                                scaleX = lensScale
                                scaleY = lensScale
                            }
                            .clip(thumbShape)
                            .background(activeButtonBg.copy(alpha = if (isDark) 0.88f else 0.96f))
                            .then(
                                if (isDark) {
                                    Modifier
                                } else {
                                    Modifier.border(
                                        width = 0.75.dp,
                                        color = colorScheme.onBackground.copy(alpha = 0.10f),
                                        shape = thumbShape
                                    )
                                }
                            )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEachIndexed { index, tab ->
                        val isFocused = focusedIndex == index
                        val tint by animateColorAsState(
                            targetValue = if (isFocused) activeLime else inactiveTint,
                            animationSpec = tween(durationMillis = 150),
                            label = "dock_tint_${tab.name}"
                        )
                        val interactionSource = remember { MutableInteractionSource() }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(itemHeight)
                                .clip(thumbShape)
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = {
                                        sound.playTabChange()
                                        onSelect(tab)
                                    }
                                )
                                .testTag(tab.testTag),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                contentAlignment = Alignment.Center
                            ) {
                                if (tab == FitnessDockTab.PROFILE && profileBitmap != null) {
                                    val ringColor by animateColorAsState(
                                        targetValue = if (isFocused) activeLime else inactiveTint.copy(alpha = 0.72f),
                                        animationSpec = tween(durationMillis = 150),
                                        label = "dock_avatar_ring"
                                    )
                                    val gapColor = if (isFocused) activeButtonBg else dockContainerTint
                                    Box(
                                        modifier = Modifier
                                            .size(windowSpec.dockAvatarSize)
                                            .clip(CircleShape)
                                            .border(
                                                width = if (isFocused) 2.dp else 1.25.dp,
                                                color = ringColor,
                                                shape = CircleShape
                                            )
                                            .padding(2.5.dp)
                                            .background(gapColor, CircleShape)
                                            .padding(1.dp)
                                            .clip(CircleShape)
                                    ) {
                                        Image(
                                            bitmap = profileBitmap,
                                            contentDescription = tab.label,
                                            contentScale = ContentScale.Crop,
                                            filterQuality = FilterQuality.High,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                } else if (tab == FitnessDockTab.PROFILE && !profileInitial.isNullOrBlank()) {
                                    val innerLetterColor by animateColorAsState(
                                        targetValue = if (isFocused) activeButtonBg else colorScheme.surface,
                                        animationSpec = tween(durationMillis = 150),
                                        label = "dock_initial_letter"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(windowSpec.dockInitialBadgeSize)
                                            .clip(CircleShape)
                                            .background(tint),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = profileInitial,
                                            fontSize = windowSpec.dockInitialFontSize,
                                            lineHeight = windowSpec.dockInitialFontSize,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = innerLetterColor,
                                            maxLines = 1
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label,
                                        tint = tint,
                                        modifier = Modifier.size(windowSpec.dockIconSize)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Physically accurate Liquid Glass specular rim & circular shoulder glints
            Spacer(
                modifier = Modifier
                    .matchParentSize()
                    .drawWithCache {
                        val capRadius = size.height / 2f
                        val strokePx = 0.9.dp.toPx()
                        val inset = strokePx / 2f
                        val outerSize = Size(size.width - strokePx, size.height - strokePx)
                        val innerCorner = CornerRadius(
                            (capRadius - inset).coerceAtLeast(0f),
                            (capRadius - inset).coerceAtLeast(0f)
                        )

                        val bevelStrokePx = 1.6.dp.toPx()
                        val bevelInset = strokePx + bevelStrokePx / 2f
                        val bevelSize = Size(
                            (size.width - bevelInset * 2f).coerceAtLeast(0f),
                            (size.height - bevelInset * 2f).coerceAtLeast(0f)
                        )
                        val bevelCorner = CornerRadius(
                            (capRadius - bevelInset).coerceAtLeast(0f),
                            (capRadius - bevelInset).coerceAtLeast(0f)
                        )

                        val shoulderGlintStrokePx = 1.15.dp.toPx()
                        val shoulderGlintInset = shoulderGlintStrokePx / 2f
                        val shoulderGlintSize = Size(
                            (size.width - shoulderGlintStrokePx).coerceAtLeast(0f),
                            (size.height - shoulderGlintStrokePx).coerceAtLeast(0f)
                        )
                        val shoulderGlintCorner = CornerRadius(
                            (capRadius - shoulderGlintInset).coerceAtLeast(0f),
                            (capRadius - shoulderGlintInset).coerceAtLeast(0f)
                        )

                        val causticStrokePx = 2.4.dp.toPx()
                        val causticInset = causticStrokePx / 2f
                        val causticSize = Size(
                            (size.width - causticStrokePx).coerceAtLeast(0f),
                            (size.height - causticStrokePx).coerceAtLeast(0f)
                        )
                        val causticCorner = CornerRadius(
                            (capRadius - causticInset).coerceAtLeast(0f),
                            (capRadius - causticInset).coerceAtLeast(0f)
                        )

                        val topShoulderCenter = Offset(capRadius * 0.72f, inset)
                        val topShoulderRadius = (capRadius * 1.42f).coerceAtLeast(1f)
                        val bottomShoulderCenter = Offset(size.width - capRadius * 0.72f, size.height - inset)
                        val bottomShoulderRadius = (capRadius * 1.32f).coerceAtLeast(1f)

                        // Chromatic subtle caustic dispersion localized to circular end-cap shoulders
                        val topShoulderCausticBrush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.00f to Color.White.copy(alpha = if (isDark) 0.16f else 0.34f),
                                0.45f to ieltsColors.aiGlow.copy(alpha = if (isDark) 0.11f else 0.22f),
                                1.00f to Color.Transparent
                            ),
                            center = topShoulderCenter,
                            radius = topShoulderRadius
                        )
                        val bottomShoulderCausticBrush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.00f to Color.White.copy(alpha = if (isDark) 0.12f else 0.26f),
                                0.45f to colorScheme.primary.copy(alpha = if (isDark) 0.10f else 0.18f),
                                1.00f to Color.Transparent
                            ),
                            center = bottomShoulderCenter,
                            radius = bottomShoulderRadius
                        )

                        // Crisp inner bevel specular localized strictly to top lip & subtle bottom floor bounce
                        val innerLipBevelBrush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.00f to Color.White.copy(alpha = if (isDark) 0.24f else 0.56f),
                                0.18f to Color.Transparent,
                                0.84f to Color.Transparent,
                                1.00f to Color.White.copy(alpha = if (isDark) 0.11f else 0.28f)
                            ),
                            startY = 0f,
                            endY = size.height
                        )

                        // Continuous vertical Fresnel rim: overhead ridge -> quiet 9/3 o'clock poles -> floor bounce
                        val verticalFresnelRimBrush = if (isDark) {
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.00f to Color.White.copy(alpha = 0.44f),
                                    0.24f to Color.White.copy(alpha = 0.14f),
                                    0.50f to Color.White.copy(alpha = 0.06f),
                                    0.78f to Color.White.copy(alpha = 0.12f),
                                    1.00f to Color.White.copy(alpha = 0.28f)
                                ),
                                startY = 0f,
                                endY = size.height
                            )
                        } else {
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.00f to Color.White.copy(alpha = 0.92f),
                                    0.32f to colorScheme.onBackground.copy(alpha = 0.10f),
                                    0.70f to colorScheme.onBackground.copy(alpha = 0.12f),
                                    1.00f to colorScheme.onBackground.copy(alpha = 0.18f)
                                ),
                                startY = 0f,
                                endY = size.height
                            )
                        }

                        // Directional circular shoulder glints anchored at true cap radius R = height / 2
                        val topLeftShoulderGlint = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.00f to Color.White.copy(alpha = if (isDark) 0.58f else 0.90f),
                                0.48f to Color.White.copy(alpha = if (isDark) 0.22f else 0.42f),
                                1.00f to Color.Transparent
                            ),
                            center = topShoulderCenter,
                            radius = topShoulderRadius
                        )
                        val bottomRightShoulderGlint = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.00f to Color.White.copy(alpha = if (isDark) 0.42f else 0.72f),
                                0.48f to Color.White.copy(alpha = if (isDark) 0.15f else 0.30f),
                                1.00f to Color.Transparent
                            ),
                            center = bottomShoulderCenter,
                            radius = bottomShoulderRadius
                        )

                        onDrawBehind {
                            drawRoundRect(
                                brush = topShoulderCausticBrush,
                                topLeft = Offset(causticInset, causticInset),
                                size = causticSize,
                                cornerRadius = causticCorner,
                                style = Stroke(width = causticStrokePx)
                            )
                            drawRoundRect(
                                brush = bottomShoulderCausticBrush,
                                topLeft = Offset(causticInset, causticInset),
                                size = causticSize,
                                cornerRadius = causticCorner,
                                style = Stroke(width = causticStrokePx)
                            )
                            drawRoundRect(
                                brush = innerLipBevelBrush,
                                topLeft = Offset(bevelInset, bevelInset),
                                size = bevelSize,
                                cornerRadius = bevelCorner,
                                style = Stroke(width = bevelStrokePx)
                            )
                            drawRoundRect(
                                brush = verticalFresnelRimBrush,
                                topLeft = Offset(inset, inset),
                                size = outerSize,
                                cornerRadius = innerCorner,
                                style = Stroke(width = strokePx)
                            )
                            drawRoundRect(
                                brush = topLeftShoulderGlint,
                                topLeft = Offset(shoulderGlintInset, shoulderGlintInset),
                                size = shoulderGlintSize,
                                cornerRadius = shoulderGlintCorner,
                                style = Stroke(width = shoulderGlintStrokePx)
                            )
                            drawRoundRect(
                                brush = bottomRightShoulderGlint,
                                topLeft = Offset(shoulderGlintInset, shoulderGlintInset),
                                size = shoulderGlintSize,
                                cornerRadius = shoulderGlintCorner,
                                style = Stroke(width = shoulderGlintStrokePx)
                            )
                        }
                    }
            )
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class LiquidGlassShaderCache {
    private val shader = RuntimeShader(LIQUID_GLASS_AGSL)
    private var cachedWidth = -1f
    private var cachedHeight = -1f
    private var cachedBlurPx = -1f
    private var cachedBevelPx = -1f
    private var cachedEffect: androidx.compose.ui.graphics.RenderEffect? = null

    fun obtainEffect(
        widthPx: Float,
        heightPx: Float,
        blurPx: Float,
        bevelPx: Float,
        dispersionPx: Float
    ): androidx.compose.ui.graphics.RenderEffect {
        val existing = cachedEffect
        if (
            existing != null &&
            abs(widthPx - cachedWidth) < 0.5f &&
            abs(heightPx - cachedHeight) < 0.5f &&
            abs(blurPx - cachedBlurPx) < 0.25f &&
            abs(bevelPx - cachedBevelPx) < 0.25f
        ) {
            return existing
        }
        shader.setFloatUniform("uSize", widthPx, heightPx)
        shader.setFloatUniform("uBevelPx", bevelPx)
        shader.setFloatUniform("uDispersionPx", dispersionPx)
        val blurEffect = AndroidRenderEffect.createBlurEffect(
            blurPx,
            blurPx,
            Shader.TileMode.CLAMP
        )
        val refractionEffect = AndroidRenderEffect.createRuntimeShaderEffect(
            shader,
            "backdrop"
        )
        val chained = AndroidRenderEffect.createChainEffect(refractionEffect, blurEffect)
            .asComposeRenderEffect()
        cachedWidth = widthPx
        cachedHeight = heightPx
        cachedBlurPx = blurPx
        cachedBevelPx = bevelPx
        cachedEffect = chained
        return chained
    }
}

private const val LIQUID_GLASS_AGSL = """
uniform shader backdrop;
uniform float2 uSize;
uniform float uBevelPx;
uniform float uDispersionPx;

half4 main(float2 fragCoord) {
    float2 halfSize = uSize * 0.5;
    float r = halfSize.y;
    float2 p = fragCoord - halfSize;
    float2 q = abs(p) - float2(max(halfSize.x - r, 0.0), 0.0);
    float sdf = length(max(q, float2(0.0, 0.0))) + min(max(q.x, q.y), 0.0) - r;

    float2 gDir = q.x > 0.0 ? max(q, float2(0.0, 0.0)) : float2(0.0, q.y > 0.0 ? 1.0 : 0.0);
    float2 normalOut = float2(0.0, p.y >= 0.0 ? 1.0 : -1.0);
    float gLen = length(gDir);
    if (gLen > 0.0001) {
        normalOut = (gDir / gLen) * float2(p.x >= 0.0 ? 1.0 : -1.0, p.y >= 0.0 ? 1.0 : -1.0);
    }

    // Keep interior 1:1 unshifted so underlying text & rings align across boundaries;
    // curve rays strictly inside the outer glass meniscus bevel.
    float bevel = max(uBevelPx, 1.0);
    float edgeT = clamp((bevel + sdf) / bevel, 0.0, 1.0);
    float lensCurve = edgeT * edgeT * (3.0 - 2.0 * edgeT);
    float shift = lensCurve * lensCurve * (bevel * 0.42);

    float2 maxCoord = max(uSize - float2(0.5, 0.5), float2(0.5, 0.5));
    float2 baseUv = clamp(fragCoord - normalOut * shift, float2(0.5, 0.5), maxCoord);
    float disp = lensCurve * uDispersionPx;
    float2 uvR = clamp(baseUv - normalOut * disp, float2(0.5, 0.5), maxCoord);
    float2 uvB = clamp(baseUv + normalOut * disp, float2(0.5, 0.5), maxCoord);

    half4 sampleG = backdrop.eval(baseUv);
    half4 sampleR = backdrop.eval(uvR);
    half4 sampleB = backdrop.eval(uvB);

    float caustic = lensCurve * lensCurve * lensCurve * 0.14;
    half3 rgb = clamp(
        half3(sampleR.r, sampleG.g, sampleB.b) + sampleG.rgb * half(caustic),
        half3(0.0, 0.0, 0.0),
        half3(1.0, 1.0, 1.0)
    );
    return half4(rgb, sampleG.a);
}
"""
