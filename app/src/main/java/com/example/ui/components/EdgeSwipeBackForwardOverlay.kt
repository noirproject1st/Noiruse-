package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.browser.WebViewManager
import com.example.ui.theme.LocalNoiruseReduceMotion
import com.example.ui.theme.NoiruseMotion
import com.example.ui.theme.NoiruseThemeTokens
import com.example.util.UrlResolver
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Safari-inspired interactive left/right edge swipe overlay for back/forward history navigation.
 *
 * Reveals a sliding full-height preview card backed by cached in-memory history bitmap snapshots
 * (or a frosted glass domain/title fallback card if no snapshot has been captured yet).
 * Supports velocity-aware fling commit, damped spring settle, subtle edge shadow, and honors
 * [LocalNoiruseReduceMotion]. Only listens along narrow 24.dp outer edge zones so webpage
 * horizontal carousels and scrolling stay completely unobstructed.
 */
@Composable
fun EdgeSwipeBackForwardOverlay(
    canGoBack: Boolean,
    canGoForward: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    backPreviewProvider: () -> WebViewManager.HistoryPreviewTarget? = { null },
    forwardPreviewProvider: () -> WebViewManager.HistoryPreviewTarget? = { null },
    onPreparePreview: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val reduceMotion = LocalNoiruseReduceMotion.current
    val scope = rememberCoroutineScope()
    val triggerPx = with(density) { 88.dp.toPx() }
    val flingVelocityPx = with(density) { 900.dp.toPx() }

    val leftOffset = remember { Animatable(0f) }
    val rightOffset = remember { Animatable(0f) }
    val commitFade = remember { Animatable(1f) }
    var leftArmed by remember { mutableStateOf(false) }
    var rightArmed by remember { mutableStateOf(false) }
    var activeBackPreview by remember { mutableStateOf<WebViewManager.HistoryPreviewTarget?>(null) }
    var activeForwardPreview by remember { mutableStateOf<WebViewManager.HistoryPreviewTarget?>(null) }
    var isCommitting by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)

        // Peeking full-height history snapshot card (back)
        if (leftOffset.value > 2f && canGoBack) {
            val fraction = (leftOffset.value / widthPx).coerceIn(0f, 1f)
            HistoryPeekCard(
                preview = activeBackPreview,
                isBack = true,
                progress = fraction,
                armed = leftArmed,
                reduceMotion = reduceMotion,
                commitAlpha = commitFade.value,
                widthPx = widthPx,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Peeking full-height history snapshot card (forward)
        if (abs(rightOffset.value) > 2f && canGoForward) {
            val fraction = (abs(rightOffset.value) / widthPx).coerceIn(0f, 1f)
            HistoryPeekCard(
                preview = activeForwardPreview,
                isBack = false,
                progress = fraction,
                armed = rightArmed,
                reduceMotion = reduceMotion,
                commitAlpha = commitFade.value,
                widthPx = widthPx,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Left edge swipe -> Go Back (or absorb gently when !canGoBack)
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(24.dp)
                .fillMaxHeight()
                .padding(vertical = 120.dp)
                .testTag("edge_swipe_back_zone")
                .pointerInput(canGoBack, widthPx, reduceMotion) {
                    val tracker = VelocityTracker()
                    detectHorizontalDragGestures(
                        onDragStart = {
                            if (isCommitting) return@detectHorizontalDragGestures
                            tracker.resetTracking()
                            commitFade.let { scope.launch { it.snapTo(1f) } }
                            if (canGoBack) {
                                onPreparePreview()
                                activeBackPreview = backPreviewProvider()
                            }
                        },
                        onDragEnd = {
                            if (isCommitting) return@detectHorizontalDragGestures
                            val vx = tracker.calculateVelocity().x
                            val triggered = canGoBack && (leftOffset.value >= triggerPx || vx >= flingVelocityPx)
                            leftArmed = false
                            if (triggered) {
                                isCommitting = true
                                scope.launch {
                                    if (!reduceMotion) {
                                        leftOffset.animateTo(
                                            targetValue = widthPx,
                                            animationSpec = spring(dampingRatio = 0.90f, stiffness = 560f),
                                        )
                                    }
                                    onBack()
                                    commitFade.animateTo(0f, tween(durationMillis = if (reduceMotion) 60 else 150))
                                    leftOffset.snapTo(0f)
                                    commitFade.snapTo(1f)
                                    activeBackPreview = null
                                    isCommitting = false
                                }
                            } else {
                                scope.launch {
                                    leftOffset.animateTo(
                                        0f,
                                        NoiruseMotion.adaptive(
                                            reduceMotion,
                                            spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMedium),
                                        ),
                                    )
                                    activeBackPreview = null
                                }
                            }
                        },
                        onDragCancel = {
                            leftArmed = false
                            scope.launch {
                                leftOffset.animateTo(0f, NoiruseMotion.adaptive(reduceMotion, spring()))
                                activeBackPreview = null
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            if (isCommitting) return@detectHorizontalDragGestures
                            tracker.addPosition(change.uptimeMillis, change.position)
                            val resistance = if (canGoBack) 1f else 0.16f
                            val next = (leftOffset.value + dragAmount * resistance).coerceIn(0f, widthPx)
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
                    .pointerInput(canGoForward, widthPx, reduceMotion) {
                        val tracker = VelocityTracker()
                        detectHorizontalDragGestures(
                            onDragStart = {
                                if (isCommitting) return@detectHorizontalDragGestures
                                tracker.resetTracking()
                                commitFade.let { scope.launch { it.snapTo(1f) } }
                                onPreparePreview()
                                activeForwardPreview = forwardPreviewProvider()
                            },
                            onDragEnd = {
                                if (isCommitting) return@detectHorizontalDragGestures
                                val vx = tracker.calculateVelocity().x
                                val triggered = abs(rightOffset.value) >= triggerPx || vx <= -flingVelocityPx
                                rightArmed = false
                                if (triggered) {
                                    isCommitting = true
                                    scope.launch {
                                        if (!reduceMotion) {
                                            rightOffset.animateTo(
                                                targetValue = -widthPx,
                                                animationSpec = spring(dampingRatio = 0.90f, stiffness = 560f),
                                            )
                                        }
                                        onForward()
                                        commitFade.animateTo(0f, tween(durationMillis = if (reduceMotion) 60 else 150))
                                        rightOffset.snapTo(0f)
                                        commitFade.snapTo(1f)
                                        activeForwardPreview = null
                                        isCommitting = false
                                    }
                                } else {
                                    scope.launch {
                                        rightOffset.animateTo(
                                            0f,
                                            NoiruseMotion.adaptive(
                                                reduceMotion,
                                                spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMedium),
                                            ),
                                        )
                                        activeForwardPreview = null
                                    }
                                }
                            },
                            onDragCancel = {
                                rightArmed = false
                                scope.launch {
                                    rightOffset.animateTo(0f, NoiruseMotion.adaptive(reduceMotion, spring()))
                                    activeForwardPreview = null
                                }
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                if (isCommitting) return@detectHorizontalDragGestures
                                tracker.addPosition(change.uptimeMillis, change.position)
                                val next = (rightOffset.value + dragAmount).coerceIn(-widthPx, 0f)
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

        // Visual floating back chevron pill indicator
        if (leftOffset.value > 4f && !isCommitting) {
            val progress = (leftOffset.value / triggerPx).coerceIn(0f, 1f)
            LiquidGlassSurface(
                shape = CircleShape,
                tier = GlassTier.BAR,
                contourGlow = leftArmed,
                elevation = 14.dp,
                borderHighlightColor = if (leftArmed) MaterialTheme.colorScheme.primary else null,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset {
                        val shift = if (reduceMotion) 20 else (leftOffset.value.coerceAtMost(triggerPx * 1.15f) * 0.52f).roundToInt() - 32
                        IntOffset(shift, 0)
                    }
                    .size(48.dp)
                    .graphicsLayer {
                        alpha = progress
                        val s = if (reduceMotion) 1f else 0.78f + 0.22f * progress
                        scaleX = s
                        scaleY = s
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

        // Visual floating forward chevron pill indicator
        if (abs(rightOffset.value) > 4f && !isCommitting) {
            val progress = (abs(rightOffset.value) / triggerPx).coerceIn(0f, 1f)
            LiquidGlassSurface(
                shape = CircleShape,
                tier = GlassTier.BAR,
                contourGlow = rightArmed,
                elevation = 14.dp,
                borderHighlightColor = if (rightArmed) MaterialTheme.colorScheme.primary else null,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset {
                        val shift = if (reduceMotion) -20 else (rightOffset.value.coerceAtLeast(-triggerPx * 1.15f) * 0.52f).roundToInt() + 32
                        IntOffset(shift, 0)
                    }
                    .size(48.dp)
                    .graphicsLayer {
                        alpha = progress
                        val s = if (reduceMotion) 1f else 0.78f + 0.22f * progress
                        scaleX = s
                        scaleY = s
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

@Composable
private fun HistoryPeekCard(
    preview: WebViewManager.HistoryPreviewTarget?,
    isBack: Boolean,
    progress: Float,
    armed: Boolean,
    reduceMotion: Boolean,
    commitAlpha: Float,
    widthPx: Float,
    modifier: Modifier = Modifier,
) {
    val glass = NoiruseThemeTokens.glass
    val snapshot = preview?.snapshot?.takeIf { !it.isRecycled }
    val host = preview?.url?.let { UrlResolver.displayHost(it) }.orEmpty()
    val title = preview?.title?.ifBlank { host }.orEmpty()

    Box(modifier = modifier) {
        // Subtle dim scrim over the receding current page
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = (progress * 0.36f * commitAlpha).coerceIn(0f, 0.45f)
                }
                .background(Color.Black),
        )

        // Sliding preview sheet representing the destination history page
        val translation = when {
            reduceMotion -> 0f
            isBack -> -widthPx * (1f - progress)
            else -> widthPx * (1f - progress)
        }
        val cardScale = if (reduceMotion) 1f else 0.965f + (0.035f * progress)
        val alphaVal = if (reduceMotion) (progress * 1.4f).coerceIn(0f, 1f) * commitAlpha else commitAlpha

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = translation
                    scaleX = cardScale
                    scaleY = cardScale
                    alpha = alphaVal
                }
                .shadow(
                    elevation = if (armed) 22.dp else 14.dp,
                    shape = RoundedCornerShape(22.dp),
                    ambientColor = glass.glassShadow,
                    spotColor = glass.glassShadow,
                )
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.background),
        ) {
            if (snapshot != null) {
                Image(
                    bitmap = snapshot.asImageBitmap(),
                    contentDescription = title.ifBlank { null },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                // Gentle edge scrim so the transition reads as a layered card
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = if (isBack) {
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.14f))
                                } else {
                                    listOf(Color.Black.copy(alpha = 0.14f), Color.Transparent)
                                },
                            ),
                        ),
                )
            } else {
                // Refined frosted glass fallback when no cached snapshot exists yet
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = if (glass.isDark) {
                                    listOf(Color(0xFF101520), Color(0xFF0A0D14))
                                } else {
                                    listOf(Color(0xFFF3F6FC), Color(0xFFE7EEF9))
                                },
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 36.dp),
                    ) {
                        LiquidGlassSurface(
                            shape = CircleShape,
                            tier = GlassTier.MENU,
                            contourGlow = armed,
                            elevation = 12.dp,
                            modifier = Modifier.size(64.dp),
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (host.isNotBlank()) {
                                        Icons.Rounded.Public
                                    } else if (isBack) {
                                        Icons.AutoMirrored.Rounded.ArrowBack
                                    } else {
                                        Icons.AutoMirrored.Rounded.ArrowForward
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                        if (title.isNotBlank()) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                        if (host.isNotBlank() && host != title) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = host,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}
