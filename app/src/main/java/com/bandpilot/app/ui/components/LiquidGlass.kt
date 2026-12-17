package com.bandpilot.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bandpilot.app.R
import com.bandpilot.app.ui.theme.ieltsColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        content = content
    )
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(18.dp),
    tintAlpha: Float? = null,
    fillContentHeight: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val ieltsColors = MaterialTheme.ieltsColors
    val cardColor = if (tintAlpha != null) {
        MaterialTheme.colorScheme.surface.copy(alpha = tintAlpha)
    } else {
        ieltsColors.fogCard
    }
    val hasMist = ieltsColors.fogMistTop.alpha > 0f || ieltsColors.fogMistBottom.alpha > 0f
    val baseModifier = if (fillContentHeight) {
        Modifier.fillMaxSize()
    } else {
        Modifier.fillMaxWidth()
    }
    val columnModifier = if (hasMist) {
        val fogBrush = remember(ieltsColors.fogMistTop, ieltsColors.fogMistBottom) {
            Brush.verticalGradient(
                colors = listOf(
                    ieltsColors.fogMistTop,
                    ieltsColors.fogMistBottom
                )
            )
        }
        baseModifier.background(brush = fogBrush)
    } else {
        baseModifier
    }

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = cardColor),
        shape = shape,
        border = null,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = columnModifier,
            content = content
        )
    }
}

/**
 * Renders the BandPilot ribbon-"B" and origami paper-plane brand mark.
 */
@Composable
fun BandPilotBrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp
) {
    Image(
        painter = painterResource(id = R.drawable.bandpilot_logo_mark),
        contentDescription = "BandPilot Logo",
        contentScale = ContentScale.Fit,
        modifier = modifier.size(size)
    )
}

fun Modifier.staggeredEntrance(index: Int): Modifier = composed {
    var hasEntered by rememberSaveable(index) { mutableStateOf(false) }
    if (hasEntered) return@composed this

    val alphaAnim = remember { Animatable(0f) }
    val slideAnim = remember { Animatable(14f) }

    LaunchedEffect(index) {
        if (!hasEntered) {
            delay(index.coerceAtMost(3) * 28L)
            launch { alphaAnim.animateTo(1f, tween(220, easing = FastOutSlowInEasing)) }
            slideAnim.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
            hasEntered = true
        }
    }

    graphicsLayer {
        alpha = alphaAnim.value
        translationY = slideAnim.value
    }
}

@Composable
fun LiquidGlassPill(
    color: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier.clip(RoundedCornerShape(20.dp)),
        color = color,
        shape = RoundedCornerShape(20.dp)
    ) {
        content()
    }
}
