package com.example.ui.components

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.NoiruseThemeTokens

/**
 * Translucent iOS-26-inspired Liquid Glass surface.
 *
 * Note on Android WebView: Chromium renders web pixels in a separate compositor surface, so
 * Compose RenderEffect/blur layers cannot reliably sample live WebView pixels across devices.
 * To keep 60fps smoothness on all API levels (minSdk 24+), this surface uses translucent
 * frosted layering tinted dynamically from the page's sampled theme/background color,
 * paired with directional specular rim highlights and soft ambient shadows.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    strong: Boolean = false,
    elevation: Dp = 14.dp,
    fillOverride: Color? = null,
    pageTintColor: Color? = null,
    borderHighlightColor: Color? = null,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val glass = NoiruseThemeTokens.glass
    val tintIsDark = pageTintColor?.let { it.luminance() < 0.45f } ?: glass.isDark
    val baseFill = when {
        fillOverride != null -> fillOverride
        pageTintColor != null -> pageTintColor.copy(alpha = if (strong) 0.90f else 0.78f)
        strong -> glass.glassFillStrong
        else -> glass.glassFill
    }

    val topBorder = if (tintIsDark) Color(0x5CFFFFFF) else Color(0xF0FFFFFF)
    val midBorder = if (tintIsDark) Color(0x1EFFFFFF) else Color(0x55FFFFFF)
    val bottomBorder = if (tintIsDark) Color(0x28FFFFFF) else Color(0x260F1522)
    val sheenColor = if (tintIsDark) Color(0x24FFFFFF) else Color(0x94FFFFFF)
    val rimBrush = if (borderHighlightColor != null) {
        Brush.linearGradient(
            colors = listOf(
                borderHighlightColor.copy(alpha = 0.92f),
                borderHighlightColor.copy(alpha = 0.48f),
            ),
        )
    } else {
        Brush.verticalGradient(colors = listOf(topBorder, midBorder, bottomBorder))
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = glass.glassShadow,
                spotColor = glass.glassShadow,
            )
            .clip(shape)
            .background(baseFill)
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(sheenColor, Color.Transparent),
                        startY = 0f,
                        endY = size.height * 0.54f,
                    ),
                )
            }
            .border(width = 0.9.dp, brush = rimBrush, shape = shape),
        contentAlignment = contentAlignment,
        content = content,
    )
}

/**
 * Tactile spring scale + subtle specular glow while pressed, interruptible midway.
 */
fun Modifier.liquidPress(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.91f,
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.62f,
            stiffness = 620f,
        ),
        label = "liquidPressScale",
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (pressed) 0.14f else 0f,
        animationSpec = spring(stiffness = 650f),
        label = "liquidPressGlow",
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .drawBehind {
            if (glowAlpha > 0.005f) {
                drawRect(Color.White.copy(alpha = glowAlpha))
            }
        }
}

/**
 * Applies smooth RenderEffect blur-to-sharp only on Android 12+ (API 31+) where hardware
 * blur is supported without stalling older devices.
 */
fun Modifier.progressiveBlur(radius: Dp): Modifier {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && radius > 0.dp) {
        this.blur(radius)
    } else {
        this
    }
}

/**
 * Returns a high-contrast foreground color (icon/text) suitable for rendering on top of
 * an optional dynamically sampled webpage background color.
 */
@Composable
fun glassContentColor(pageTintColor: Color?): Color {
    val glass = NoiruseThemeTokens.glass
    return if (pageTintColor != null) {
        if (pageTintColor.luminance() < 0.45f) Color(0xFFF5F7FB) else Color(0xFF10131A)
    } else {
        glass.iconPrimary
    }
}

@Composable
fun glassMutedContentColor(pageTintColor: Color?): Color {
    val glass = NoiruseThemeTokens.glass
    return if (pageTintColor != null) {
        if (pageTintColor.luminance() < 0.45f) Color(0xB8F5F7FB) else Color(0x9910131A)
    } else {
        glass.iconPrimary.copy(alpha = 0.68f)
    }
}
