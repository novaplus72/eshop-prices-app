package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Unified motion specs for cohesive, silky-smooth transitions across eShop Radar.
 */
object AppMotionSpecs {
    const val FAST_MS = 180
    const val STANDARD_MS = 260
    const val EMPHASIZED_MS = 320

    fun <T> standardTween(durationMs: Int = STANDARD_MS) = tween<T>(
        durationMillis = durationMs,
        easing = FastOutSlowInEasing
    )

    fun <T> snappySpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> bouncySpring() = spring<T>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMedium
    )
}

/**
 * GPU-composited press scale feedback (`graphicsLayer`) that makes primary cards and tiles
 * feel tactile and responsive without causing layout passes.
 */
fun Modifier.pressScaleEffect(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.97f
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = AppMotionSpecs.bouncySpring(),
        label = "pressScale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
