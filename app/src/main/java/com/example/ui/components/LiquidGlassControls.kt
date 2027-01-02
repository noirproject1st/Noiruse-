package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalNoiruseReduceMotion
import com.example.ui.theme.NoiruseElevation
import com.example.ui.theme.NoiruseGradients
import com.example.ui.theme.NoiruseMotion
import com.example.ui.theme.NoiruseRadius
import com.example.ui.theme.NoiruseSpacing
import com.example.ui.theme.NoiruseSurfaceTokens
import com.example.ui.theme.NoiruseThemeTokens

/**
 * Liquid Glass spring toggle switch with vivid gradient track and glowing specular thumb.
 * Maintains a full 48dp interactive touch target height.
 */
@Composable
fun NoiruseGlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String? = null,
) {
    val glass = NoiruseThemeTokens.glass
    val reduceMotion = LocalNoiruseReduceMotion.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val interaction = remember { MutableInteractionSource() }

    val travelPx = with(density) { 20.dp.toPx() }.coerceAtLeast(1f)
    val thumbRestOffset = if (checked) 1f else 0f
    var dragFraction by remember { androidx.compose.runtime.mutableStateOf<Float?>(null) }
    var isDragging by remember { androidx.compose.runtime.mutableStateOf(false) }

    val fractionSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sharedSpring<Float>())
    val animatedFraction by animateFloatAsState(
        targetValue = dragFraction ?: thumbRestOffset,
        animationSpec = if (isDragging) androidx.compose.animation.core.snap() else fractionSpec,
        label = "glassSwitchFraction",
    )
    // Velocity/transition deformation: stretches horizontally mid-travel, gently compresses vertically.
    val midTravel = kotlin.math.sin((animatedFraction.coerceIn(0f, 1f) * Math.PI).toFloat())
    val stretchTarget = when {
        reduceMotion -> 1f
        isDragging -> 1.24f
        midTravel > 0.08f -> 1f + 0.16f * midTravel
        else -> 1f
    }
    val squishTarget = when {
        reduceMotion -> 1f
        isDragging -> 0.90f
        midTravel > 0.08f -> 1f - 0.06f * midTravel
        else -> 1f
    }
    val deformSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.pressSpring<Float>())
    val thumbScaleX by animateFloatAsState(
        targetValue = stretchTarget,
        animationSpec = deformSpec,
        label = "glassSwitchScaleX",
    )
    val thumbScaleY by animateFloatAsState(
        targetValue = squishTarget,
        animationSpec = deformSpec,
        label = "glassSwitchScaleY",
    )

    val activeBrush = if (glass.isDark) NoiruseGradients.accentDark else NoiruseGradients.accent
    val inactiveFill by animateColorAsState(
        targetValue = NoiruseSurfaceTokens.trackInactive(glass.isDark),
        animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sharedSpring()),
        label = "glassSwitchTrack",
    )
    val clampedFraction = animatedFraction.coerceIn(0f, 1f)
    val thumbOffsetDp = with(density) { (2.dp.toPx() + travelPx * clampedFraction).toDp() }
    val sheenCenterX = 0.25f + 0.50f * clampedFraction

    Box(
        modifier = modifier
            .height(NoiruseSpacing.minTouchTarget)
            .width(58.dp)
            .semantics {
                toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
                if (contentDescription != null) this.contentDescription = contentDescription
            }
            .pointerInput(enabled, checked, travelPx) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = {
                        isDragging = true
                        dragFraction = if (checked) 1f else 0f
                    },
                    onDragEnd = {
                        val finalFraction = dragFraction ?: if (checked) 1f else 0f
                        val nextChecked = finalFraction >= 0.5f
                        isDragging = false
                        dragFraction = null
                        if (nextChecked != checked) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCheckedChange(nextChecked)
                        }
                    },
                    onDragCancel = {
                        isDragging = false
                        dragFraction = null
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val base = dragFraction ?: if (checked) 1f else 0f
                        dragFraction = (base + dragAmount / travelPx).coerceIn(-0.08f, 1.08f)
                    },
                )
            }
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                role = Role.Switch,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(!checked)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(54.dp)
                .height(32.dp)
                .clip(NoiruseRadius.Pill)
                .background(inactiveFill)
                .border(
                    width = 0.75.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.35f + 0.30f * clampedFraction),
                            Color.White.copy(alpha = 0.14f + 0.10f * clampedFraction),
                        ),
                    ),
                    shape = NoiruseRadius.Pill,
                ),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (clampedFraction > 0.01f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer { alpha = clampedFraction * if (enabled) 1f else 0.45f }
                        .background(activeBrush),
                )
            }
            // Subtle moving specular caustic glint across the track behind the thumb
            if (!reduceMotion) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val cx = size.width * sheenCenterX
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.24f), Color.Transparent),
                            center = Offset(cx, size.height * 0.28f),
                            radius = size.width * 0.45f,
                        ),
                        center = Offset(cx, size.height * 0.28f),
                        radius = size.width * 0.45f,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .offset(x = thumbOffsetDp)
                    .size(28.dp)
                    .graphicsLayer {
                        scaleX = thumbScaleX
                        scaleY = thumbScaleY
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(
                            pivotFractionX = 0.5f,
                            pivotFractionY = 0.5f,
                        )
                    }
                    .shadow(
                        elevation = if (isDragging) 10.dp else NoiruseElevation.chip,
                        shape = CircleShape,
                        ambientColor = NoiruseSurfaceTokens.chipShadow(),
                        spotColor = NoiruseSurfaceTokens.chipShadow(),
                    )
                    .clip(CircleShape)
                    .background(NoiruseSurfaceTokens.thumbGradient())
                    .border(
                        width = if (isDragging) 1.dp else 0.6.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White,
                                Color.White.copy(alpha = 0.58f),
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(40f * sheenCenterX, 40f),
                        ),
                        shape = CircleShape,
                    ),
            )
        }
    }
}

/**
 * Liquid Glass rounded-square checkbox with spring checkmark and 48dp touch target.
 */
@Composable
fun NoiruseGlassCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String? = null,
) {
    val glass = NoiruseThemeTokens.glass
    val reduceMotion = LocalNoiruseReduceMotion.current
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val fillAlpha by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sharedSpring()),
        label = "glassCheckboxFill",
    )
    val checkScale by animateFloatAsState(
        targetValue = if (checked) 1f else 0.4f,
        animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.pressSpring()),
        label = "glassCheckboxScale",
    )
    val boxShape = RoundedCornerShape(7.dp)

    Box(
        modifier = modifier
            .size(NoiruseSpacing.minTouchTarget)
            .semantics {
                toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
                if (contentDescription != null) this.contentDescription = contentDescription
            }
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                role = Role.Checkbox,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(!checked)
                },
            )
            .liquidPress(interaction, pressedScale = 0.90f),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(boxShape)
                .background(NoiruseSurfaceTokens.controlSubtle(glass.isDark))
                .border(
                    width = 1.dp,
                    color = if (checked) {
                        Color.White.copy(alpha = 0.65f)
                    } else {
                        glass.glassBorderTop.copy(alpha = 0.60f)
                    },
                    shape = boxShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (fillAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer { alpha = fillAlpha * if (enabled) 1f else 0.45f }
                        .background(NoiruseGradients.badgeBlue),
                )
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier
                        .size(15.dp)
                        .graphicsLayer {
                            alpha = fillAlpha
                            scaleX = checkScale
                            scaleY = checkScale
                        },
                )
            }
        }
    }
}

/**
 * Liquid Glass slider with vivid blue→violet→pink gradient fill and glossy pill thumb.
 */
@Composable
fun NoiruseGlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val glass = NoiruseThemeTokens.glass
    val reduceMotion = LocalNoiruseReduceMotion.current
    val density = LocalDensity.current
    val clamped = value.coerceIn(0f, 1f)
    var trackWidthPx by remember { mutableIntStateOf(0) }
    var isDragging by remember { androidx.compose.runtime.mutableStateOf(false) }
    val thumbSize = 26.dp
    val thumbSizePx = with(density) { thumbSize.toPx() }
    val maxOffsetPx = (trackWidthPx.toFloat() - thumbSizePx).coerceAtLeast(0f)
    val thumbOffsetDp = with(density) { (maxOffsetPx * clamped).toDp() }
    val fillBrush = if (glass.isDark) NoiruseGradients.progressBarDark else NoiruseGradients.progressBar
    val scaleSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.pressSpring<Float>())
    val thumbScaleX by animateFloatAsState(
        targetValue = if (isDragging && !reduceMotion) 1.22f else 1f,
        animationSpec = scaleSpec,
        label = "glassSliderScaleX",
    )
    val thumbScaleY by animateFloatAsState(
        targetValue = if (isDragging && !reduceMotion) 1.06f else 1f,
        animationSpec = scaleSpec,
        label = "glassSliderScaleY",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(NoiruseSpacing.minTouchTarget)
            .onSizeChanged { trackWidthPx = it.width }
            .semantics(mergeDescendants = true) {
                progressBarRangeInfo = ProgressBarRangeInfo(clamped, 0f..1f)
                setProgress { target ->
                    if (!enabled) {
                        false
                    } else {
                        onValueChange(target.coerceIn(0f, 1f))
                        true
                    }
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    val next = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onValueChange(next)
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        val next = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onValueChange(next)
                    },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val next = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onValueChange(next)
                    },
                )
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(NoiruseRadius.Pill)
                .background(NoiruseSurfaceTokens.sliderTrack(glass.isDark))
                .border(0.5.dp, Color.White.copy(alpha = if (glass.isDark) 0.22f else 0.50f), NoiruseRadius.Pill),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(clamped.coerceAtLeast(0.02f))
                .height(8.dp)
                .clip(NoiruseRadius.Pill)
                .background(fillBrush),
        )
        Box(
            modifier = Modifier
                .offset(x = thumbOffsetDp)
                .size(thumbSize)
                .graphicsLayer {
                    scaleX = thumbScaleX
                    scaleY = thumbScaleY
                }
                .shadow(
                    elevation = if (isDragging) 12.dp else 8.dp,
                    shape = CircleShape,
                    ambientColor = NoiruseSurfaceTokens.thumbShadow(glass.isDark),
                    spotColor = NoiruseSurfaceTokens.thumbShadow(glass.isDark),
                )
                .clip(CircleShape)
                .background(NoiruseSurfaceTokens.thumbGradient())
                .border(if (isDragging) 1.2.dp else 0.85.dp, Color.White, CircleShape),
        )
    }
}

/**
 * Liquid Glass pill selection chip with vivid gradient fill when selected.
 */
@Composable
fun NoiruseGlassChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = NoiruseThemeTokens.glass
    val reduceMotion = LocalNoiruseReduceMotion.current
    val interaction = remember { MutableInteractionSource() }
    val selectedBrush = NoiruseGradients.badgeBlue
    val baseBg by animateColorAsState(
        targetValue = NoiruseSurfaceTokens.chipIdle(glass.isDark),
        animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sharedSpring()),
        label = "glassChipBg",
    )
    val selectedAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sharedSpring()),
        label = "glassChipSelectedAlpha",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
        animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sharedSpring()),
        label = "glassChipFg",
    )
    val rim = if (selected) {
        NoiruseSurfaceTokens.selectedRim()
    } else {
        Brush.linearGradient(listOf(glass.glassBorderTop.copy(alpha = 0.65f), glass.glassBorderBottom))
    }

    Box(
        modifier = modifier
            .height(NoiruseSpacing.minTouchTarget)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .liquidPress(interaction, pressedScale = NoiruseMotion.PRESS_SCALE),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .height(36.dp)
                .clip(NoiruseRadius.Pill)
                .background(baseBg)
                .border(0.75.dp, rim, NoiruseRadius.Pill),
            contentAlignment = Alignment.Center,
        ) {
            if (selectedAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer { alpha = selectedAlpha }
                        .background(selectedBrush),
                )
            }
            Text(
                text = label,
                modifier = Modifier.padding(horizontal = NoiruseSpacing.md),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Liquid Glass pill button supporting primary gradient, subtle secondary, outlined, and destructive variants.
 */
@Composable
fun NoiruseGlassPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    outlined: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true,
    fillWidth: Boolean = false,
    leadingContent: (@Composable () -> Unit)? = null,
) {
    val glass = NoiruseThemeTokens.glass
    val interaction = remember { MutableInteractionSource() }
    val bgBrush = when {
        !enabled -> null
        destructive && primary -> NoiruseGradients.badgeDanger
        primary && !outlined -> NoiruseGradients.badgeBlue
        else -> null
    }
    val bgColor = when {
        !enabled -> NoiruseSurfaceTokens.controlSubtle(glass.isDark)
        destructive && !primary -> NoiruseSurfaceTokens.dangerTint(glass.isDark)
        outlined -> Color.Transparent
        !primary -> NoiruseSurfaceTokens.controlFilled(glass.isDark)
        else -> Color.Transparent
    }
    val borderColor = when {
        !enabled -> glass.glassBorderBottom.copy(alpha = 0.45f)
        destructive && !primary -> NoiruseSurfaceTokens.dangerBorder(glass.isDark)
        primary && !outlined -> Color.White.copy(alpha = 0.50f)
        else -> glass.glassBorderTop.copy(alpha = 0.62f)
    }
    val fg = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
        destructive && !primary -> NoiruseSurfaceTokens.dangerText(glass.isDark)
        primary && !outlined -> Color.White
        else -> MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier = modifier
            .height(NoiruseSpacing.minTouchTarget)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .liquidPress(interaction, pressedScale = NoiruseMotion.PRESS_SCALE),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
                .height(40.dp)
                .clip(NoiruseRadius.Pill)
                .then(
                    if (bgBrush != null) {
                        Modifier.background(bgBrush)
                    } else {
                        Modifier.background(bgColor)
                    },
                )
                .border(0.8.dp, borderColor, NoiruseRadius.Pill)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (leadingContent != null) {
                leadingContent()
                Spacer(Modifier.width(NoiruseSpacing.xs))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Compact pill-shaped glass text action button with 48dp touch target and press spring.
 */
@Composable
fun NoiruseGlassTextButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
    enabled: Boolean = true,
    tint: Color? = null,
) {
    val glass = NoiruseThemeTokens.glass
    val interaction = remember { MutableInteractionSource() }
    val fg = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
        destructive -> NoiruseSurfaceTokens.dangerText(glass.isDark)
        tint != null -> tint
        else -> MaterialTheme.colorScheme.primary
    }
    Box(
        modifier = modifier
            .height(NoiruseSpacing.minTouchTarget)
            .clip(NoiruseRadius.Pill)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .liquidPress(interaction, pressedScale = 0.94f)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Sleek rounded gradient progress bar supporting both determinate (0..1) and indeterminate states.
 */
@Composable
fun NoiruseGlassProgressBar(
    modifier: Modifier = Modifier,
    progress: Float? = null,
    height: Dp = 4.dp,
) {
    val glass = NoiruseThemeTokens.glass
    val reduceMotion = LocalNoiruseReduceMotion.current
    val fillBrush = if (glass.isDark) NoiruseGradients.progressBarDark else NoiruseGradients.progressBar

    Box(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                progressBarRangeInfo = if (progress != null) {
                    ProgressBarRangeInfo(progress.coerceIn(0f, 1f), 0f..1f)
                } else {
                    ProgressBarRangeInfo.Indeterminate
                }
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .clip(NoiruseRadius.Pill)
                .background(NoiruseSurfaceTokens.sliderTrack(glass.isDark)),
        ) {
            if (progress != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0.02f, 1f))
                        .height(height)
                        .clip(NoiruseRadius.Pill)
                        .background(fillBrush),
                )
            } else if (reduceMotion) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.55f)
                        .height(height)
                        .clip(NoiruseRadius.Pill)
                        .background(fillBrush),
                )
            } else {
                val infinite = rememberInfiniteTransition(label = "glassIndeterminateBar")
                val slide by infinite.animateFloat(
                    initialValue = -0.35f,
                    targetValue = 1.0f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 1250, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart,
                    ),
                    label = "glassBarSlide",
                )
                Canvas(modifier = Modifier.matchParentSize()) {
                    val segWidth = size.width * 0.42f
                    val startX = slide * (size.width + segWidth * 0.5f)
                    drawRect(
                        brush = fillBrush,
                        topLeft = Offset(startX, 0f),
                        size = Size(segWidth, size.height),
                    )
                }
            }
        }
    }
}

/**
 * Refined rotating gradient arc loader replacing stock CircularProgressIndicator.
 */
@Composable
fun NoiruseGlassCircularLoader(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    strokeWidth: Dp = 2.6.dp,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val reduceMotion = LocalNoiruseReduceMotion.current
    val angle = if (reduceMotion) {
        0f
    } else {
        val infinite = rememberInfiniteTransition(label = "glassCircularLoader")
        val anim by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 920, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "glassArcAngle",
        )
        anim
    }
    Canvas(modifier = modifier.size(size)) {
        val strokePx = strokeWidth.toPx()
        val inset = strokePx / 2f
        val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
        drawArc(
            color = color.copy(alpha = 0.16f),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
        )
        drawArc(
            brush = Brush.sweepGradient(
                listOf(color.copy(alpha = 0.15f), color, color.copy(alpha = 0.9f)),
            ),
            startAngle = angle,
            sweepAngle = 225f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
        )
    }
}

/**
 * Small rounded vivid gradient icon badge (iOS Settings / ColorOS fluid style).
 */
@Composable
fun NoiruseIconBadge(
    icon: ImageVector,
    brush: Brush,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    iconSize: Dp = 18.dp,
    contentDescription: String? = null,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(NoiruseRadius.Badge)
            .background(brush)
            .border(0.6.dp, Color.White.copy(alpha = 0.42f), NoiruseRadius.Badge),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * Unified centered empty state with vivid rounded icon halo and clear guidance text.
 */
@Composable
fun NoiruseEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    accentBrush: Brush = NoiruseGradients.accent,
) {
    val glass = NoiruseThemeTokens.glass
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = NoiruseSpacing.lg, vertical = NoiruseSpacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(NoiruseRadius.Tile)
                .background(NoiruseSurfaceTokens.controlSubtle(glass.isDark))
                .border(0.8.dp, glass.glassBorderTop.copy(alpha = 0.55f), NoiruseRadius.Tile),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(NoiruseRadius.concentricShape(NoiruseRadius.tile, 10.dp))
                    .background(accentBrush),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Spacer(Modifier.height(NoiruseSpacing.md))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(NoiruseSpacing.xs))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Reusable Liquid Glass shimmer loading skeleton placeholder.
 * Renders a soft static translucent fill when Reduce Motion is enabled.
 */
@Composable
fun NoiruseShimmerBox(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = NoiruseRadius.Micro,
    baseColor: Color? = null,
    highlightColor: Color? = null,
) {
    val glass = NoiruseThemeTokens.glass
    val reduceMotion = LocalNoiruseReduceMotion.current
    val resolvedBase = baseColor ?: if (glass.isDark) {
        Color.White.copy(alpha = 0.08f)
    } else {
        Color.Black.copy(alpha = 0.06f)
    }
    val resolvedHighlight = highlightColor ?: if (glass.isDark) {
        Color.White.copy(alpha = 0.18f)
    } else {
        Color.White.copy(alpha = 0.65f)
    }

    if (reduceMotion) {
        Box(
            modifier = modifier
                .clip(shape)
                .background(resolvedBase),
        )
    } else {
        val transition = rememberInfiniteTransition(label = "noiruseShimmer")
        val shift by transition.animateFloat(
            initialValue = -1f,
            targetValue = 2f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "noiruseShimmerShift",
        )
        Box(
            modifier = modifier
                .clip(shape)
                .background(resolvedBase),
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val width = size.width.coerceAtLeast(1f)
                val band = width * 0.55f
                val startX = shift * width
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, resolvedHighlight, Color.Transparent),
                        start = Offset(startX, 0f),
                        end = Offset(startX + band, size.height),
                    ),
                )
            }
        }
    }
}

