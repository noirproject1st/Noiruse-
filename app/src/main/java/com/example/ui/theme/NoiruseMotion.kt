package com.example.ui.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * True when the user has enabled system Reduce Motion (`ANIMATOR_DURATION_SCALE == 0f`).
 */
val LocalNoiruseReduceMotion = staticCompositionLocalOf { false }

/**
 * Single shared motion system for Noiruse.
 * Every surface, button, sheet, popup, tab card, and list reveal uses one unified,
 * interruptible, reversible spring feel (~0.25–0.35s) driven off the main layout pass
 * via [graphicsLayer] whenever possible so 90/120Hz displays stay silky smooth.
 * Automatically honors system Reduce Motion via [LocalNoiruseReduceMotion].
 */
object NoiruseMotion {
    const val PRESS_SCALE: Float = 0.96f

    /** Unified tactile spring for morphs, expansions, tab zooms, and switches (~0.28s). */
    fun <T> sharedSpring() = spring<T>(
        dampingRatio = 0.84f,
        stiffness = 440f,
    )

    /** Slightly snappier spring for press scale and icon highlights (~0.18s). */
    fun <T> pressSpring() = spring<T>(
        dampingRatio = 0.78f,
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

    /** Returns an instant snap when Reduce Motion is enabled, else [spec]. */
    fun <T> adaptive(reduceMotion: Boolean, spec: FiniteAnimationSpec<T>): FiniteAnimationSpec<T> =
        if (reduceMotion) snap() else spec

    /** Unified bottom sheet entrance: gentle spring rise + fade. */
    fun sheetEnter(reduceMotion: Boolean): EnterTransition =
        if (reduceMotion) {
            fadeIn(animationSpec = snap())
        } else {
            fadeIn(animationSpec = sharedSpring()) +
                slideInVertically(animationSpec = sheetSpring()) { it / 2 }
        }

    /** Unified bottom sheet exit: crisp non-bouncy slide down + fade. */
    fun sheetExit(reduceMotion: Boolean): ExitTransition =
        if (reduceMotion) {
            fadeOut(animationSpec = snap())
        } else {
            fadeOut(animationSpec = exitSpring()) +
                slideOutVertically(animationSpec = exitSpring()) { it / 2 }
        }

    /** Centered glass dialog entrance: subtle scale + fade. */
    fun dialogEnter(reduceMotion: Boolean): EnterTransition =
        if (reduceMotion) {
            fadeIn(animationSpec = snap())
        } else {
            fadeIn(animationSpec = sharedSpring()) +
                scaleIn(initialScale = 0.92f, animationSpec = sharedSpring())
        }

    /** Centered glass dialog exit: subtle shrink + fade. */
    fun dialogExit(reduceMotion: Boolean): ExitTransition =
        if (reduceMotion) {
            fadeOut(animationSpec = snap())
        } else {
            fadeOut(animationSpec = exitSpring()) +
                scaleOut(targetScale = 0.94f, animationSpec = exitSpring())
        }

    /** Top floating banner entrance: slide down from top + fade. */
    fun bannerEnter(reduceMotion: Boolean): EnterTransition =
        if (reduceMotion) {
            fadeIn(animationSpec = snap())
        } else {
            fadeIn(animationSpec = sharedSpring()) +
                slideInVertically(animationSpec = sharedSpring()) { -it }
        }

    /** Top floating banner exit: slide up + fade. */
    fun bannerExit(reduceMotion: Boolean): ExitTransition =
        if (reduceMotion) {
            fadeOut(animationSpec = snap())
        } else {
            fadeOut(animationSpec = exitSpring()) +
                slideOutVertically(animationSpec = exitSpring()) { -it }
        }

    /** Bottom floating bar/mini-player entrance: subtle lift + fade. */
    fun floatingBarEnter(reduceMotion: Boolean): EnterTransition =
        if (reduceMotion) {
            fadeIn(animationSpec = snap())
        } else {
            fadeIn(animationSpec = sharedSpring()) +
                slideInVertically(animationSpec = sharedSpring()) { it / 2 }
        }

    /** Bottom floating bar/mini-player exit: subtle drop + fade. */
    fun floatingBarExit(reduceMotion: Boolean): ExitTransition =
        if (reduceMotion) {
            fadeOut(animationSpec = snap())
        } else {
            fadeOut(animationSpec = exitSpring()) +
                slideOutVertically(animationSpec = exitSpring()) { it / 2 }
        }

    /** Full-screen overlay (e.g. Reader Mode) entrance: gentle zoom + fade. */
    fun overlayEnter(reduceMotion: Boolean): EnterTransition =
        if (reduceMotion) {
            fadeIn(animationSpec = snap())
        } else {
            fadeIn(animationSpec = sharedSpring()) +
                scaleIn(initialScale = 0.97f, animationSpec = sheetSpring())
        }

    /** Full-screen overlay exit: crisp zoom out + fade. */
    fun overlayExit(reduceMotion: Boolean): ExitTransition =
        if (reduceMotion) {
            fadeOut(animationSpec = snap())
        } else {
            fadeOut(animationSpec = exitSpring()) +
                scaleOut(targetScale = 0.98f, animationSpec = exitSpring())
        }
}

/**
 * Gentle staggered entrance reveal for Start Page cards and list sections.
 * Purely transform/alpha based (`graphicsLayer`) — never blocks clicks or shifts layout.
 * Skips animation immediately when Reduce Motion is enabled.
 */
fun Modifier.staggeredAppear(
    index: Int,
    stepDelayMs: Long = 38L,
): Modifier = composed {
    val reduceMotion = LocalNoiruseReduceMotion.current
    val progress = rememberStaggerAnimatable(initial = if (reduceMotion) 1f else 0f)
    LaunchedEffect(index, reduceMotion) {
        if (reduceMotion) {
            progress.snapTo(1f)
        } else {
            if (index > 0) delay((index * stepDelayMs).coerceAtMost(220L))
            progress.animateTo(1f, NoiruseMotion.sharedSpring())
        }
    }
    this.graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = if (reduceMotion) 0f else (1f - p) * 18.dp.toPx()
        val s = if (reduceMotion) 1f else 0.968f + 0.032f * p
        scaleX = s
        scaleY = s
    }
}

@androidx.compose.runtime.Composable
private fun rememberStaggerAnimatable(initial: Float = 0f): Animatable<Float, *> {
    return androidx.compose.runtime.remember { Animatable(initial) }
}

