package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/**
 * Custom iOS-style spring rubber-band overscroll effect applied centrally via
 * [androidx.compose.foundation.LocalOverscrollFactory] inside [com.example.ui.theme.NoiruseTheme].
 *
 * Uses a render-layer translation inside [LayoutModifierNode.measure] (`placeWithLayer`) so
 * rubber-band stretching never triggers relayout, works smoothly at 60/120Hz, and cleanly settles
 * back with a damped spring on release or fling.
 */
@Stable
class NoiruseRubberBandOverscrollFactory(
    private val scope: CoroutineScope,
    private val maxPullPx: Float,
) : OverscrollFactory {
    override fun createOverscrollEffect(): OverscrollEffect =
        NoiruseRubberBandOverscrollEffect(scope = scope, maxPullPx = maxPullPx)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is NoiruseRubberBandOverscrollFactory) return false
        return scope == other.scope && maxPullPx == other.maxPullPx
    }

    override fun hashCode(): Int {
        var result = scope.hashCode()
        result = 31 * result + maxPullPx.hashCode()
        return result
    }
}

private class NoiruseRubberBandOverscrollEffect(
    private val scope: CoroutineScope,
    private val maxPullPx: Float,
) : OverscrollEffect {

    private val overscrollX = Animatable(0f)
    private val overscrollY = Animatable(0f)
    private var rawAccumX = 0f
    private var rawAccumY = 0f

    private val settleSpring = spring<Float>(
        dampingRatio = 0.76f,
        stiffness = Spring.StiffnessMediumLow,
    )

    override val isInProgress: Boolean
        get() = abs(overscrollX.value) > 0.5f || abs(overscrollY.value) > 0.5f

    override val node: DelegatableNode = object : Modifier.Node(), LayoutModifierNode {
        override fun MeasureScope.measure(
            measurable: Measurable,
            constraints: Constraints,
        ): MeasureResult {
            val placeable = measurable.measure(constraints)
            return layout(placeable.width, placeable.height) {
                placeable.placeWithLayer(0, 0) {
                    translationX = overscrollX.value
                    translationY = overscrollY.value
                }
            }
        }
    }

    override fun applyToScroll(
        delta: Offset,
        source: NestedScrollSource,
        performScroll: (Offset) -> Offset,
    ): Offset {
        // Consume pulling back toward 0 when already stretched
        var preConsumedX = 0f
        var preConsumedY = 0f

        if (source == NestedScrollSource.UserInput) {
            if (rawAccumX != 0f && sign(delta.x) != sign(rawAccumX)) {
                val next = rawAccumX + delta.x
                if (sign(next) != sign(rawAccumX)) {
                    preConsumedX = -rawAccumX
                    rawAccumX = 0f
                } else {
                    preConsumedX = delta.x
                    rawAccumX = next
                }
            }
            if (rawAccumY != 0f && sign(delta.y) != sign(rawAccumY)) {
                val next = rawAccumY + delta.y
                if (sign(next) != sign(rawAccumY)) {
                    preConsumedY = -rawAccumY
                    rawAccumY = 0f
                } else {
                    preConsumedY = delta.y
                    rawAccumY = next
                }
            }
        }

        val adjustedDelta = Offset(delta.x - preConsumedX, delta.y - preConsumedY)
        val consumedByScroll = performScroll(adjustedDelta)
        val leftover = adjustedDelta - consumedByScroll

        if (source == NestedScrollSource.UserInput) {
            if (abs(leftover.x) > 0.1f) rawAccumX += leftover.x
            if (abs(leftover.y) > 0.1f) rawAccumY += leftover.y
            val mappedX = rubberBand(rawAccumX, maxPullPx)
            val mappedY = rubberBand(rawAccumY, maxPullPx)
            scope.launch {
                if (mappedX != overscrollX.value) overscrollX.snapTo(mappedX)
                if (mappedY != overscrollY.value) overscrollY.snapTo(mappedY)
            }
        }

        return Offset(
            x = preConsumedX + consumedByScroll.x + if (source == NestedScrollSource.UserInput) leftover.x else 0f,
            y = preConsumedY + consumedByScroll.y + if (source == NestedScrollSource.UserInput) leftover.y else 0f,
        )
    }

    override suspend fun applyToFling(
        velocity: Velocity,
        performFling: suspend (Velocity) -> Velocity,
    ) {
        val consumed = performFling(velocity)
        val leftover = velocity - consumed
        rawAccumX = 0f
        rawAccumY = 0f

        // Give a gentle spring kick if the user flicks hard into an edge
        if (abs(leftover.y) > 250f || abs(overscrollY.value) > 0.5f) {
            val impulse = (leftover.y * 0.045f).coerceIn(-maxPullPx * 0.6f, maxPullPx * 0.6f)
            scope.launch {
                if (abs(overscrollY.value) < 1f && abs(impulse) > 2f) {
                    overscrollY.animateTo(impulse, spring(dampingRatio = 0.85f, stiffness = 900f))
                }
                overscrollY.animateTo(0f, settleSpring)
            }
        }
        if (abs(leftover.x) > 250f || abs(overscrollX.value) > 0.5f) {
            val impulse = (leftover.x * 0.045f).coerceIn(-maxPullPx * 0.6f, maxPullPx * 0.6f)
            scope.launch {
                if (abs(overscrollX.value) < 1f && abs(impulse) > 2f) {
                    overscrollX.animateTo(impulse, spring(dampingRatio = 0.85f, stiffness = 900f))
                }
                overscrollX.animateTo(0f, settleSpring)
            }
        }
    }

    /** Classic iOS-style rubber-band resistance curve capped asymptotically at [maxPx]. */
    private fun rubberBand(raw: Float, maxPx: Float): Float {
        if (raw == 0f || maxPx <= 0f) return 0f
        val d = abs(raw)
        val c = 0.55f
        val scaled = (d * c * maxPx) / (maxPx + c * d)
        return scaled * sign(raw)
    }
}
