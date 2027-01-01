package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalNoiruseReduceMotion
import com.example.ui.theme.NoiruseElevation
import com.example.ui.theme.NoiruseGradients
import com.example.ui.theme.NoiruseMotion
import com.example.ui.theme.NoiruseRadius
import com.example.ui.theme.NoiruseSpacing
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
    val interaction = remember { MutableInteractionSource() }

    val activeBrush = if (glass.isDark) NoiruseGradients.accentDark else NoiruseGradients.accent
    val inactiveFill by animateColorAsState(
        targetValue = if (glass.isDark) Color(0x38FFFFFF) else Color(0x28101828),
        animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sharedSpring()),
        label = "glassSwitchTrack",
    )
    val activeAlpha by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sharedSpring()),
        label = "glassSwitchActiveAlpha",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sharedSpring()),
        label = "glassSwitchThumb",
    )
    val thumbScale by animateFloatAsState(
        targetValue = if (checked) 1.03f else 0.98f,
        animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.pressSpring()),
        label = "glassSwitchThumbScale",
    )

    Box(
        modifier = modifier
            .height(NoiruseSpacing.minTouchTarget)
            .width(58.dp)
            .semantics {
                toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
                if (contentDescription != null) this.contentDescription = contentDescription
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
                            Color.White.copy(alpha = if (checked) 0.62f else 0.35f),
                            Color.White.copy(alpha = 0.14f),
                        ),
                    ),
                    shape = NoiruseRadius.Pill,
                ),
            contentAlignment = Alignment.CenterStart,
        ) {
            // Vivid gradient overlay fading in smoothly when checked
            if (activeAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer { alpha = activeAlpha * if (enabled) 1f else 0.45f }
                        .background(activeBrush),
                )
            }
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(28.dp)
                    .graphicsLayer {
                        scaleX = thumbScale
                        scaleY = thumbScale
                    }
                    .shadow(
                        NoiruseElevation.chip,
                        CircleShape,
                        ambientColor = Color(0x55000000),
                        spotColor = Color(0x55000000),
                    )
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFFFFFFFF), Color(0xFFEAF0FA)),
                        ),
                    )
                    .border(0.6.dp, Color.White.copy(alpha = 0.92f), CircleShape),
            )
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
    val density = LocalDensity.current
    val clamped = value.coerceIn(0f, 1f)
    var trackWidthPx by remember { mutableIntStateOf(0) }
    val thumbSize = 26.dp
    val thumbSizePx = with(density) { thumbSize.toPx() }
    val maxOffsetPx = (trackWidthPx.toFloat() - thumbSizePx).coerceAtLeast(0f)
    val thumbOffsetDp = with(density) { (maxOffsetPx * clamped).toDp() }
    val fillBrush = if (glass.isDark) NoiruseGradients.progressBarDark else NoiruseGradients.progressBar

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
                        val next = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onValueChange(next)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val next = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onValueChange(next)
                    },
                )
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        // Background glass track
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(NoiruseRadius.Pill)
                .background(if (glass.isDark) Color(0x32FFFFFF) else Color(0x22101828))
                .border(0.5.dp, Color.White.copy(alpha = if (glass.isDark) 0.22f else 0.50f), NoiruseRadius.Pill),
        )

        // Active vivid gradient fill
        Box(
            modifier = Modifier
                .fillMaxWidth(clamped.coerceAtLeast(0.02f))
                .height(8.dp)
                .clip(NoiruseRadius.Pill)
                .background(fillBrush),
        )

        // Glossy glass thumb
        Box(
            modifier = Modifier
                .offset(x = thumbOffsetDp)
                .size(thumbSize)
                .shadow(8.dp, CircleShape, ambientColor = Color(0x66000000), spotColor = Color(0x66000000))
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.White, Color(0xFFE7EFFA)),
                    ),
                )
                .border(0.85.dp, Color.White, CircleShape),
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
    val selectedBrush = if (glass.isDark) NoiruseGradients.badgeBlue else NoiruseGradients.badgeBlue
    val baseBg by animateColorAsState(
        targetValue = if (glass.isDark) Color(0x26FFFFFF) else Color(0x180F1522),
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
        Brush.linearGradient(listOf(Color(0xC2FFFFFF), Color(0x40FFFFFF)))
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
            )
        }
    }
}

/**
 * Liquid Glass pill button with vivid brand gradient for primary actions.
 */
@Composable
fun NoiruseGlassPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    enabled: Boolean = true,
) {
    val glass = NoiruseThemeTokens.glass
    val interaction = remember { MutableInteractionSource() }
    val primaryBrush = if (glass.isDark) NoiruseGradients.badgeBlue else NoiruseGradients.badgeBlue
    val secondaryBg = when {
        !enabled -> if (glass.isDark) Color(0x1EFFFFFF) else Color(0x140F1522)
        glass.isDark -> Color(0x28FFFFFF)
        else -> Color(0x180F1522)
    }
    val fg = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
        primary -> Color.White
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
        Box(
            modifier = Modifier
                .height(38.dp)
                .clip(NoiruseRadius.Pill)
                .then(
                    if (primary && enabled) {
                        Modifier.background(primaryBrush)
                    } else {
                        Modifier.background(secondaryBg)
                    },
                )
                .border(
                    width = 0.75.dp,
                    color = if (primary && enabled) Color.White.copy(alpha = 0.50f) else glass.glassBorderTop.copy(alpha = 0.55f),
                    shape = NoiruseRadius.Pill,
                )
                .padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = fg,
                maxLines = 1,
            )
        }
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
                .background(if (glass.isDark) Color(0x1EFFFFFF) else Color(0x140F1522))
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
