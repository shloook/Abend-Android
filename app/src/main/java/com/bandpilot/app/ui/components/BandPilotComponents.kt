package com.bandpilot.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bandpilot.app.audio.LocalSoundFeedback
import com.bandpilot.app.data.local.UserEntitlementState
import com.bandpilot.app.data.remote.BandScoreMath
import com.bandpilot.app.ui.theme.bandScoreColor
import com.bandpilot.app.ui.theme.ieltsColors
import com.bandpilot.app.ui.theme.windowSpec
import com.bandpilot.app.ui.theme.withTabularNums
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

fun Modifier.pressableScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.980f,
    enabled: Boolean = true
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.56f,
            stiffness = 520f
        ),
        label = "press_scale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun BandPilotButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(14.dp),
    colors: ButtonColors = ButtonDefaults.buttonColors(
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary
    ),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    pressedScale: Float = 0.955f,
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        modifier = modifier.pressableScale(
            interactionSource = interactionSource,
            pressedScale = pressedScale,
            enabled = enabled
        ),
        enabled = enabled,
        shape = shape,
        colors = colors,
        contentPadding = contentPadding,
        interactionSource = interactionSource,
        content = content
    )
}

@Composable
fun BandPilotOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(12.dp),
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurface
    ),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    pressedScale: Float = 0.955f,
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.pressableScale(
            interactionSource = interactionSource,
            pressedScale = pressedScale,
            enabled = enabled
        ),
        enabled = enabled,
        shape = shape,
        colors = colors,
        border = border,
        contentPadding = contentPadding,
        interactionSource = interactionSource,
        content = content
    )
}

@Composable
fun BandPilotTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: androidx.compose.ui.graphics.Shape = ButtonDefaults.textShape,
    colors: ButtonColors = ButtonDefaults.textButtonColors(),
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    pressedScale: Float = 0.945f,
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    TextButton(
        onClick = onClick,
        modifier = modifier.pressableScale(
            interactionSource = interactionSource,
            pressedScale = pressedScale,
            enabled = enabled
        ),
        enabled = enabled,
        shape = shape,
        colors = colors,
        contentPadding = contentPadding,
        interactionSource = interactionSource,
        content = content
    )
}

@Composable
fun BandPilotIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: IconButtonColors = IconButtonDefaults.iconButtonColors(),
    pressedScale: Float = 0.90f,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    IconButton(
        onClick = onClick,
        modifier = modifier.pressableScale(
            interactionSource = interactionSource,
            pressedScale = pressedScale,
            enabled = enabled
        ),
        enabled = enabled,
        colors = colors,
        interactionSource = interactionSource,
        content = content
    )
}

@Composable
fun TimedTestRecoveryCard(
    message: String,
    canResumeTimer: Boolean,
    onRetryServer: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ieltsColors = MaterialTheme.ieltsColors
    Surface(
        color = ieltsColors.highlightGrammarBg,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, ieltsColors.bandLow.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CloudOff,
                    contentDescription = null,
                    tint = ieltsColors.bandLow,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(18.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "Your response & progress are saved safely",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BandPilotButton(
                    onClick = onRetryServer,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ieltsColors.bandLow,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = "Retry Server",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
                BandPilotOutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Text(
                        text = if (canResumeTimer) "Resume Timer" else "Keep Editing",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun FitnessBackButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    contentDescription: String = "Back",
    modifier: Modifier = Modifier
) {
    val sound = LocalSoundFeedback.current
    val windowSpec = MaterialTheme.windowSpec
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .size(windowSpec.backButtonSize)
            .pressableScale(interactionSource, pressedScale = 0.92f)
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    sound.playTabChange()
                    onClick()
                }
            ),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = CircleShape
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(windowSpec.backIconSize)
            )
        }
    }
}

@Composable
fun BandScoreRing(
    bandScore: Double?,
    modifier: Modifier = Modifier,
    size: Dp = 80.dp,
    strokeWidth: Dp = 6.5.dp
) {
    val ieltsColors = MaterialTheme.ieltsColors
    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    val targetProgress = ((bandScore ?: 0.0) / 9.0).toFloat().coerceIn(0f, 1f)
    var didAnimate by rememberSaveable { mutableStateOf(false) }
    val animatedProgress = remember { Animatable(if (didAnimate) targetProgress else 0f) }

    LaunchedEffect(targetProgress) {
        if (!didAnimate || animatedProgress.value != targetProgress) {
            animatedProgress.animateTo(
                targetValue = targetProgress,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessVeryLow
                )
            )
            didAnimate = true
        }
    }

    val label = bandScore?.let { BandScoreMath.formatBand(it) } ?: "—"
    val targetAccent = if (bandScore != null) {
        bandScoreColor(bandScore)
    } else {
        ieltsColors.borderSubtle
    }
    val accentColor by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(420),
        label = "ring_accent"
    )
    val glowColor = if (bandScore != null) ieltsColors.aiGlow else primaryColor

    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Band score $label" },
        contentAlignment = Alignment.Center
    ) {
        Spacer(
            modifier = Modifier
                .size(size)
                .drawWithCache {
                    val strokePx = strokeWidth.toPx()
                    val inset = strokePx / 2f
                    val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
                    val arcStroke = Stroke(width = strokePx, cap = StrokeCap.Round)
                    val sweepBrush = Brush.sweepGradient(
                        colors = listOf(accentColor, ieltsColors.aiGlow, accentColor)
                    )
                    onDrawBehind {
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = arcStroke
                        )
                        val sweep = 360f * animatedProgress.value
                        if (bandScore != null && sweep > 0.5f) {
                            drawArc(
                                brush = sweepBrush,
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = arcStroke
                            )
                        }
                    }
                }
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleLarge.withTabularNums(),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun HeroBandScoreRing(
    bandScore: Double?,
    modifier: Modifier = Modifier,
    topLabel: String = "BAND SCORE",
    size: Dp = 168.dp,
    strokeWidth: Dp = 14.dp
) {
    val ieltsColors = MaterialTheme.ieltsColors
    val primaryColor = MaterialTheme.colorScheme.primary
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val targetProgress = ((bandScore ?: 0.0) / 9.0).toFloat().coerceIn(0f, 1f)
    var didAnimate by rememberSaveable { mutableStateOf(false) }
    val animatedProgress = remember { Animatable(if (didAnimate) targetProgress else 0f) }

    LaunchedEffect(targetProgress) {
        if (!didAnimate || animatedProgress.value != targetProgress) {
            animatedProgress.animateTo(
                targetValue = targetProgress,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessVeryLow
                )
            )
            didAnimate = true
        }
    }

    val scoreLabel = bandScore?.let { BandScoreMath.formatBand(it) } ?: "—"
    val targetAccent = if (bandScore != null) bandScoreColor(bandScore) else primaryColor
    val accentColor by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(420),
        label = "hero_ring_accent"
    )
    val trackColor = accentColor.copy(alpha = if (isDark) 0.14f else 0.12f)
    val glowColor = if (bandScore != null) accentColor else ieltsColors.aiGlow

    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Estimated Band score $scoreLabel" },
        contentAlignment = Alignment.Center
    ) {
        Spacer(
            modifier = Modifier
                .size(size)
                .drawWithCache {
                    val strokePx = strokeWidth.toPx()
                    val inset = strokePx / 2f
                    val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
                    val arcStroke = Stroke(width = strokePx, cap = StrokeCap.Round)
                    val sweepBrush = Brush.sweepGradient(
                        colors = listOf(accentColor, ieltsColors.aiGlow, accentColor)
                    )

                    onDrawBehind {
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = arcStroke
                        )

                        val sweep = 360f * animatedProgress.value
                        if (bandScore != null && sweep > 0.5f) {
                            drawArc(
                                brush = sweepBrush,
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = arcStroke
                            )
                        }
                    }
                }
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = topLabel,
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = 1.4.sp,
                color = ieltsColors.textMuted
            )
            Text(
                text = scoreLabel,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = when {
                        size >= 196.dp -> 62.sp
                        size >= 156.dp -> 52.sp
                        else -> 44.sp
                    },
                    lineHeight = when {
                        size >= 196.dp -> 66.sp
                        size >= 156.dp -> 56.sp
                        else -> 48.sp
                    }
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun CriterionRingCard(
    title: String,
    score: Double?,
    ringColor: Color,
    modifier: Modifier = Modifier,
    caption: String? = null,
    isSelected: Boolean = false,
    ringSize: Dp = MaterialTheme.windowSpec.criterionRingSize,
    onClick: (() -> Unit)? = null,
    staggerIndex: Int = 0,
    entranceKey: Any = Unit,
    animateEntrance: Boolean = true,
    onEntranceFinished: (() -> Unit)? = null
) {
    val ieltsColors = MaterialTheme.ieltsColors
    val density = LocalDensity.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val targetProgress = ((score ?: 0.0) / 9.0).toFloat().coerceIn(0f, 1f)
    val latestTargetProgress by androidx.compose.runtime.rememberUpdatedState(targetProgress)
    val initialOffsetPx = with(density) { 12.dp.toPx() }
    var entranceSettled by remember(entranceKey) { mutableStateOf(!animateEntrance) }

    val animatedProgress = remember(entranceKey) { Animatable(if (animateEntrance) 0f else targetProgress) }
    val cardScale = remember(entranceKey) { Animatable(if (animateEntrance) 0.91f else 1f) }
    val ringScale = remember(entranceKey) { Animatable(if (animateEntrance) 0.78f else 1f) }
    val cardAlpha = remember(entranceKey) { Animatable(if (animateEntrance) 0f else 1f) }
    val cardOffsetY = remember(entranceKey) { Animatable(if (animateEntrance) initialOffsetPx else 0f) }

    LaunchedEffect(entranceKey) {
        if (!entranceSettled && animateEntrance) {
            try {
                delay(35L + staggerIndex.coerceIn(0, 6) * 50L)
                coroutineScope {
                    launch { cardAlpha.animateTo(1f, tween(durationMillis = 220, easing = FastOutSlowInEasing)) }
                    launch {
                        cardOffsetY.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    }
                    launch {
                        cardScale.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = 0.78f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    }
                    launch {
                        ringScale.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = 0.74f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    }
                    launch {
                        animatedProgress.animateTo(
                            targetValue = latestTargetProgress,
                            animationSpec = spring(
                                dampingRatio = 0.84f,
                                stiffness = Spring.StiffnessLow
                            )
                        )
                    }
                }
                entranceSettled = true
                onEntranceFinished?.invoke()
            } finally {
                withContext(NonCancellable) {
                    if (!entranceSettled) {
                        cardAlpha.snapTo(1f)
                        cardScale.snapTo(1f)
                        ringScale.snapTo(1f)
                        cardOffsetY.snapTo(0f)
                        animatedProgress.snapTo(latestTargetProgress)
                        entranceSettled = true
                        onEntranceFinished?.invoke()
                    }
                }
            }
        } else {
            cardScale.snapTo(1f)
            ringScale.snapTo(1f)
            cardAlpha.snapTo(1f)
            cardOffsetY.snapTo(0f)
            animatedProgress.snapTo(latestTargetProgress)
            entranceSettled = true
        }
    }

    LaunchedEffect(targetProgress, entranceKey, entranceSettled) {
        if (entranceSettled && abs(animatedProgress.value - targetProgress) > 0.002f) {
            coroutineScope {
                launch {
                    ringScale.animateTo(
                        targetValue = 1.07f,
                        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f)
                    )
                    ringScale.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(dampingRatio = 0.76f, stiffness = 300f)
                    )
                }
                launch {
                    animatedProgress.animateTo(
                        targetValue = targetProgress,
                        animationSpec = spring(
                            dampingRatio = 0.82f,
                            stiffness = Spring.StiffnessLow
                        )
                    )
                }
            }
        }
    }

    val scoreLabel = score?.let { BandScoreMath.formatBand(it) } ?: "—"
    val displayScoreLabel = if (score == null) {
        "—"
    } else if (abs(animatedProgress.value - targetProgress) < 0.008f) {
        scoreLabel
    } else {
        BandScoreMath.formatBand((animatedProgress.value * 9.0).coerceIn(0.0, 9.0))
    }
    val trackColor = ringColor.copy(alpha = if (isDark) 0.16f else 0.14f)
    val cardBg by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.surfaceVariant else ieltsColors.fogCard,
        animationSpec = tween(220),
        label = "criterion_card_bg"
    )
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
    val interactionSource = remember { MutableInteractionSource() }
    val cardShape = RoundedCornerShape(18.dp)

    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = cardScale.value
                scaleY = cardScale.value
                alpha = cardAlpha.value
                translationY = cardOffsetY.value
            }
            .let { base ->
                if (onClick != null) {
                    base
                        .pressableScale(interactionSource)
                        .clip(cardShape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Button,
                            onClick = onClick
                        )
                } else {
                    base
                }
            }
            .semantics { contentDescription = "$title score $scoreLabel" },
        color = cardBg,
        shape = cardShape
    ) {
        Column(
            modifier = colModifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val criterionStrokeDp = MaterialTheme.windowSpec.criterionStroke
            Box(
                modifier = Modifier
                    .size(ringSize)
                    .graphicsLayer {
                        val s = ringScale.value
                        scaleX = s
                        scaleY = s
                    },
                contentAlignment = Alignment.Center
            ) {
                Spacer(
                    modifier = Modifier
                        .size(ringSize)
                        .drawWithCache {
                            val strokePx = criterionStrokeDp.toPx()
                            val inset = strokePx / 2f
                            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
                            val arcStroke = Stroke(width = strokePx, cap = StrokeCap.Round)

                            onDrawBehind {
                                drawArc(
                                    color = trackColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = arcSize,
                                    style = arcStroke
                                )

                                val sweep = 360f * animatedProgress.value
                                if (score != null && sweep > 0.5f) {
                                    drawArc(
                                        color = ringColor,
                                        startAngle = -90f,
                                        sweepAngle = sweep,
                                        useCenter = false,
                                        topLeft = Offset(inset, inset),
                                        size = arcSize,
                                        style = arcStroke
                                    )
                                }
                            }
                        }
                )
                Text(
                    text = displayScoreLabel,
                    style = MaterialTheme.typography.titleLarge.withTabularNums(),
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (caption != null) {
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (score != null) ringColor else ieltsColors.textMuted,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

data class CriterionRingMetric(
    val key: String,
    val title: String,
    val score: Double?,
    val ringColor: Color,
    val caption: String? = null
)

@Composable
fun CriteriaRingsGrid(
    metrics: List<CriterionRingMetric>,
    modifier: Modifier = Modifier,
    selectedKey: String? = null,
    columns: Int = MaterialTheme.windowSpec.criteriaColumns,
    ringSize: Dp = MaterialTheme.windowSpec.criterionRingSize,
    gap: Dp = MaterialTheme.windowSpec.gridGap,
    entranceKey: Any = Unit,
    shouldAnimateMetric: (String) -> Boolean = { true },
    onMetricAnimated: ((String) -> Unit)? = null,
    onSelectMetric: ((CriterionRingMetric) -> Unit)? = null
) {
    val safeCols = columns.coerceAtLeast(1)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        metrics.chunked(safeCols).forEachIndexed { rowIndex, rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap)
            ) {
                rowItems.forEachIndexed { colIndex, metric ->
                    val index = rowIndex * safeCols + colIndex
                    CriterionRingCard(
                        title = metric.title,
                        score = metric.score,
                        ringColor = metric.ringColor,
                        caption = metric.caption,
                        isSelected = selectedKey != null && selectedKey == metric.key,
                        ringSize = ringSize,
                        onClick = onSelectMetric?.let { callback -> { callback(metric) } },
                        staggerIndex = index,
                        entranceKey = entranceKey,
                        animateEntrance = shouldAnimateMetric(metric.key),
                        onEntranceFinished = onMetricAnimated?.let { cb -> { cb(metric.key) } },
                        modifier = Modifier.weight(1f)
                    )
                }
                val emptySlots = safeCols - rowItems.size
                repeat(emptySlots) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun MiniProgressRing(
    progress: Float,
    color: Color,
    centerText: String,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    strokeWidth: Dp = 4.5.dp
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val clamped = progress.coerceIn(0f, 1f)
    var didAnimate by rememberSaveable(centerText) { mutableStateOf(false) }
    val animatedProgress = remember { Animatable(if (didAnimate) clamped else 0f) }

    LaunchedEffect(clamped) {
        if (!didAnimate || abs(animatedProgress.value - clamped) > 0.002f) {
            animatedProgress.animateTo(
                targetValue = clamped,
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
            )
            didAnimate = true
        }
    }

    val trackColor = color.copy(alpha = if (isDark) 0.16f else 0.14f)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Spacer(
            modifier = Modifier
                .size(size)
                .drawWithCache {
                    val strokePx = strokeWidth.toPx()
                    val inset = strokePx / 2f
                    val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
                    val arcStroke = Stroke(width = strokePx, cap = StrokeCap.Round)
                    onDrawBehind {
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = arcStroke
                        )
                        val sweep = 360f * animatedProgress.value
                        if (sweep > 0.5f) {
                            drawArc(
                                color = color,
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = arcStroke
                            )
                        }
                    }
                }
        )
        Text(
            text = centerText,
            style = MaterialTheme.typography.labelMedium.withTabularNums(),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
fun BandPilotSegmentedTabs(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val sound = LocalSoundFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val count = labels.size.coerceAtLeast(1)
    val glassTrack = MaterialTheme.ieltsColors.fogCard
    val thumbColor = MaterialTheme.colorScheme.background
    val density = LocalDensity.current
    val tabHeight = MaterialTheme.windowSpec.segmentedTabHeight

    var isDragging by remember { mutableStateOf(false) }
    val slidePosition = remember { Animatable(selectedIndex.coerceIn(0, count - 1).toFloat()) }
    val thumbLensScale = remember { Animatable(1f) }
    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    val currentOnSelect by rememberUpdatedState(onSelect)

    val focusedIndex by remember(count) {
        derivedStateOf {
            slidePosition.value.roundToInt().coerceIn(0, count - 1)
        }
    }

    LaunchedEffect(selectedIndex, isDragging) {
        if (!isDragging) {
            slidePosition.animateTo(
                targetValue = selectedIndex.coerceIn(0, count - 1).toFloat(),
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 340f)
            )
        }
    }

    LaunchedEffect(isDragging) {
        thumbLensScale.animateTo(
            targetValue = if (isDragging) 1.035f else 1f,
            animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium)
        )
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(tabHeight),
        color = glassTrack,
        shape = RoundedCornerShape(18.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
        ) {
            val tabWidth = maxWidth / count
            val tabWidthPx = with(density) { tabWidth.toPx() }.coerceAtLeast(1f)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .pointerInput(count, tabWidthPx) {
                        val maxIdx = (count - 1).toFloat()
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val downFraction = (down.position.x / tabWidthPx) - 0.5f
                            val grabStartThumb = slidePosition.value
                            val grabbedActiveThumb = abs(downFraction - grabStartThumb) < 0.6f
                            var lastX = down.position.x

                            val dragStart = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                                change.consume()
                                lastX = change.position.x
                            }
                            if (dragStart != null) {
                                isDragging = true
                                var latestFraction = if (grabbedActiveThumb) {
                                    (grabStartThumb + (lastX - down.position.x) / tabWidthPx)
                                        .coerceIn(0f, maxIdx)
                                } else {
                                    ((lastX / tabWidthPx) - 0.5f).coerceIn(0f, maxIdx)
                                }
                                coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                                    slidePosition.snapTo(latestFraction)
                                }

                                var completedUp = false
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pointerChange = event.changes.firstOrNull { it.id == dragStart.id }
                                        ?: event.changes.firstOrNull()
                                        ?: break
                                    if (pointerChange.changedToUpIgnoreConsumed() || !pointerChange.pressed) {
                                        lastX = pointerChange.position.x
                                        pointerChange.consume()
                                        latestFraction = if (grabbedActiveThumb) {
                                            (grabStartThumb + (lastX - down.position.x) / tabWidthPx)
                                                .coerceIn(0f, maxIdx)
                                        } else {
                                            ((lastX / tabWidthPx) - 0.5f).coerceIn(0f, maxIdx)
                                        }
                                        completedUp = true
                                        break
                                    }
                                    if (pointerChange.positionChanged()) {
                                        lastX = pointerChange.position.x
                                        pointerChange.consume()
                                        latestFraction = if (grabbedActiveThumb) {
                                            (grabStartThumb + (lastX - down.position.x) / tabWidthPx)
                                                .coerceIn(0f, maxIdx)
                                        } else {
                                            ((lastX / tabWidthPx) - 0.5f).coerceIn(0f, maxIdx)
                                        }
                                        coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                                            slidePosition.snapTo(latestFraction)
                                        }
                                    }
                                }

                                if (completedUp) {
                                    coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                                        slidePosition.snapTo(latestFraction)
                                    }
                                    val targetIndex = latestFraction.roundToInt().coerceIn(0, count - 1)
                                    isDragging = false
                                    if (targetIndex != currentSelectedIndex) {
                                        sound.playTabChange()
                                        currentOnSelect(targetIndex)
                                    }
                                } else {
                                    isDragging = false
                                }
                            }
                        }
                    }
            ) {
                Surface(
                    modifier = Modifier
                        .graphicsLayer {
                            translationX = slidePosition.value * tabWidthPx
                            val s = thumbLensScale.value
                            scaleX = s
                            scaleY = s
                        }
                        .width(tabWidth)
                        .fillMaxHeight(),
                    shape = RoundedCornerShape(14.dp),
                    color = thumbColor
                ) {}

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                ) {
                    labels.forEachIndexed { index, label ->
                        val selected = index == focusedIndex
                        val interactionSource = remember { MutableInteractionSource() }
                        val textColor by animateColorAsState(
                            targetValue = if (selected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = tween(180),
                            label = "tab_text_$index"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = {
                                        if (index != selectedIndex) {
                                            sound.playTabChange()
                                            onSelect(index)
                                        }
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.withTabularNums(),
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CountdownPill(
    remainingSeconds: Int,
    isRunning: Boolean,
    modifier: Modifier = Modifier,
    prefix: String? = null
) {
    val ieltsColors = MaterialTheme.ieltsColors
    val isExpired = remainingSeconds <= 0
    val isUrgent = remainingSeconds in 1..59

    val targetBg: Color
    val targetText: Color

    when {
        isExpired -> {
            targetBg = ieltsColors.highlightGrammarBg
            targetText = ieltsColors.bandLow
        }
        isRunning || remainingSeconds in 1..119 -> {
            targetBg = ieltsColors.highlightCohesionBg
            targetText = ieltsColors.bandMid
        }
        else -> {
            targetBg = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
            targetText = MaterialTheme.colorScheme.onSurface
        }
    }

    val bgColor by animateColorAsState(targetBg, tween(250), label = "timer_bg")
    val contentColor by animateColorAsState(targetText, tween(250), label = "timer_fg")

    val pulseTransition = rememberInfiniteTransition(label = "timer_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isRunning && isUrgent) 0.55f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(650, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "timer_alpha"
    )

    val formattedTime = BandScoreMath.formatTimerSeconds(remainingSeconds)
    val label = if (prefix != null) "$prefix · $formattedTime" else formattedTime

    Surface(
        modifier = modifier
            .graphicsLayer { alpha = pulseAlpha }
            .semantics { contentDescription = "Timer $label" },
        color = bgColor,
        shape = RoundedCornerShape(20.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.withTabularNums(),
            color = contentColor,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
fun AudioPulseVisualizer(
    isListening: Boolean,
    rmsLevelProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val ieltsColors = MaterialTheme.ieltsColors
    val activeBarColor = ieltsColors.aiGlow
    val primaryColor = MaterialTheme.colorScheme.primary
    val idleBarColor = ieltsColors.borderSubtle
    val containerBg = ieltsColors.fogCard

    val infiniteTransition = rememberInfiniteTransition(label = "audio_wave")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    val smoothedRms by animateFloatAsState(
        targetValue = if (isListening) rmsLevelProvider().coerceIn(0.16f, 1f) else 0.12f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "rms_smooth"
    )

    val barCount = 22
    val visualizerHeight = MaterialTheme.windowSpec.audioVisualizerHeight
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(visualizerHeight),
        color = containerBg,
        shape = RoundedCornerShape(18.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(visualizerHeight)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            if (isListening) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(activeBarColor.copy(alpha = 0.15f), Color.Transparent),
                        center = center,
                        radius = size.width * 0.5f
                    ),
                    radius = size.width * 0.5f,
                    center = center
                )
            }

            val barWidth = (size.width / (barCount * 2.15f)).coerceAtLeast(3.dp.toPx())
            val gap = (size.width - barCount * barWidth) / (barCount - 1).coerceAtLeast(1)
            val centerY = size.height / 2f

            for (index in 0 until barCount) {
                val centerWeight = 1f - (abs(index - (barCount - 1) / 2f) / (barCount / 2f)) * 0.42f
                val wave = if (isListening) {
                    0.35f + 0.65f * abs(sin(phase + index * 0.52f))
                } else {
                    0.24f + 0.16f * abs(sin(phase * 0.6f + index * 0.4f))
                }
                val barHeight = (size.height * smoothedRms * wave * centerWeight)
                    .coerceIn(3.dp.toPx(), size.height)
                val x = index * (barWidth + gap)
                val y = centerY - barHeight / 2f
                val barBrush = if (isListening) {
                    Brush.verticalGradient(listOf(activeBarColor, primaryColor))
                } else {
                    Brush.verticalGradient(listOf(idleBarColor, idleBarColor))
                }
                drawRoundRect(
                    brush = barBrush,
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }
    }
}

@Composable
fun FreeMockStatusBadge(
    hasExamPass: Boolean,
    remainingFreeMocks: Int,
    modifier: Modifier = Modifier
) {
    val ieltsColors = MaterialTheme.ieltsColors
    val openAccess = !UserEntitlementState.MODULE_PAYWALL_ENABLED
    val isAvailable = openAccess || hasExamPass || remainingFreeMocks > 0
    val bgColor = if (isAvailable) ieltsColors.highlightVocabBg else ieltsColors.highlightCohesionBg
    val textColor = if (isAvailable) ieltsColors.bandHigh else ieltsColors.bandMid
    val text = when {
        hasExamPass -> "Exam Pass"
        openAccess -> "All Active"
        remainingFreeMocks == 2 -> "2 Free Mocks"
        remainingFreeMocks == 1 -> "1 Free Mock"
        else -> "Free Limit Reached"
    }

    LiquidGlassPill(
        color = bgColor,
        borderColor = textColor.copy(alpha = 0.25f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(textColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = textColor
            )
        }
    }
}
