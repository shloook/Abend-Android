package com.bandpilot.app.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlin.math.abs

private const val BOUNCE_SPRING_STIFFNESS = 560f
private const val BOUNCE_FLING_STIFFNESS = 460f
private const val BOUNCE_DRAG_RELEASE_DAMPING = 0.72f
private const val BOUNCE_FLING_DAMPING = 0.60f
private const val MAX_FLING_KICK_VELOCITY = 3000f
private const val MAX_RELEASE_VELOCITY = 1800f
private const val MIN_EDGE_FLING_VELOCITY = 180f

/**
 * Provides a crisp, GPU-translated vertical spring bounce overscroll effect
 * across all Compose scrollable containers instead of sluggish stretch distortion.
 */
@Composable
fun rememberSnappyBounceOverscrollFactory(): OverscrollFactory {
    val density = LocalDensity.current
    val maxPullPx = with(density) { 88.dp.toPx() }
    return remember(maxPullPx) {
        SnappyBounceOverscrollFactory(maxPullPx = maxPullPx)
    }
}

private data class SnappyBounceOverscrollFactory(
    private val maxPullPx: Float
) : OverscrollFactory {
    override fun createOverscrollEffect(): OverscrollEffect =
        SnappyBounceOverscrollEffect(maxPullPx = maxPullPx)
}

private class SnappyBounceOverscrollEffect(
    private val maxPullPx: Float
) : OverscrollEffect {
    private var offsetY by mutableFloatStateOf(0f)
    private var activeAnimationJob: Job? = null
    private val bounceAnimatable = Animatable(0f)

    override val isInProgress: Boolean
        get() = abs(offsetY) > 0.5f

    override val node: DelegatableNode = object : Modifier.Node(), LayoutModifierNode {
        override fun MeasureScope.measure(
            measurable: Measurable,
            constraints: Constraints
        ): MeasureResult {
            val placeable = measurable.measure(constraints)
            return layout(placeable.width, placeable.height) {
                placeable.placeWithLayer(0, 0) {
                    translationY = offsetY
                }
            }
        }

        override fun onDetach() {
            activeAnimationJob?.cancel()
            activeAnimationJob = null
        }
    }

    override fun applyToScroll(
        delta: Offset,
        source: NestedScrollSource,
        performScroll: (Offset) -> Offset
    ): Offset {
        if (source == NestedScrollSource.UserInput && activeAnimationJob?.isActive == true) {
            activeAnimationJob?.cancel()
            activeAnimationJob = null
        }

        var remaining = delta
        var consumedByUnwindY = 0f

        // Drain any existing overscroll linearly before passing scroll back into the list.
        val currentBefore = offsetY
        val unwinding = (currentBefore > 0f && remaining.y < 0f) ||
            (currentBefore < 0f && remaining.y > 0f)
        if (unwinding) {
            consumedByUnwindY = if (abs(remaining.y) >= abs(currentBefore)) {
                offsetY = 0f
                -currentBefore
            } else {
                offsetY = currentBefore + remaining.y
                remaining.y
            }
            remaining = Offset(remaining.x, remaining.y - consumedByUnwindY)
        }

        val consumedByContent = performScroll(remaining)
        val leftoverY = remaining.y - consumedByContent.y

        if (source == NestedScrollSource.UserInput && abs(leftoverY) > 0.01f && maxPullPx > 0f) {
            val current = offsetY
            val progress = (abs(current) / maxPullPx).coerceIn(0f, 0.92f)
            val resistance = (1f - progress) * (1f - progress) * 0.64f + 0.12f
            offsetY = (current + leftoverY * resistance).coerceIn(-maxPullPx, maxPullPx)
            return Offset(
                x = consumedByContent.x,
                y = consumedByUnwindY + consumedByContent.y + leftoverY
            )
        }

        return Offset(
            x = consumedByContent.x,
            y = consumedByUnwindY + consumedByContent.y
        )
    }

    override suspend fun applyToFling(
        velocity: Velocity,
        performFling: suspend (Velocity) -> Velocity
    ) {
        val consumed = performFling(velocity)
        val remainingVelocityY = velocity.y - consumed.y
        val startOffset = offsetY
        val shouldKick = abs(startOffset) < 1f && abs(remainingVelocityY) > MIN_EDGE_FLING_VELOCITY

        if (abs(startOffset) <= 0.5f && !shouldKick) {
            offsetY = 0f
            return
        }

        val (stiffness, damping, initialVelocity) = if (shouldKick) {
            Triple(
                BOUNCE_FLING_STIFFNESS,
                BOUNCE_FLING_DAMPING,
                (remainingVelocityY * 0.48f).coerceIn(-MAX_FLING_KICK_VELOCITY, MAX_FLING_KICK_VELOCITY)
            )
        } else {
            Triple(
                BOUNCE_SPRING_STIFFNESS,
                BOUNCE_DRAG_RELEASE_DAMPING,
                (remainingVelocityY * 0.30f).coerceIn(-MAX_RELEASE_VELOCITY, MAX_RELEASE_VELOCITY)
            )
        }

        val currentJob = currentCoroutineContext()[Job]
        activeAnimationJob?.cancel()
        activeAnimationJob = currentJob
        try {
            bounceAnimatable.snapTo(startOffset)
            bounceAnimatable.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = damping,
                    stiffness = stiffness
                ),
                initialVelocity = initialVelocity
            ) {
                offsetY = value.coerceIn(-maxPullPx, maxPullPx)
            }
        } finally {
            if (activeAnimationJob === currentJob) {
                activeAnimationJob = null
            }
        }
    }
}
