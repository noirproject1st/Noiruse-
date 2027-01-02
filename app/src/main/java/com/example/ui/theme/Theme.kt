package com.example.ui.theme

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.BrowserGeneralSettings
import com.example.data.ThemeMode
import com.example.ui.components.NoiruseRubberBandOverscrollFactory

@Immutable
data class NoiruseGlassConfig(
    /** 0f = Ultra Clear, 1f = Fully Tinted */
    val intensity: Float = BrowserGeneralSettings.DEFAULT_LIQUID_GLASS_INTENSITY,
    val reduceTransparency: Boolean = false,
    val increaseContrast: Boolean = false,
)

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
    val accentViolet: Color,
    val accentPink: Color,
    val accentTeal: Color,
    val contourGlow: Color,
    val progressTrack: Color,
)

private val DarkGlassColors = NoiruseGlassColors(
    isDark = true,
    // Genuine translucent tint (~26-34% dark slate), never solid flat grey
    glassFill = Color(0x47141A26),
    glassFillStrong = Color(0xB8141A26),
    glassFillInput = Color(0x28FFFFFF),
    glassBorderTop = Color(0x75FFFFFF),
    glassBorderBottom = Color(0x1EFFFFFF),
    glassInnerSheen = Color(0x2BFFFFFF),
    glassDivider = Color(0x24FFFFFF),
    glassScrim = Color(0x8C05070B),
    glassShadow = Color(0x5E000000),
    tabCardPlaceholder = Color(0xFF151C28),
    iconPrimary = Color(0xFFF6F8FD),
    iconDisabled = Color(0x5C9AA6BA),
    secureTint = NoiruseSecureGreenDark,
    warningTint = NoiruseWarningAmberDark,
    dangerTint = NoiruseDangerRedDark,
    accentSoft = NoiruseAzureSoftDark,
    accentViolet = NoiruseVioletBright,
    accentPink = NoirusePinkBright,
    accentTeal = NoiruseTealBright,
    contourGlow = NoiruseVioletBright.copy(alpha = 0.42f),
    progressTrack = Color(0x2EFFFFFF),
)

private val LightGlassColors = NoiruseGlassColors(
    isDark = false,
    // Genuine translucent frosted glass (~22-30% bright white tint), never solid opaque white
    glassFill = Color(0x42FFFFFF),
    glassFillStrong = Color(0xA6F4F7FD),
    glassFillInput = Color(0x1A0F1522),
    glassBorderTop = Color(0xF2FFFFFF),
    glassBorderBottom = Color(0x2E0F1522),
    glassInnerSheen = Color(0x78FFFFFF),
    glassDivider = Color(0x200F1522),
    glassScrim = Color(0x66121A2A),
    glassShadow = Color(0x2A0F172A),
    tabCardPlaceholder = Color(0xFFEAF0F9),
    iconPrimary = Color(0xFF0F1522),
    iconDisabled = Color(0x5248566C),
    secureTint = NoiruseSecureGreenLight,
    warningTint = NoiruseWarningAmberLight,
    dangerTint = NoiruseDangerRedLight,
    accentSoft = NoiruseAzureSoftLight,
    accentViolet = NoiruseViolet,
    accentPink = NoirusePink,
    accentTeal = NoiruseTeal,
    contourGlow = NoiruseBlue.copy(alpha = 0.34f),
    progressTrack = Color(0x1F0F1522),
)

val LocalNoiruseGlassColors = staticCompositionLocalOf { DarkGlassColors }
val LocalNoiruseGlassConfig = staticCompositionLocalOf { NoiruseGlassConfig() }

private val NoiruseDarkScheme = darkColorScheme(
    primary = NoiruseAzureBright,
    onPrimary = Color(0xFF041A33),
    primaryContainer = NoiruseAzureSoftDark,
    onPrimaryContainer = NoiruseInk,
    secondary = NoiruseVioletBright,
    onSecondary = Color(0xFF1E1038),
    secondaryContainer = NoiruseVioletSoftDark,
    onSecondaryContainer = NoiruseInk,
    tertiary = NoiruseTealBright,
    onTertiary = Color(0xFF042220),
    background = NoiruseObsidian,
    onBackground = NoiruseInk,
    surface = NoiruseObsidianSurface,
    onSurface = NoiruseInk,
    surfaceVariant = NoiruseObsidianElevated,
    onSurfaceVariant = NoiruseInkMuted,
    outline = Color(0x36FFFFFF),
    error = NoiruseDangerRedDark,
    onError = NoiruseObsidian,
)

private val NoiruseLightScheme = lightColorScheme(
    primary = NoiruseBlue,
    onPrimary = Color.White,
    primaryContainer = NoiruseAzureSoftLight,
    onPrimaryContainer = NoiruseCharcoal,
    secondary = NoiruseViolet,
    onSecondary = Color.White,
    secondaryContainer = NoiruseVioletSoftLight,
    onSecondaryContainer = NoiruseCharcoal,
    tertiary = NoiruseTeal,
    onTertiary = Color.White,
    background = NoirusePearl,
    onBackground = NoiruseCharcoal,
    surface = NoirusePearlSurface,
    onSurface = NoiruseCharcoal,
    surfaceVariant = NoirusePearlElevated,
    onSurfaceVariant = NoiruseSlateMuted,
    outline = Color(0x260F1522),
    error = NoiruseDangerRedLight,
    onError = Color.White,
)

private val NoiruseShapes = Shapes(
    small = NoiruseRadius.Inner,
    medium = NoiruseRadius.Tile,
    large = NoiruseRadius.Card,
    extraLarge = NoiruseRadius.Menu,
)

@Composable
private fun animatedColorScheme(target: ColorScheme): ColorScheme {
    val spec = NoiruseMotion.sharedSpring<Color>()
    val primary by animateColorAsState(target.primary, spec, label = "schemePrimary")
    val background by animateColorAsState(target.background, spec, label = "schemeBackground")
    val onBackground by animateColorAsState(target.onBackground, spec, label = "schemeOnBackground")
    val surface by animateColorAsState(target.surface, spec, label = "schemeSurface")
    val onSurface by animateColorAsState(target.onSurface, spec, label = "schemeOnSurface")
    val surfaceVariant by animateColorAsState(target.surfaceVariant, spec, label = "schemeSurfaceVariant")
    val onSurfaceVariant by animateColorAsState(target.onSurfaceVariant, spec, label = "schemeOnSurfaceVariant")
    return target.copy(
        primary = primary,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
    )
}

@Composable
fun NoiruseTheme(
    themeMode: ThemeMode = ThemeMode.AUTO,
    glassConfig: NoiruseGlassConfig = NoiruseGlassConfig(),
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.AUTO -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val rawScheme = if (isDark) NoiruseDarkScheme else NoiruseLightScheme
    val colorScheme = animatedColorScheme(rawScheme)
    val baseGlass = if (isDark) DarkGlassColors else LightGlassColors
    val adjustedGlass = if (glassConfig.increaseContrast) {
        baseGlass.copy(
            glassBorderTop = if (isDark) Color(0x99FFFFFF) else Color(0xFFFFFFFF),
            glassBorderBottom = if (isDark) Color(0x4DFFFFFF) else Color(0x660F1522),
            glassDivider = if (isDark) Color(0x44FFFFFF) else Color(0x440F1522),
            iconPrimary = if (isDark) Color.White else Color.Black,
        )
    } else {
        baseGlass
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    fun readReduceMotion(): Boolean = runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }.getOrDefault(false)

    var reduceMotion by remember(context) { mutableStateOf(readReduceMotion()) }
    DisposableEffect(context, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                reduceMotion = readReduceMotion()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val performanceTier = rememberNoirusePerformanceTier()

    val overscrollScope = rememberCoroutineScope()
    val maxOverscrollPullPx = with(LocalDensity.current) { 56.dp.toPx() }
    val overscrollFactory = remember(overscrollScope, maxOverscrollPullPx, reduceMotion) {
        if (reduceMotion) null else NoiruseRubberBandOverscrollFactory(overscrollScope, maxOverscrollPullPx)
    }

    CompositionLocalProvider(
        LocalNoiruseGlassColors provides adjustedGlass,
        LocalNoiruseGlassConfig provides glassConfig,
        LocalNoiruseReduceMotion provides reduceMotion,
        LocalNoirusePerformanceTier provides performanceTier,
        LocalOverscrollFactory provides overscrollFactory,
    ) {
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
    val glassConfig: NoiruseGlassConfig
        @Composable get() = LocalNoiruseGlassConfig.current
    val performanceTier: NoirusePerformanceTier
        @Composable get() = LocalNoirusePerformanceTier.current
}
