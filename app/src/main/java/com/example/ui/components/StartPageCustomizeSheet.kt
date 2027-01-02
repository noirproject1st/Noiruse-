package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.StartWallpaper
import com.example.ui.theme.NoiruseElevation
import com.example.ui.theme.NoiruseGradients
import com.example.ui.theme.NoiruseRadius
import com.example.ui.theme.NoiruseThemeTokens
import java.io.File

@Composable
fun StartPageCustomizeSheet(
    wallpaper: StartWallpaper,
    customWallpaperPath: String?,
    showFavorites: Boolean,
    showFrequentlyVisited: Boolean,
    onSelectWallpaper: (StartWallpaper) -> Unit,
    onPickCustomPhoto: () -> Unit,
    onToggleFavorites: (Boolean) -> Unit,
    onToggleFrequentlyVisited: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = NoiruseThemeTokens.glass
    val defaultPreview = if (glass.isDark) {
        R.drawable.img_noiruse_backdrop_dark_1798477373870
    } else {
        R.drawable.img_noiruse_backdrop_light_1798477375381
    }

    DraggableGlassSheetScrim(
        onDismiss = onDismiss,
        modifier = modifier,
    ) { dragModifier ->
        LiquidGlassSurface(
            modifier = dragModifier
                .widthIn(max = 540.dp)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 14.dp)
                .clickable(enabled = false, onClick = {})
                .testTag("start_customize_sheet"),
            shape = RoundedCornerShape(NoiruseRadius.sheetTop),
            tier = GlassTier.SHEET,
            elevation = NoiruseElevation.sheet,
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                SheetGrabHandle(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 10.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.start_customize_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("customize_sheet_close"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Section visibility toggles
                CustomizeToggleRow(
                    label = stringResource(R.string.start_favorites_title),
                    checked = showFavorites,
                    tag = "toggle_favorites_switch",
                    onCheckedChange = onToggleFavorites,
                )
                Spacer(modifier = Modifier.height(8.dp))
                CustomizeToggleRow(
                    label = stringResource(R.string.start_frequently_visited_title),
                    checked = showFrequentlyVisited,
                    tag = "toggle_frequent_switch",
                    onCheckedChange = onToggleFrequentlyVisited,
                )

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = stringResource(R.string.start_wallpaper_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(modifier = Modifier.height(12.dp))

                val presets = listOf(
                    WallpaperOption(StartWallpaper.DEFAULT, stringResource(R.string.wallpaper_default), defaultPreview),
                    WallpaperOption(StartWallpaper.AURORA, stringResource(R.string.wallpaper_aurora), R.drawable.img_wallpaper_aurora_1798479450065),
                    WallpaperOption(StartWallpaper.SAND, stringResource(R.string.wallpaper_sand), R.drawable.img_wallpaper_sand_1798479449515),
                    WallpaperOption(StartWallpaper.MINIMAL, stringResource(R.string.wallpaper_minimal), null),
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.testTag("wallpaper_presets_row"),
                ) {
                    items(presets, key = { it.wallpaper.storageKey }) { option ->
                        WallpaperPresetTile(
                            label = option.label,
                            model = option.drawableRes,
                            selected = wallpaper == option.wallpaper,
                            tag = "wallpaper_preset_${option.wallpaper.storageKey}",
                            onClick = { onSelectWallpaper(option.wallpaper) },
                        )
                    }
                    if (!customWallpaperPath.isNullOrBlank() && File(customWallpaperPath).exists()) {
                        item(key = "custom_existing") {
                            WallpaperPresetTile(
                                label = stringResource(R.string.wallpaper_custom),
                                model = File(customWallpaperPath),
                                selected = wallpaper == StartWallpaper.CUSTOM,
                                tag = "wallpaper_preset_custom",
                                onClick = { onSelectWallpaper(StartWallpaper.CUSTOM) },
                            )
                        }
                    }
                    item(key = "pick_photo") {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(72.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable(onClick = onPickCustomPhoto)
                                .testTag("wallpaper_pick_photo_button"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.75f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(glass.glassFillInput),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AddPhotoAlternate,
                                    contentDescription = stringResource(R.string.wallpaper_pick_photo),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.wallpaper_pick_photo),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class WallpaperOption(
    val wallpaper: StartWallpaper,
    val label: String,
    val drawableRes: Int?,
)

@Composable
private fun CustomizeToggleRow(
    label: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    val glass = NoiruseThemeTokens.glass
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(NoiruseRadius.Tile)
            .background(glass.glassFillInput.copy(alpha = 0.65f))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        NoiruseGlassSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag),
        )
    }
}

@Composable
private fun WallpaperPresetTile(
    label: String,
    model: Any?,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(72.dp)
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.75f)
                .clip(shape)
                .border(if (selected) 2.dp else 1.dp, borderColor, shape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (model != null) {
                AsyncImage(
                    model = model,
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                val isDark = NoiruseThemeTokens.glass.isDark
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(NoiruseGradients.minimalWallpaperColors(isDark)),
                        ),
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
