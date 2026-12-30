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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import com.example.ui.theme.NoiruseMotion
import com.example.ui.theme.NoiruseThemeTokens

/**
 * iOS-27 Liquid Glass spring toggle switch with glowing specular thumb.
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
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }

    val trackColor by animateColorAsState(
        targetValue = if (checked) {
            Color(0xFF0A84FF)
        } else if (glass.isDark) {
            Color(0x38FFFFFF)
        } else {
            Color(0x28101828)
        },
        animationSpec = NoiruseMotion.sharedSpring(),
        label = "glassSwitchTrack",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        animationSpec = NoiruseMotion.sharedSpring(),
        label = "glassSwitchThumb",
    )
    val thumbScale by animateFloatAsState(
        targetValue = if (checked) 1.03f else 0.98f,
        animationSpec = NoiruseMotion.pressSpring(),
        label = "glassSwitchThumbScale",
    )

    Box(
        modifier = modifier
            .height(48.dp)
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
                .clip(RoundedCornerShape(50))
                .background(trackColor)
                .border(
                    width = 0.75.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = if (checked) 0.55f else 0.35f),
                            Color.White.copy(alpha = 0.12f),
                        ),
                    ),
                    shape = RoundedCornerShape(50),
                ),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(28.dp)
                    .graphicsLayer {
                        scaleX = thumbScale
                        scaleY = thumbScale
                    }
                    .shadow(6.dp, CircleShape, ambientColor = Color(0x55000000), spotColor = Color(0x55000000))
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFFFFFFFF),
                                Color(0xFFEAF0FA),
                            ),
                        ),
                    )
                    .border(0.6.dp, Color.White.copy(alpha = 0.9f), CircleShape),
            )
        }
    }
}

/**
 * iOS-27 Liquid Glass slider with glossy pill thumb and translucent track.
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

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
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
                .clip(RoundedCornerShape(50))
                .background(if (glass.isDark) Color(0x30FFFFFF) else Color(0x20101828))
                .border(0.5.dp, Color.White.copy(alpha = if (glass.isDark) 0.18f else 0.45f), RoundedCornerShape(50)),
        )

        // Active azure fill
        Box(
            modifier = Modifier
                .fillMaxWidth(clamped.coerceAtLeast(0.02f))
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(Color(0xFF0A84FF), Color(0xFF5AC8FA)),
                    ),
                ),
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
                .border(0.8.dp, Color.White, CircleShape),
        )
    }
}

/**
 * iOS-27 Liquid Glass pill selection chip replacing stock Material FilterChip.
 */
@Composable
fun NoiruseGlassChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = NoiruseThemeTokens.glass
    val interaction = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (selected) {
            Color(0xFF0A84FF)
        } else if (glass.isDark) {
            Color(0x24FFFFFF)
        } else {
            Color(0x160F1522)
        },
        animationSpec = NoiruseMotion.sharedSpring(),
        label = "glassChipBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
        animationSpec = NoiruseMotion.sharedSpring(),
        label = "glassChipFg",
    )
    val rim = if (selected) {
        Brush.linearGradient(listOf(Color(0xB3FFFFFF), Color(0x33FFFFFF)))
    } else {
        Brush.linearGradient(listOf(glass.glassBorderTop.copy(alpha = 0.6f), glass.glassBorderBottom))
    }

    Box(
        modifier = modifier
            .height(48.dp)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .liquidPress(interaction, pressedScale = 0.94f),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .height(36.dp)
                .clip(RoundedCornerShape(50))
                .background(bg)
                .border(0.75.dp, rim, RoundedCornerShape(50))
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = label,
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
 * iOS-27 Liquid Glass pill button for primary/secondary dialog and banner actions.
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
    val bg = when {
        !enabled -> if (glass.isDark) Color(0x1EFFFFFF) else Color(0x140F1522)
        primary -> Color(0xFF0A84FF)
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
            .height(48.dp)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .liquidPress(interaction, pressedScale = 0.94f),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .height(38.dp)
                .clip(RoundedCornerShape(50))
                .background(bg)
                .border(
                    width = 0.75.dp,
                    color = if (primary) Color.White.copy(alpha = 0.45f) else glass.glassBorderTop.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(50),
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
