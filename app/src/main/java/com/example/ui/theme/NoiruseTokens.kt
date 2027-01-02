package com.example.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Central design tokens for Noiruse's iOS Liquid Glass + ColorOS 17 Frosted Fluid system.
 * Single source of truth for corner radii, spacing, elevation, blur materials, and vivid gradients.
 */
object NoiruseRadius {
    val sheetTop: Dp = 36.dp
    val menu: Dp = 28.dp
    val card: Dp = 24.dp
    val tile: Dp = 20.dp
    val control: Dp = 16.dp
    val inner: Dp = 14.dp
    val badge: Dp = 12.dp
    val micro: Dp = 8.dp

    val Pill = RoundedCornerShape(50)
    val Circle = CircleShape
    val Sheet = RoundedCornerShape(topStart = sheetTop, topEnd = sheetTop)
    val Menu = RoundedCornerShape(menu)
    val Card = RoundedCornerShape(card)
    val Tile = RoundedCornerShape(tile)
    val Control = RoundedCornerShape(control)
    val Inner = RoundedCornerShape(inner)
    val Badge = RoundedCornerShape(badge)
    val Micro = RoundedCornerShape(micro)
    val dialog: Dp = menu

    /**
     * Concentric inner radius helper: innerRadius = outerRadius - padding, clamped safely.
     */
    fun concentric(outer: Dp, padding: Dp): Dp = (outer - padding).coerceAtLeast(micro)

    fun concentricShape(outer: Dp, padding: Dp) = RoundedCornerShape(concentric(outer, padding))
}

object NoiruseSpacing {
    val xxs: Dp = 4.dp
    val xs: Dp = 8.dp
    val sm: Dp = 12.dp
    val md: Dp = 16.dp
    val lg: Dp = 24.dp
    val xl: Dp = 32.dp
    val xxl: Dp = 40.dp
    val minTouchTarget: Dp = 48.dp
}

object NoiruseElevation {
    val none: Dp = 0.dp
    val chip: Dp = 6.dp
    val card: Dp = 10.dp
    val bar: Dp = 14.dp
    val capsule: Dp = 16.dp
    val menu: Dp = 18.dp
    val sheet: Dp = 22.dp
}

/**
 * Specifications for Noiruse's two distinct glass materials:
 * 1. Liquid Glass ([liquidRadius], [liquidSaturation]) — crisp floating chrome: bars, buttons, menus.
 * 2. Frosted Glass ([frostedRadius], [frostedSaturation]) — calm readable surfaces: sheets, panels, dialogs.
 */
object NoiruseBlur {
    val liquidRadius: Dp = 20.dp
    const val liquidSaturation: Float = 1.88f

    val frostedRadius: Dp = 36.dp
    const val frostedSaturation: Float = 1.65f
}

object NoiruseGradients {
    /** Vivid blue -> violet -> pink brand accent gradient for active controls and badges. */
    val accent = Brush.linearGradient(
        colors = listOf(NoiruseBlue, NoiruseViolet, NoirusePink),
    )

    val accentDark = Brush.linearGradient(
        colors = listOf(NoiruseAzureBright, NoiruseVioletBright, NoirusePinkBright),
    )

    /** Smooth cool blue -> teal gradient for privacy, security, and download progress. */
    val tealBlue = Brush.linearGradient(
        colors = listOf(NoiruseBlue, NoiruseTeal),
    )

    val tealBlueDark = Brush.linearGradient(
        colors = listOf(NoiruseAzureBright, NoiruseTealBright),
    )

    /** Vivid address-bar loading progress indicator gradient (blue -> violet -> pink). */
    val progressBar = Brush.horizontalGradient(
        colors = listOf(NoiruseBlue, NoiruseViolet, NoirusePink),
    )

    val progressBarDark = Brush.horizontalGradient(
        colors = listOf(NoiruseAzureBright, NoiruseVioletBright, NoirusePinkBright),
    )

    /** Subtle multi-stop violet/blue/pink aura for Start Page hero cards and selected items. */
    fun contourGlow(isDark: Boolean): Brush = Brush.linearGradient(
        colors = if (isDark) {
            listOf(
                NoiruseAzureBright.copy(alpha = 0.55f),
                NoiruseVioletBright.copy(alpha = 0.45f),
                NoirusePinkBright.copy(alpha = 0.35f),
                NoiruseTealBright.copy(alpha = 0.35f),
            )
        } else {
            listOf(
                NoiruseBlue.copy(alpha = 0.45f),
                NoiruseViolet.copy(alpha = 0.36f),
                NoirusePink.copy(alpha = 0.28f),
                NoiruseTeal.copy(alpha = 0.30f),
            )
        },
        start = Offset(0f, 0f),
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
    )

    /** Soft vivid multi-color wallpaper fallback (never flat white or dead black). */
    fun minimalWallpaperColors(isDark: Boolean): List<Color> = if (isDark) {
        listOf(
            Color(0xFF0A1024),
            Color(0xFF15193B),
            Color(0xFF1F163D),
            Color(0xFF0D2538),
        )
    } else {
        listOf(
            Color(0xFFE5EEFF),
            Color(0xFFEFE8FF),
            Color(0xFFFFE9F4),
            Color(0xFFE0F7F5),
        )
    }

    /** Vivid icon-badge gradients for Settings & Start Page rows. */
    val badgeBlue = Brush.linearGradient(listOf(Color(0xFF0A84FF), Color(0xFF4F46E5)))
    val badgeViolet = Brush.linearGradient(listOf(Color(0xFF8B5CF6), Color(0xFFEC4899)))
    val badgeTeal = Brush.linearGradient(listOf(Color(0xFF0D9488), Color(0xFF0EA5E9)))
    val badgePink = Brush.linearGradient(listOf(Color(0xFFEC4899), Color(0xFFF43F5E)))
    val badgeIndigo = Brush.linearGradient(listOf(Color(0xFF6366F1), Color(0xFF38BDF8)))
    val badgeAmber = Brush.linearGradient(listOf(Color(0xFFF59E0B), Color(0xFFEF4444)))
    val badgeEmerald = Brush.linearGradient(listOf(Color(0xFF10B981), Color(0xFF0EA5E9)))
    val badgeDanger = Brush.linearGradient(listOf(Color(0xFFEF4444), Color(0xFFDC2626)))
}

/**
 * Shared translucent glass surface tints, specular highlights, and reader palettes
 * so UI components never scatter hardcoded Color(0x...) literals.
 */
object NoiruseSurfaceTokens {
    fun trackInactive(isDark: Boolean): Color = if (isDark) Color(0x38FFFFFF) else Color(0x28101828)
    fun sliderTrack(isDark: Boolean): Color = if (isDark) Color(0x32FFFFFF) else Color(0x22101828)
    fun chipIdle(isDark: Boolean): Color = if (isDark) Color(0x26FFFFFF) else Color(0x180F1522)
    fun controlSubtle(isDark: Boolean): Color = if (isDark) Color(0x1EFFFFFF) else Color(0x140F1522)
    fun controlFilled(isDark: Boolean): Color = if (isDark) Color(0x28FFFFFF) else Color(0x180F1522)
    fun controlHover(isDark: Boolean): Color = if (isDark) Color(0x34FFFFFF) else Color(0x220F1522)
    fun thumbShadow(isDark: Boolean): Color = if (isDark) Color(0x66000000) else Color(0x400F172A)
    fun chipShadow(): Color = Color(0x55000000)
    fun thumbGradient(): Brush = Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFEAF0FA)))
    fun selectedRim(): Brush = Brush.linearGradient(listOf(Color(0xC2FFFFFF), Color(0x40FFFFFF)))
    fun dangerTint(isDark: Boolean): Color = if (isDark) Color(0x38EF4444) else Color(0x1FDC2626)
    fun dangerBorder(isDark: Boolean): Color = if (isDark) Color(0x99F87171) else Color(0x88DC2626)
    fun dangerText(isDark: Boolean): Color = if (isDark) Color(0xFFFF8585) else Color(0xFFB91C1C)
    fun onLightPageInk(): Color = Color(0xFF10131A)
    fun scrim(isDark: Boolean): Color = if (isDark) Color(0x9904060B) else Color(0x660F172A)
}

object NoiruseReaderTokens {
    val sepiaBackground = Color(0xFFF6EFE2)
    val sepiaForeground = Color(0xFF33291E)
    val darkBackground = Color(0xFF0E1117)
    val darkForeground = Color(0xFFEDEFF5)
    val lightBackground = Color(0xFFFCFCFE)
    val lightForeground = Color(0xFF141820)
}

