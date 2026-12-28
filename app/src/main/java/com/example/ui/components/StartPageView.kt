package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.browser.LibraryTab
import com.example.data.BookmarkEntity
import com.example.data.HistoryEntryEntity
import com.example.data.StartWallpaper
import com.example.data.ThemeMode
import com.example.ui.theme.NoiruseThemeTokens
import com.example.util.UrlResolver
import java.io.File
import kotlin.math.abs

@Composable
fun StartPageView(
    themeMode: ThemeMode,
    wallpaper: StartWallpaper = StartWallpaper.DEFAULT,
    customWallpaperPath: String? = null,
    showFavorites: Boolean = true,
    showFrequentlyVisited: Boolean = true,
    favorites: List<BookmarkEntity> = emptyList(),
    frequentlyVisited: List<HistoryEntryEntity> = emptyList(),
    onSelectThemeMode: (ThemeMode) -> Unit,
    onFocusSearch: () -> Unit,
    onOpenUrl: (String) -> Unit = {},
    onAddFavorite: (url: String, title: String) -> Unit = { _, _ -> },
    onRemoveFavorite: (String) -> Unit = {},
    onOpenLibraryTab: (LibraryTab) -> Unit = {},
    onOpenCustomize: () -> Unit = {},
    isPrivateMode: Boolean = false,
    onOpenPrivacyReport: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val glass = NoiruseThemeTokens.glass
    val haptics = LocalHapticFeedback.current
    var showAddFavoriteDialog by remember { mutableStateOf(false) }

    val defaultBackdropRes = if (glass.isDark) {
        R.drawable.img_noiruse_backdrop_dark_1798477373870
    } else {
        R.drawable.img_noiruse_backdrop_light_1798477375381
    }
    val customFile = remember(customWallpaperPath) {
        customWallpaperPath?.let { File(it) }?.takeIf { it.exists() }
    }
    val wallpaperModel: Any? = when (wallpaper) {
        StartWallpaper.DEFAULT -> defaultBackdropRes
        StartWallpaper.AURORA -> R.drawable.img_wallpaper_aurora_1798479450065
        StartWallpaper.SAND -> R.drawable.img_wallpaper_sand_1798479449515
        StartWallpaper.CUSTOM -> customFile ?: defaultBackdropRes
        StartWallpaper.MINIMAL -> null
    }
    val previewPainter = if (LocalInspectionMode.current && wallpaperModel is Int) {
        painterResource(wallpaperModel)
    } else {
        null
    }
    val logoPreviewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.ic_noiruse_mark_1798477373219)
    } else {
        null
    }

    Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (wallpaperModel != null) {
            AsyncImage(
                model = wallpaperModel,
                contentDescription = null,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            // Atmospheric readability scrim
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = if (glass.isDark) {
                                listOf(
                                    Color(0x6606090F),
                                    Color(0x4406090F),
                                    Color(0xBB070A10),
                                )
                            } else {
                                listOf(
                                    Color(0x44FFFFFF),
                                    Color(0x22F3F6FC),
                                    Color(0x99EDF2FA),
                                )
                            },
                        ),
                    ),
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 12.dp,
                bottom = 148.dp,
            ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            // Top bar: Customize pill + Theme mode pill
            item(key = "top_controls") {
                Row(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(50),
                        elevation = 8.dp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(
                                role = Role.Button,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onOpenCustomize()
                                },
                            )
                            .testTag("start_customize_button"),
                    ) {
                        Row(
                            modifier = Modifier
                                .height(48.dp)
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = stringResource(R.string.start_customize),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(R.string.start_customize),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LiquidGlassSurface(
                            shape = CircleShape,
                            elevation = 8.dp,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(
                                    role = Role.Button,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onOpenPrivacyReport()
                                    },
                                )
                                .testTag("start_privacy_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = stringResource(R.string.privacy_report_title),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        LiquidGlassSurface(
                            shape = CircleShape,
                            elevation = 8.dp,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(
                                    role = Role.Button,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onOpenSettings()
                                    },
                                )
                                .testTag("start_settings_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = stringResource(R.string.settings_title),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        LiquidGlassSurface(
                            shape = CircleShape,
                            elevation = 8.dp,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(
                                    role = Role.Button,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onOpenSettings()
                                    },
                                )
                                .testTag("start_settings_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = stringResource(R.string.settings_title),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        ThemeModePill(
                            currentMode = themeMode,
                            onSelect = { mode ->
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectThemeMode(mode)
                            },
                        )
                    }
                }
            }

            if (isPrivateMode) {
                item(key = "private_mode_notice") {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(24.dp),
                        strong = true,
                        elevation = 10.dp,
                        borderHighlightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .testTag("start_private_banner"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = stringResource(R.string.private_mode_badge),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.private_mode_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            // Compact Hero brand identity + Search CTA
            item(key = "hero") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp)
                        .padding(top = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    LiquidGlassSurface(
                        modifier = Modifier.size(68.dp),
                        shape = RoundedCornerShape(22.dp),
                        strong = false,
                        elevation = 16.dp,
                    ) {
                        AsyncImage(
                            model = R.drawable.ic_noiruse_mark_1798477373219,
                            contentDescription = stringResource(R.string.app_name),
                            placeholder = logoPreviewPainter,
                            error = logoPreviewPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(22.dp)),
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = stringResource(R.string.start_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = stringResource(R.string.start_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    LiquidGlassSurface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(
                                role = Role.Button,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onFocusSearch()
                                },
                            )
                            .testTag("start_search_cta"),
                        shape = RoundedCornerShape(50),
                        elevation = 10.dp,
                    ) {
                        Row(
                            modifier = Modifier
                                .height(48.dp)
                                .padding(horizontal = 22.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(R.string.start_phase_hint),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            // Quick Library shortcuts row
            item(key = "library_shortcuts") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                ) {
                    val shortcuts = listOf(
                        Triple(LibraryTab.BOOKMARKS, R.string.library_tab_bookmarks, Icons.Rounded.Bookmark),
                        Triple(LibraryTab.READING_LIST, R.string.library_tab_reading_list, Icons.Rounded.MenuBook),
                        Triple(LibraryTab.HISTORY, R.string.library_tab_history, Icons.Rounded.History),
                        Triple(LibraryTab.OFFLINE, R.string.library_tab_offline, Icons.Rounded.DownloadDone),
                    )
                    items(shortcuts, key = { it.first.name }) { (tab, labelRes, icon) ->
                        LiquidGlassSurface(
                            shape = RoundedCornerShape(50),
                            elevation = 6.dp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onOpenLibraryTab(tab)
                                }
                                .testTag("start_shortcut_${tab.name.lowercase()}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(48.dp)
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(labelRes),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            // Favorites Section
            if (showFavorites) {
                item(key = "favorites_section") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .testTag("start_favorites_section"),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.start_favorites_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        val chunked = remember(favorites) { favorites.chunked(4) }
                        if (favorites.isEmpty()) {
                            LiquidGlassSurface(
                                shape = RoundedCornerShape(22.dp),
                                elevation = 8.dp,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = stringResource(R.string.start_favorites_empty),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                                    )
                                    AddFavoriteTile(
                                        onClick = { showAddFavoriteDialog = true },
                                    )
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                chunked.forEachIndexed { rowIdx, rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        rowItems.forEach { fav ->
                                            FavoriteTile(
                                                bookmark = fav,
                                                onClick = { onOpenUrl(fav.url) },
                                                onRemove = { onRemoveFavorite(fav.id) },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        val isLastRow = rowIdx == chunked.lastIndex
                                        if (isLastRow && rowItems.size < 4) {
                                            Box(
                                                modifier = Modifier.weight(1f),
                                                contentAlignment = Alignment.TopCenter,
                                            ) {
                                                AddFavoriteTile(
                                                    onClick = { showAddFavoriteDialog = true },
                                                )
                                            }
                                            repeat(4 - rowItems.size - 1) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        } else if (rowItems.size < 4) {
                                            repeat(4 - rowItems.size) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                                if (favorites.size % 4 == 0) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier.weight(1f),
                                            contentAlignment = Alignment.TopCenter,
                                        ) {
                                            AddFavoriteTile(
                                                onClick = { showAddFavoriteDialog = true },
                                            )
                                        }
                                        repeat(3) { Spacer(modifier = Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Frequently Visited Section (real visit records only — never fake seeded sites)
            if (showFrequentlyVisited && frequentlyVisited.isNotEmpty()) {
                item(key = "frequent_section") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .testTag("start_frequent_section"),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.start_frequently_visited_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        LiquidGlassSurface(
                            shape = RoundedCornerShape(22.dp),
                            elevation = 8.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                frequentlyVisited.take(6).forEach { entry ->
                                    val host = UrlResolver.displayHost(entry.url)
                                    val monogram = host.firstOrNull()?.uppercaseChar()?.toString() ?: "W"
                                    val badgeColor = monogramColor(host)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenUrl(entry.url) }
                                            .padding(horizontal = 14.dp, vertical = 10.dp)
                                            .testTag("frequent_item_${entry.id}"),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(badgeColor.copy(alpha = 0.22f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = monogram,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = badgeColor,
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = entry.title.ifBlank { host },
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = host,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Text(
                                            text = if (entry.visitCount == 1) {
                                                stringResource(R.string.start_visit_count_single)
                                            } else {
                                                stringResource(R.string.start_visit_count, entry.visitCount)
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddFavoriteDialog) {
        AddBookmarkDialog(
            defaultFavorite = true,
            onConfirm = { url, title, _ ->
                showAddFavoriteDialog = false
                onAddFavorite(url, title)
            },
            onDismiss = { showAddFavoriteDialog = false },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavoriteTile(
    bookmark: BookmarkEntity,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val host = UrlResolver.displayHost(bookmark.url)
    val label = bookmark.title.ifBlank { host }
    val monogram = label.firstOrNull()?.uppercaseChar()?.toString() ?: "S"
    val badgeColor = monogramColor(host)
    val removeLabel = stringResource(R.string.bookmark_remove_favorite)
    var menuOpen by remember { mutableStateOf(false) }

    Box(modifier = modifier, contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .semantics {
                    customActions = listOf(
                        CustomAccessibilityAction(removeLabel) {
                            onRemove()
                            true
                        },
                    )
                }
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { menuOpen = true },
                )
                .padding(vertical = 4.dp, horizontal = 2.dp)
                .testTag("favorite_tile_${bookmark.id}"),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(modifier = Modifier.size(60.dp)) {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(18.dp),
                    strong = true,
                    elevation = 8.dp,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(badgeColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = monogram,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = badgeColor,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
        androidx.compose.material3.DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
        ) {
            androidx.compose.material3.DropdownMenuItem(
                text = { Text(removeLabel) },
                leadingIcon = { Icon(Icons.Rounded.Close, contentDescription = null) },
                onClick = {
                    menuOpen = false
                    onRemove()
                },
            )
        }
    }
}

@Composable
private fun AddFavoriteTile(onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("start_add_favorite_button"),
    ) {
        LiquidGlassSurface(
            shape = RoundedCornerShape(18.dp),
            elevation = 6.dp,
            modifier = Modifier.size(56.dp),
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.start_add_favorite),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.start_add_favorite),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun monogramColor(seed: String): Color {
    val palette = listOf(
        Color(0xFF0A84FF),
        Color(0xFF30D158),
        Color(0xFFFF9F0A),
        Color(0xFFBF5AF2),
        Color(0xFFFF375F),
        Color(0xFF64D2FF),
    )
    return palette[abs(seed.hashCode()) % palette.size]
}

@Composable
private fun ThemeModePill(
    currentMode: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
) {
    val toggleDesc = stringResource(R.string.theme_toggle_desc)
    LiquidGlassSurface(
        modifier = Modifier
            .semantics { contentDescription = toggleDesc }
            .testTag("theme_mode_selector"),
        shape = RoundedCornerShape(50),
        elevation = 8.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ThemeOptionButton(
                icon = Icons.Outlined.BrightnessAuto,
                label = stringResource(R.string.theme_system),
                selected = currentMode == ThemeMode.AUTO,
                tag = "theme_auto_button",
                onClick = { onSelect(ThemeMode.AUTO) },
            )
            ThemeOptionButton(
                icon = Icons.Outlined.LightMode,
                label = stringResource(R.string.theme_light),
                selected = currentMode == ThemeMode.LIGHT,
                tag = "theme_light_button",
                onClick = { onSelect(ThemeMode.LIGHT) },
            )
            ThemeOptionButton(
                icon = Icons.Outlined.DarkMode,
                label = stringResource(R.string.theme_dark),
                selected = currentMode == ThemeMode.DARK,
                tag = "theme_dark_button",
                onClick = { onSelect(ThemeMode.DARK) },
            )
        }
    }
}

@Composable
private fun ThemeOptionButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    val glass = NoiruseThemeTokens.glass
    val bgColor by animateColorAsState(
        targetValue = if (selected) glass.accentSoft else Color.Transparent,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "themeBg",
    )
    val tint by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "themeTint",
    )

    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(bgColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
