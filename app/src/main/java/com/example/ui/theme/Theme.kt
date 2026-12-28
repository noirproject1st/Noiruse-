package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.ThemeMode

@Immutable
data class NoiruseGlassColors(
    val isDark: Boolean,
    val glassFill: Color,
    val glassFillStrong: Color,
    val glassFillInput: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    val glassInnerSheen: Color,
    val glassDivider: Color,
    val glassScrim: Color,
    val glassShadow: Color,
    val tabCardPlaceholder: Color,
    val iconPrimary: Color,
    val iconDisabled: Color,
    val secureTint: Color,
    val warningTint: Color,
    val dangerTint: Color,
    val accentSoft: Color,
    val progressTrack: Color,
)

private val DarkGlassColors = NoiruseGlassColors(
    isDark = true,
    glassFill = Color(0xCC161C28),
    glassFillStrong = Color(0xE6151B27),
    glassFillInput = Color(0x30FFFFFF),
    glassBorderTop = Color(0x47FFFFFF),
    glassBorderBottom = Color(0x14FFFFFF),
    glassInnerSheen = Color(0x1AFFFFFF),
    glassDivider = Color(0x1EFFFFFF),
    glassScrim = Color(0x9E06080D),
    glassShadow = Color(0x66000000),
    tabCardPlaceholder = Color(0xFF151C28),
    iconPrimary = Color(0xFFF3F6FC),
    iconDisabled = Color(0x4D9AA6BA),
    secureTint = NoiruseSecureGreenDark,
    warningTint = NoiruseWarningAmberDark,
    dangerTint = NoiruseDangerRedDark,
    accentSoft = NoiruseAzureSoftDark,
    progressTrack = Color(0x28FFFFFF),
)

private val LightGlassColors = NoiruseGlassColors(
    isDark = false,
    glassFill = Color(0xD8F8FAFF),
    glassFillStrong = Color(0xF0FFFFFF),
    glassFillInput = Color(0x140F1522),
    glassBorderTop = Color(0xE6FFFFFF),
    glassBorderBottom = Color(0x220F1522),
    glassInnerSheen = Color(0x80FFFFFF),
    glassDivider = Color(0x1A0F1522),
    glassScrim = Color(0x80DCE4F2),
    glassShadow = Color(0x260F172A),
    tabCardPlaceholder = Color(0xFFEAF0F9),
    iconPrimary = Color(0xFF0F1522),
    iconDisabled = Color(0x4D5D6A7F),
    secureTint = NoiruseSecureGreenLight,
    warningTint = NoiruseWarningAmberLight,
    dangerTint = NoiruseDangerRedLight,
    accentSoft = NoiruseAzureSoftLight,
    progressTrack = Color(0x1A0F1522),
)

val LocalNoiruseGlassColors = staticCompositionLocalOf { DarkGlassColors }

private val NoiruseDarkScheme = darkColorScheme(
    primary = NoiruseAzureBright,
    onPrimary = Color(0xFF041A33),
    primaryContainer = NoiruseAzureSoftDark,
    onPrimaryContainer = NoiruseInk,
    secondary = NoiruseInkMuted,
    onSecondary = NoiruseObsidian,
    background = NoiruseObsidian,
    onBackground = NoiruseInk,
    surface = NoiruseObsidianSurface,
    onSurface = NoiruseInk,
    surfaceVariant = NoiruseObsidianElevated,
    onSurfaceVariant = NoiruseInkMuted,
    outline = Color(0x33FFFFFF),
    error = NoiruseDangerRedDark,
    onError = NoiruseObsidian,
)

private val NoiruseLightScheme = lightColorScheme(
    primary = NoiruseAzure,
    onPrimary = Color.White,
    primaryContainer = NoiruseAzureSoftLight,
    onPrimaryContainer = NoiruseCharcoal,
    secondary = NoiruseSlateMuted,
    onSecondary = Color.White,
    background = NoirusePearl,
    onBackground = NoiruseCharcoal,
    surface = NoirusePearlSurface,
    onSurface = NoiruseCharcoal,
    surfaceVariant = NoirusePearlElevated,
    onSurfaceVariant = NoiruseSlateMuted,
    outline = Color(0x240F1522),
    error = NoiruseDangerRedLight,
    onError = Color.White,
)

private val NoiruseShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun NoiruseTheme(
    themeMode: ThemeMode = ThemeMode.AUTO,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.AUTO -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colorScheme = if (isDark) NoiruseDarkScheme else NoiruseLightScheme
    val glassColors = if (isDark) DarkGlassColors else LightGlassColors

    CompositionLocalProvider(LocalNoiruseGlassColors provides glassColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NoiruseTypography,
            shapes = NoiruseShapes,
            content = content,
        )
    }
}

object NoiruseThemeTokens {
    val glass: NoiruseGlassColors
        @Composable get() = LocalNoiruseGlassColors.current
}
