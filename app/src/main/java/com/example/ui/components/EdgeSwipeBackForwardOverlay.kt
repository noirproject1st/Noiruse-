package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Safari-inspired left/right edge swipe overlay for back/forward history navigation.
 * Only listens along narrow outer edge zones (24.dp) so horizontal carousels and
 * scrolling inside the webpage remain completely unobstructed.
 */
@Composable
fun EdgeSwipeBackForwardOverlay(
    canGoBack: Boolean,
    canGoForward: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val triggerPx = with(density) { 84.dp.toPx() }
    val maxDragPx = with(density) { 128.dp.toPx() }

    val leftOffset = remember { Animatable(0f) }
    val rightOffset = remember { Animatable(0f) }
    var leftArmed by remember { mutableStateOf(false) }
    var rightArmed by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        // Left edge swipe -> Go Back (or absorb gently when !canGoBack to avoid accidental exit)
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(24.dp)
                .fillMaxHeight()
                .padding(vertical = 120.dp)
                .testTag("edge_swipe_back_zone")
                .pointerInput(canGoBack) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val triggered = canGoBack && leftOffset.value >= triggerPx
                            leftArmed = false
                            scope.launch {
                                leftOffset.animateTo(
                                    0f,
                                    spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
                                )
                            }
                            if (triggered) onBack()
                        },
                        onDragCancel = {
                            leftArmed = false
                            scope.launch { leftOffset.animateTo(0f, spring()) }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            val resistance = if (canGoBack) 1f else 0.18f
                            val next = (leftOffset.value + dragAmount * resistance).coerceIn(0f, maxDragPx)
                            if (dragAmount > 0f || next > 0f) change.consume()
                            if (canGoBack) {
                                val nowArmed = next >= triggerPx
                                if (nowArmed && !leftArmed) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                leftArmed = nowArmed
                            }
                            scope.launch { leftOffset.snapTo(next) }
                        },
                    )
                },
        )

        // Right edge swipe -> Go Forward
        if (canGoForward) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(24.dp)
                    .fillMaxHeight()
                    .padding(vertical = 120.dp)
                    .testTag("edge_swipe_forward_zone")
                    .pointerInput(canGoForward) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                val triggered = abs(rightOffset.value) >= triggerPx
                                rightArmed = false
                                scope.launch {
                                    rightOffset.animateTo(
                                        0f,
                                        spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
                                    )
                                }
                                if (triggered) onForward()
                            },
                            onDragCancel = {
                                rightArmed = false
                                scope.launch { rightOffset.animateTo(0f, spring()) }
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                val next = (rightOffset.value + dragAmount).coerceIn(-maxDragPx, 0f)
                                if (next < 0f) change.consume()
                                val nowArmed = abs(next) >= triggerPx
                                if (nowArmed && !rightArmed) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                rightArmed = nowArmed
                                scope.launch { rightOffset.snapTo(next) }
                            },
                        )
                    },
            )
        }

        // Visual floating back chevron indicator
        if (leftOffset.value > 4f) {
            val progress = (leftOffset.value / triggerPx).coerceIn(0f, 1f)
            LiquidGlassSurface(
                shape = CircleShape,
                tier = GlassTier.BAR,
                contourGlow = leftArmed,
                elevation = 14.dp,
                borderHighlightColor = if (leftArmed) MaterialTheme.colorScheme.primary else null,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset { IntOffset((leftOffset.value * 0.55f).roundToInt() - 42, 0) }
                    .size(48.dp)
                    .graphicsLayer {
                        alpha = progress
                        scaleX = 0.75f + 0.25f * progress
                        scaleY = 0.75f + 0.25f * progress
                    },
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        tint = if (leftArmed) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        // Visual floating forward chevron indicator
        if (abs(rightOffset.value) > 4f) {
            val progress = (abs(rightOffset.value) / triggerPx).coerceIn(0f, 1f)
            LiquidGlassSurface(
                shape = CircleShape,
                tier = GlassTier.BAR,
                contourGlow = rightArmed,
                elevation = 14.dp,
                borderHighlightColor = if (rightArmed) MaterialTheme.colorScheme.primary else null,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset { IntOffset((rightOffset.value * 0.55f).roundToInt() + 42, 0) }
                    .size(48.dp)
                    .graphicsLayer {
                        alpha = progress
                        scaleX = 0.75f + 0.25f * progress
                        scaleY = 0.75f + 0.25f * progress
                    },
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = if (rightArmed) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}
