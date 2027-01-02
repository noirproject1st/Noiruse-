package com.example.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalNoiruseReduceMotion
import com.example.ui.theme.NoiruseBlur
import com.example.ui.theme.NoiruseElevation
import com.example.ui.theme.NoiruseGradients
import com.example.ui.theme.NoiruseMotion
import com.example.ui.theme.NoiruseRadius
import com.example.ui.theme.NoiruseThemeTokens
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Provides the active [HazeState] for real backdrop blur (used over the Start Page wallpaper
 * and other Compose-rendered layers).
 *
 * Honest Android platform note: Android WebView renders pixels inside a separate Chromium
 * compositor surface, so Haze / RenderEffect blur cannot sample live WebView pixels cheaply
 * at 90/120Hz. Over live webpages, [GlassTier.MENU] and [GlassTier.SHEET] enforce denser
 * frosted tints (~86-97%) so webpage text never mixes with menu/sheet text, while [GlassTier.BAR]
 * adapts smoothly to the sampled page color.
 */
val LocalNoiruseHazeState = staticCompositionLocalOf<HazeState?> { null }

/**
 * Surface hierarchy for Noiruse's shared iOS-27-inspired Liquid Glass system.
 */
enum class GlassTier {
    /** Floating bottom toolbar capsules over live webpages or Start Page wallpaper. */
    BAR,
    /** Cards, chips, and compact controls over wallpaper or sheets. */
    CARD,
    /** Popups and quick panels where text legibility over live webpages is critical. */
    MENU,
    /** Bottom sheets, dialogs, and full-panel overlays. */
    SHEET,
}

private const val LIQUID_SPECULAR_AGSL = """
uniform float2 uSize;
uniform float uDark;
uniform float uIntensity;
uniform float uShift;

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / max(uSize, float2(1.0, 1.0));
    float2 lightPos = float2(0.16 + uShift * 0.25, 0.06);
    float dist = distance(uv, lightPos);
    float caustics = smoothstep(0.95, 0.0, dist) * (0.15 + 0.08 * (1.0 - uIntensity));
    float bottomRim = smoothstep(0.68, 1.0, uv.y) * (uDark > 0.5 ? 0.06 : 0.08);
    float topLeftEdge = smoothstep(0.30, 0.0, length(float2(uv.x, uv.y * 1.45))) * 0.20;
    float lum = caustics + topLeftEdge - bottomRim;
    return half4(half3(1.0, 1.0, 1.0) * half(max(lum, 0.0)), half(max(lum, 0.0) * 0.52));
}
"""

/**
 * Shared iOS-27-inspired Liquid Glass surface used across the entire Noiruse browser:
 * - Real 24-28dp backdrop blur + slight saturation boost over Compose layers (Start Page wallpaper) via Haze 2.2.
 * - AGSL specular/caustic rim highlight on Android 13+ (API 33+).
 * - Thin dark outer hairline + bright top-left specular rim + soft layered shadow.
 * - Responds live to the user's Clear-to-Tinted slider, Reduce Transparency, and Increase Contrast toggles,
 *   while enforcing readable minimum tints on [GlassTier.MENU] and [GlassTier.SHEET] over live webpages.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = NoiruseRadius.Menu,
    strong: Boolean = false,
    tier: GlassTier = if (strong) GlassTier.SHEET else GlassTier.BAR,
    elevation: Dp = when (tier) {
        GlassTier.BAR -> NoiruseElevation.bar
        GlassTier.CARD -> NoiruseElevation.card
        GlassTier.MENU -> NoiruseElevation.menu
        GlassTier.SHEET -> NoiruseElevation.sheet
    },
    fillOverride: Color? = null,
    pageTintColor: Color? = null,
    borderHighlightColor: Color? = null,
    contourGlow: Boolean = false,
    hazeStateOverride: HazeState? = null,
    highlightShift: Float = 0f,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val glass = NoiruseThemeTokens.glass
    val config = NoiruseThemeTokens.glassConfig
    val performanceTier = NoiruseThemeTokens.performanceTier
    val activeHazeState = hazeStateOverride ?: LocalNoiruseHazeState.current
    val useRealBlur = activeHazeState != null &&
        !config.reduceTransparency &&
        fillOverride == null &&
        performanceTier.allowRealTimeBlur
    val intensity = config.intensity.coerceIn(0f, 1f)
    val tintIsDark = pageTintColor?.let { it.luminance() < 0.45f } ?: glass.isDark

    val baseFill = when {
        fillOverride != null -> {
            if (config.reduceTransparency) fillOverride.copy(alpha = 0.98f) else fillOverride
        }
        config.reduceTransparency -> {
            when {
                pageTintColor != null -> pageTintColor.copy(alpha = 0.97f)
                tintIsDark -> Color(0xFA121722)
                else -> Color(0xFAF2F5FB)
            }
        }
        pageTintColor != null -> {
            val alpha = when (tier) {
                GlassTier.MENU, GlassTier.SHEET -> (0.88f + 0.09f * intensity).coerceIn(0.88f, 0.97f)
                GlassTier.CARD -> (0.68f + 0.24f * intensity).coerceIn(0.65f, 0.94f)
                GlassTier.BAR -> (0.52f + 0.30f * intensity).coerceIn(0.50f, 0.84f)
            }
            pageTintColor.copy(alpha = alpha)
        }
        useRealBlur -> {
            // Subtle genuine glass over blurred Start Page wallpaper via Haze 2.2
            val alpha = when (tier) {
                GlassTier.MENU -> (0.48f + 0.34f * intensity).coerceIn(0.46f, 0.86f)
                GlassTier.SHEET -> (0.52f + 0.34f * intensity).coerceIn(0.50f, 0.88f)
                GlassTier.CARD -> (0.22f + 0.38f * intensity).coerceIn(0.18f, 0.68f)
                GlassTier.BAR -> (0.16f + 0.38f * intensity).coerceIn(0.14f, 0.62f)
            }
            if (tintIsDark) Color(0xFF0E131D).copy(alpha = alpha) else Color(0xFFFFFFFF).copy(alpha = alpha)
        }
        else -> {
            // Live webpage fallback without Haze pixels: keep menus/sheets dense & super legible
            val alpha = when (tier) {
                GlassTier.MENU -> (0.86f + 0.10f * intensity).coerceIn(0.86f, 0.96f)
                GlassTier.SHEET -> (0.90f + 0.07f * intensity).coerceIn(0.90f, 0.97f)
                GlassTier.CARD -> (0.68f + 0.22f * intensity).coerceIn(0.66f, 0.92f)
                GlassTier.BAR -> (0.54f + 0.28f * intensity).coerceIn(0.52f, 0.84f)
            }
            if (tintIsDark) Color(0xFF131823).copy(alpha = alpha) else Color(0xFFF6F9FE).copy(alpha = alpha)
        }
    }

    val isFrostedTier = tier == GlassTier.SHEET || tier == GlassTier.CARD
    val blurModifier = if (useRealBlur && activeHazeState != null) {
        val blurStyle = remember(intensity, isFrostedTier, performanceTier) {
            val targetSat = if (isFrostedTier) NoiruseBlur.frostedSaturation else NoiruseBlur.liquidSaturation
            val baseRadius = if (isFrostedTier) NoiruseBlur.frostedRadius else NoiruseBlur.liquidRadius
            val targetRadius = baseRadius * performanceTier.blurRadiusScale
            val satFilter = ColorFilter.colorMatrix(
                ColorMatrix().apply { setToSaturation(targetSat) },
            )
            HazeBlurStyle {
                blurRadius(targetRadius)
                colorEffects(
                    listOf(
                        HazeColorEffect.colorFilter(satFilter),
                    ),
                )
            }
        }
        Modifier.hazeBlur(
            input = HazeInput.Sources(activeHazeState),
            style = blurStyle,
        )
    } else {
        Modifier
    }

    val contrastBoost = if (config.increaseContrast) 1.35f else 1f
    val topRim = (if (tintIsDark) Color(0x9CFFFFFF) else Color(0xFCFFFFFF)).let {
        it.copy(alpha = (it.alpha * contrastBoost).coerceAtMost(1f))
    }
    val midRim = if (tintIsDark) Color(0x2BFFFFFF) else Color(0x5EFFFFFF)
    val bottomRim = if (tintIsDark) Color(0x38FFFFFF) else Color(0x360F1522)
    val outerHairline = if (tintIsDark) Color(0x6E000000) else Color(0x240F1522)

    val rimBrush = remember(borderHighlightColor, contourGlow, tintIsDark, topRim, midRim, bottomRim) {
        when {
            borderHighlightColor != null -> Brush.linearGradient(
                colors = listOf(
                    borderHighlightColor.copy(alpha = 0.94f),
                    borderHighlightColor.copy(alpha = 0.44f),
                    borderHighlightColor.copy(alpha = 0.72f),
                ),
            )
            contourGlow -> NoiruseGradients.contourGlow(isDark = tintIsDark)
            else -> Brush.linearGradient(
                colors = listOf(topRim, midRim, bottomRim),
            )
        }
    }

    val agslShader = remember(performanceTier.allowAgslShader) {
        if (performanceTier.allowAgslShader && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(LIQUID_SPECULAR_AGSL) }.getOrNull()
        } else {
            null
        }
    }

    val sheenColor = if (tintIsDark) Color(0x28FFFFFF) else Color(0x7AFFFFFF)
    val effectiveElevation = (if (config.reduceTransparency) elevation * 0.55f else elevation) * performanceTier.elevationScale

    Box(
        modifier = modifier
            .shadow(
                elevation = effectiveElevation,
                shape = shape,
                ambientColor = glass.glassShadow,
                spotColor = glass.glassShadow,
            )
            .clip(shape)
            .then(blurModifier)
            .background(baseFill)
            .drawBehind {
                if (!config.reduceTransparency) {
                    if (performanceTier.allowAgslShader && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && agslShader != null) {
                        agslShader.setFloatUniform("uSize", size.width, size.height)
                        agslShader.setFloatUniform("uDark", if (tintIsDark) 1f else 0f)
                        agslShader.setFloatUniform("uIntensity", intensity)
                        agslShader.setFloatUniform("uShift", highlightShift)
                        drawRect(brush = ShaderBrush(agslShader))
                    } else {
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(sheenColor, Color.Transparent),
                                start = Offset(highlightShift * size.width * 0.35f, 0f),
                                end = Offset(size.width * 0.7f, size.height * 0.7f),
                            ),
                        )
                    }
                }
            }
            .border(width = 0.65.dp, color = outerHairline, shape = shape)
            .border(
                width = when {
                    config.increaseContrast -> 1.3.dp
                    contourGlow -> 1.15.dp
                    else -> 0.85.dp
                },
                brush = rimBrush,
                shape = shape,
            ),
        contentAlignment = contentAlignment,
        content = content,
    )
}

/**
 * Tactile spring scale + subtle specular glow while pressed, interruptible midway.
 */
fun Modifier.liquidPress(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = NoiruseMotion.PRESS_SCALE,
): Modifier = composed {
    val reduceMotion = LocalNoiruseReduceMotion.current
    val pressed by interactionSource.collectIsPressedAsState()
    val scaleSpec = NoiruseMotion.adaptive<Float>(reduceMotion, NoiruseMotion.pressSpring<Float>())
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduceMotion) pressedScale else 1f,
        animationSpec = scaleSpec,
        label = "liquidPressScale",
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (pressed) 0.14f else 0f,
        animationSpec = scaleSpec,
        label = "liquidPressGlow",
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .drawWithContent {
            drawContent()
            if (glowAlpha > 0.005f) {
                drawRect(Color.White.copy(alpha = glowAlpha))
            }
        }
}

/**
 * Applies smooth RenderEffect blur-to-sharp only on Android 12+ (API 31+).
 */
fun Modifier.progressiveBlur(radius: Dp): Modifier {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && radius > 0.dp) {
        this.blur(radius)
    } else {
        this
    }
}

/**
 * Reusable spring-driven drag-to-dismiss bottom sheet container for consistent Liquid Glass sheets.
 * Supports velocity-aware downward fling-to-dismiss, smooth scrim fade as the sheet descends,
 * and system Reduce Motion via [LocalNoiruseReduceMotion].
 */
@Composable
fun DraggableGlassSheetScrim(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (dragModifier: Modifier) -> Unit,
) {
    val glass = NoiruseThemeTokens.glass
    val reduceMotion = LocalNoiruseReduceMotion.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val dragOffsetY = remember { Animatable(0f) }
    val dismissThresholdPx = with(density) { 110.dp.toPx() }
    val flingVelocityPxPerSec = with(density) { 820.dp.toPx() }
    val settleSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sheetSpring<Float>())

    val dragModifier = Modifier
        .offset { IntOffset(0, dragOffsetY.value.roundToInt().coerceAtLeast(0)) }
        .pointerInput(dismissThresholdPx, flingVelocityPxPerSec, reduceMotion) {
            val velocityTracker = androidx.compose.ui.input.pointer.util.VelocityTracker()
            detectVerticalDragGestures(
                onDragStart = {
                    velocityTracker.resetTracking()
                },
                onDragEnd = {
                    val velocityY = velocityTracker.calculateVelocity().y
                    if (dragOffsetY.value >= dismissThresholdPx || velocityY >= flingVelocityPxPerSec) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onDismiss()
                    } else {
                        scope.launch {
                            dragOffsetY.animateTo(0f, settleSpec)
                        }
                    }
                },
                onDragCancel = {
                    scope.launch { dragOffsetY.animateTo(0f, settleSpec) }
                },
                onVerticalDrag = { change, dragAmount ->
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    val next = (dragOffsetY.value + dragAmount).coerceAtLeast(0f)
                    if (next > 0f) change.consume()
                    scope.launch { dragOffsetY.snapTo(next) }
                },
            )
        }

    LaunchedEffect(Unit) { dragOffsetY.snapTo(0f) }

    val dragFade = (dragOffsetY.value / (dismissThresholdPx * 2.4f)).coerceIn(0f, 0.72f)
    val scrimColor = glass.glassScrim.copy(alpha = (glass.glassScrim.alpha * (1f - dragFade)).coerceAtLeast(0f))

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(scrimColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        content(dragModifier)
    }
}

@Composable
fun SheetGrabHandle(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .width(40.dp)
            .height(4.5.dp)
            .clip(NoiruseRadius.Pill)
            .background(
                androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
            ),
    )
}

/**
 * Returns a high-contrast foreground color (icon/text) suitable for rendering on top of
 * an optional dynamically sampled webpage background color.
 */
@Composable
fun glassContentColor(pageTintColor: Color?): Color {
    val glass = NoiruseThemeTokens.glass
    val contrast = NoiruseThemeTokens.glassConfig.increaseContrast
    return if (pageTintColor != null) {
        if (pageTintColor.luminance() < 0.45f) {
            if (contrast) Color.White else Color(0xFFF5F7FB)
        } else {
            if (contrast) Color.Black else Color(0xFF10131A)
        }
    } else {
        glass.iconPrimary
    }
}

@Composable
fun glassMutedContentColor(pageTintColor: Color?): Color {
    val glass = NoiruseThemeTokens.glass
    val contrast = NoiruseThemeTokens.glassConfig.increaseContrast
    return if (pageTintColor != null) {
        if (pageTintColor.luminance() < 0.45f) {
            Color(0xFFF5F7FB).copy(alpha = if (contrast) 0.88f else 0.72f)
        } else {
            Color(0xFF10131A).copy(alpha = if (contrast) 0.84f else 0.62f)
        }
    } else {
        glass.iconPrimary.copy(alpha = if (contrast) 0.86f else 0.70f)
    }
}
