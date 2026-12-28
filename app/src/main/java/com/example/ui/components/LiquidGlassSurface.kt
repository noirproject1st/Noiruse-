package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.NoiruseThemeTokens

/**
 * Lightweight liquid-glass surface with frosted layered fill, directional specular
 * rim lighting, and soft ambient shadow designed to stay smooth at 60fps on mid-range phones.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    strong: Boolean = false,
    elevation: Dp = 14.dp,
    fillOverride: Color? = null,
    borderHighlightColor: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val glass = NoiruseThemeTokens.glass
    val baseFill = fillOverride ?: if (strong) glass.glassFillStrong else glass.glassFill
    val rimBrush = if (borderHighlightColor != null) {
        Brush.linearGradient(
            colors = listOf(
                borderHighlightColor.copy(alpha = 0.85f),
                borderHighlightColor.copy(alpha = 0.45f),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(glass.glassBorderTop, glass.glassBorderBottom),
        )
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
                // Subtle top curved specular sheen mimicking optical glass
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            glass.glassInnerSheen,
                            Color.Transparent,
                        ),
                        startY = 0f,
                        endY = size.height * 0.48f,
                    ),
                )
                drawLine(
                    color = glass.glassBorderTop.copy(alpha = if (glass.isDark) 0.25f else 0.55f),
                    start = Offset(size.width * 0.12f, 1f),
                    end = Offset(size.width * 0.88f, 1f),
                    strokeWidth = 1.2f,
                )
            }
            .border(width = 1.dp, brush = rimBrush, shape = shape),
        content = content,
    )
}
