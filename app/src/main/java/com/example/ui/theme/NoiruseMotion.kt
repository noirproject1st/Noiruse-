package com.example.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Single shared motion system for Noiruse.
 * Every surface, button, sheet, popup, tab card, and list reveal uses one unified,
 * interruptible, reversible spring feel (~0.25–0.35s) driven off the main layout pass
 * via [graphicsLayer] whenever possible so 90/120Hz displays stay silky smooth.
 */
object NoiruseMotion {
    /** Unified tactile spring for morphs, expansions, tab zooms, and switches (~0.28s). */
    fun <T> sharedSpring() = spring<T>(
        dampingRatio = 0.84f,
        stiffness = 440f,
    )

    /** Slightly snappier spring for press scale and icon highlights (~0.18s). */
    fun <T> pressSpring() = spring<T>(
        dampingRatio = 0.74f,
        stiffness = 580f,
    )

    /** Soft damped spring for sliding sheets and drag-to-dismiss settle (~0.32s). */
    fun <T> sheetSpring() = spring<T>(
        dampingRatio = 0.86f,
        stiffness = 400f,
    )

    /** IntOffset spring for animated list/grid reorders. */
    fun placementSpring() = spring<IntOffset>(
        dampingRatio = 0.84f,
        stiffness = 420f,
    )

    /** Dp spring for smooth container resizing (e.g. WebView bottom bar inset). */
    fun dpSpring() = spring<Dp>(
        dampingRatio = 0.86f,
        stiffness = 420f,
    )

    /** Float spring for progress bars, alphas, and scales. */
    fun floatSpring() = spring<Float>(
        dampingRatio = 0.86f,
        stiffness = 440f,
    )

    /** Quick exit spring (reversible mid-flight, zero bounce). */
    fun <T> exitSpring() = spring<T>(
        dampingRatio = 0.92f,
        stiffness = 520f,
    )
}

/**
 * Gentle staggered entrance reveal for Start Page cards and list sections.
 * Purely transform/alpha based (`graphicsLayer`) — never blocks clicks or shifts layout.
 */
fun Modifier.staggeredAppear(
    index: Int,
    stepDelayMs: Long = 40L,
): Modifier = composed {
    val progress = rememberStaggerAnimatable()
    LaunchedEffect(index) {
        if (index > 0) delay((index * stepDelayMs).coerceAtMost(240L))
        progress.animateTo(1f, NoiruseMotion.sharedSpring())
    }
    this.graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * 20.dp.toPx()
        val s = 0.965f + 0.035f * p
        scaleX = s
        scaleY = s
    }
}

@androidx.compose.runtime.Composable
private fun rememberStaggerAnimatable(): Animatable<Float, *> {
    return androidx.compose.runtime.remember { Animatable(0f) }
}
