package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BrowserGeneralSettings
import com.example.data.BrowserPreferences
import com.example.data.SearchEngine
import com.example.data.ThemeMode
import com.example.ui.theme.NoiruseElevation
import com.example.ui.theme.NoiruseGradients
import com.example.ui.theme.NoiruseRadius
import com.example.ui.theme.NoiruseSpacing
import com.example.ui.theme.NoiruseThemeTokens
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

@Composable
fun SettingsSheet(
    settings: BrowserGeneralSettings,
    effectiveSearchEngine: SearchEngine,
    activeProfileName: String,
    themeMode: ThemeMode,
    onSelectSearchEngine: (SearchEngine) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSetDefaultTextZoom: (Int) -> Unit,
    onToggleDesktopDefault: (Boolean) -> Unit,
    onToggleJavaScript: (Boolean) -> Unit,
    onToggleExternalApps: (Boolean) -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenAutofill: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenPrivacyReport: () -> Unit,
    onOpenSitePermissions: () -> Unit,
    onOpenClearData: () -> Unit,
    onDismiss: () -> Unit,
    onSetLiquidGlassIntensity: (Float) -> Unit = {},
    onToggleReduceTransparency: (Boolean) -> Unit = {},
    onToggleIncreaseContrast: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val glass = NoiruseThemeTokens.glass
    val glassConfig = NoiruseThemeTokens.glassConfig

    DraggableGlassSheetScrim(
        onDismiss = onDismiss,
        modifier = modifier,
    ) { dragModifier ->
        LiquidGlassSurface(
            modifier = dragModifier
                .widthIn(max = 540.dp)
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .navigationBarsPadding()
                .padding(14.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .testTag("settings_sheet"),
            shape = RoundedCornerShape(NoiruseRadius.sheetTop),
            tier = GlassTier.SHEET,
            elevation = NoiruseElevation.sheet,
        ) {
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                SheetGrabHandle(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 8.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("settings_close")) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.testTag("settings_list"),
                ) {
                    item(key = "liquid_glass") {
                        val previewHaze = rememberHazeState()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(glass.glassFillInput, NoiruseRadius.Card)
                                .padding(NoiruseSpacing.sm + 2.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                NoiruseIconBadge(
                                    icon = Icons.Rounded.AutoAwesome,
                                    brush = if (glass.isDark) NoiruseGradients.accentDark else NoiruseGradients.accent,
                                    size = 28.dp,
                                    iconSize = 15.dp,
                                )
                                Text(
                                    text = stringResource(R.string.settings_liquid_glass_title),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }

                            // Live interactive glass preview over a colorful mini swatch with real Haze blur
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(82.dp)
                                    .clip(NoiruseRadius.concentricShape(NoiruseRadius.card, 8.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .hazeSource(previewHaze)
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(
                                                    Color(0xFF0A84FF),
                                                    Color(0xFF8B5CF6),
                                                    Color(0xFFEC4899),
                                                    Color(0xFF14B8A6),
                                                ),
                                            ),
                                        ),
                                )
                                CompositionLocalProvider(LocalNoiruseHazeState provides previewHaze) {
                                    LiquidGlassSurface(
                                        shape = RoundedCornerShape(50),
                                        elevation = 10.dp,
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .height(44.dp)
                                            .testTag("settings_glass_preview"),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.settings_liquid_glass_preview),
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (glass.isDark) Color.White else Color(0xFF0F1522),
                                            modifier = Modifier.padding(horizontal = 22.dp),
                                        )
                                    }
                                }
                            }

                            NoiruseGlassSlider(
                                value = glassConfig.intensity.coerceIn(0f, 1f),
                                onValueChange = onSetLiquidGlassIntensity,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_glass_slider"),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_liquid_glass_ultra_clear),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = stringResource(R.string.settings_liquid_glass_fully_tinted),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            SettingsToggleRow(
                                title = stringResource(R.string.settings_reduce_transparency),
                                subtitle = stringResource(R.string.settings_reduce_transparency_sub),
                                checked = glassConfig.reduceTransparency,
                                tag = "settings_toggle_reduce_transparency",
                                onCheckedChange = onToggleReduceTransparency,
                            )
                            SettingsToggleRow(
                                title = stringResource(R.string.settings_increase_contrast),
                                subtitle = stringResource(R.string.settings_increase_contrast_sub),
                                checked = glassConfig.increaseContrast,
                                tag = "settings_toggle_increase_contrast",
                                onCheckedChange = onToggleIncreaseContrast,
                            )
                        }
                    }

                    item(key = "search_engine") {
                        Text(
                            text = stringResource(R.string.settings_search_engine),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(SearchEngine.entries, key = { it.id }) { engine ->
                                NoiruseGlassChip(
                                    label = engine.displayName,
                                    selected = effectiveSearchEngine == engine,
                                    onClick = { onSelectSearchEngine(engine) },
                                    modifier = Modifier.testTag("settings_engine_${engine.id}"),
                                )
                            }
                        }
                    }

                    item(key = "theme") {
                        Text(
                            text = stringResource(R.string.settings_appearance),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                ThemeMode.AUTO to R.string.theme_system,
                                ThemeMode.LIGHT to R.string.theme_light,
                                ThemeMode.DARK to R.string.theme_dark,
                            ).forEach { (mode, labelRes) ->
                                NoiruseGlassChip(
                                    label = stringResource(labelRes),
                                    selected = themeMode == mode,
                                    onClick = { onSelectThemeMode(mode) },
                                    modifier = Modifier.testTag("settings_theme_${mode.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    item(key = "defaults") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(glass.glassFillInput, NoiruseRadius.Card)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_browsing),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "${stringResource(R.string.text_size_label)}: ${settings.defaultTextZoomPercent}%",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "A-",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                onSetDefaultTextZoom(
                                                    (settings.defaultTextZoomPercent - BrowserPreferences.TEXT_ZOOM_STEP)
                                                        .coerceAtLeast(BrowserPreferences.MIN_TEXT_ZOOM),
                                                )
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                            .testTag("settings_zoom_down"),
                                    )
                                    Text(
                                        text = "A+",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                onSetDefaultTextZoom(
                                                    (settings.defaultTextZoomPercent + BrowserPreferences.TEXT_ZOOM_STEP)
                                                        .coerceAtMost(BrowserPreferences.MAX_TEXT_ZOOM),
                                                )
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                            .testTag("settings_zoom_up"),
                                    )
                                }
                            }
                            SettingsToggleRow(
                                title = stringResource(R.string.settings_desktop_default),
                                subtitle = stringResource(R.string.settings_desktop_default_sub),
                                checked = settings.desktopSiteByDefault,
                                tag = "settings_toggle_desktop",
                                onCheckedChange = onToggleDesktopDefault,
                            )
                            SettingsToggleRow(
                                title = stringResource(R.string.settings_js_enabled),
                                subtitle = stringResource(R.string.settings_js_enabled_sub),
                                checked = settings.javaScriptEnabled,
                                tag = "settings_toggle_js",
                                onCheckedChange = onToggleJavaScript,
                            )
                            SettingsToggleRow(
                                title = stringResource(R.string.settings_external_apps),
                                subtitle = stringResource(R.string.settings_external_apps_sub),
                                checked = settings.openExternalAppsEnabled,
                                tag = "settings_toggle_external",
                                onCheckedChange = onToggleExternalApps,
                            )
                        }
                    }

                    item(key = "links") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(glass.glassFillInput, NoiruseRadius.Card)
                                .padding(vertical = 6.dp),
                        ) {
                            SettingsLinkRow(
                                icon = Icons.Rounded.Person,
                                badgeBrush = NoiruseGradients.badgeViolet,
                                title = stringResource(R.string.profiles_title),
                                subtitle = activeProfileName,
                                tag = "settings_link_profiles",
                                onClick = onOpenProfiles,
                            )
                            SettingsLinkRow(
                                icon = Icons.Rounded.Key,
                                badgeBrush = NoiruseGradients.badgeAmber,
                                title = stringResource(R.string.autofill_title),
                                subtitle = stringResource(R.string.autofill_vault_section),
                                tag = "settings_link_autofill",
                                onClick = onOpenAutofill,
                            )
                            SettingsLinkRow(
                                icon = Icons.Rounded.Download,
                                badgeBrush = NoiruseGradients.badgeBlue,
                                title = stringResource(R.string.downloads_title),
                                subtitle = null,
                                tag = "settings_link_downloads",
                                onClick = onOpenDownloads,
                            )
                            SettingsLinkRow(
                                icon = Icons.Rounded.Tune,
                                badgeBrush = NoiruseGradients.badgeTeal,
                                title = stringResource(R.string.site_permissions_title),
                                subtitle = null,
                                tag = "settings_link_permissions",
                                onClick = {
                                    onDismiss()
                                    onOpenSitePermissions()
                                },
                            )
                            SettingsLinkRow(
                                icon = Icons.Rounded.DeleteSweep,
                                badgeBrush = NoiruseGradients.badgePink,
                                title = stringResource(R.string.clear_data_title),
                                subtitle = null,
                                tag = "settings_link_clear_data",
                                onClick = {
                                    onDismiss()
                                    onOpenClearData()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        NoiruseGlassSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag),
        )
    }
}

@Composable
private fun SettingsLinkRow(
    icon: ImageVector,
    badgeBrush: Brush,
    title: String,
    subtitle: String?,
    tag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NoiruseIconBadge(
            icon = icon,
            brush = badgeBrush,
            size = 34.dp,
            iconSize = 18.dp,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            if (!subtitle.isNullOrBlank()) {
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
