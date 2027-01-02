package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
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
import com.example.ui.theme.LocalNoiruseReduceMotion
import com.example.ui.theme.NoiruseElevation
import com.example.ui.theme.NoiruseGradients
import com.example.ui.theme.NoiruseRadius
import com.example.ui.theme.NoiruseSpacing
import com.example.ui.theme.NoiruseThemeTokens
import com.example.ui.theme.staggeredAppear
import com.example.util.UrlResolver
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.io.File
import kotlin.math.abs

/**
 * Clean iOS-Safari-style Liquid Glass Start Page backed by real Haze 2.2 backdrop blur over the
 * chosen wallpaper. Top utility buttons (Privacy Report, Settings, Theme cycle) live in the "•••"
 * menu so nothing crowds or clips at the screen edges, and a small "Edit" pill sits at the bottom.
 */
@Composable
fun StartPageView(
    themeMode: ThemeMode,
    wallpaper: StartWallpaper = StartWallpaper.DEFAULT,
    customWallpaperPath: String? = null,
    showFavorites: Boolean = true,
    showFrequentlyVisited: Boolean = true,
    favorites: List<BookmarkEntity> = emptyList(),
    frequentlyVisited: List<HistoryEntryEntity> = emptyList(),
    totalTrackersBlocked: Int = 0,
    onSelectThemeMode: (ThemeMode) -> Unit = {},
    onFocusSearch: () -> Unit = {},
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
    val reduceMotion = LocalNoiruseReduceMotion.current
    val performanceTier = NoiruseThemeTokens.performanceTier
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val hazeState = rememberHazeState()
    val listState = rememberLazyListState()
    val tiltParallax by rememberTiltParallaxOffset(enabled = !reduceMotion && performanceTier.allowTiltParallax)
    val maxTiltShiftPx = with(density) { 12.dp.toPx() }
    val maxScrollShiftPx = with(density) { 48.dp.toPx() }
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
        painterResource(R.drawable.ic_noiruse_logo)
    } else {
        null
    }

    val isWallpaperBright = wallpaper == StartWallpaper.SAND ||
        (!glass.isDark && wallpaper != StartWallpaper.AURORA)
    val headingColor = if (isWallpaperBright && !glass.isDark) {
        Color(0xFF0E131D)
    } else if (wallpaper == StartWallpaper.AURORA) {
        Color(0xFFF6F8FD)
    } else {
        MaterialTheme.colorScheme.onBackground
    }
    val subheadingColor = headingColor.copy(alpha = 0.72f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Wallpaper + subtle readability gradient marked as the Haze blur source.
        // Overscan + render-phase scroll & tilt parallax keep edges sealed at 60/120Hz.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (!reduceMotion) {
                        val approxScrollPx = (listState.firstVisibleItemIndex * 220f + listState.firstVisibleItemScrollOffset)
                        val scrollShift = (-approxScrollPx * 0.14f).coerceIn(-maxScrollShiftPx, 0f)
                        scaleX = 1.09f
                        scaleY = 1.09f
                        translationX = tiltParallax.x * maxTiltShiftPx
                        translationY = scrollShift + (tiltParallax.y * maxTiltShiftPx)
                    }
                }
                .hazeSource(state = hazeState),
        ) {
            if (wallpaperModel != null) {
                AsyncImage(
                    model = wallpaperModel,
                    contentDescription = null,
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = if (glass.isDark) {
                                    listOf(
                                        Color(0x5205080E),
                                        Color(0x28060912),
                                        Color(0x99060910),
                                    )
                                } else {
                                    listOf(
                                        Color(0x24FFFFFF),
                                        Color(0x14F2F6FF),
                                        Color(0x66E7EEF9),
                                    )
                                },
                            ),
                        ),
                )
            } else {
                // Soft vivid multi-color wallpaper gradient so liquid glass glows richly (never flat white)
                val stops = NoiruseGradients.minimalWallpaperColors(isDark = glass.isDark)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(colors = stops),
                        ),
                )
                // Soft radial color orbs for rich glass refraction underneath
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    (if (glass.isDark) Color(0xFF4F46E5) else Color(0xFF60A5FA)).copy(alpha = if (glass.isDark) 0.28f else 0.24f),
                                    Color.Transparent,
                                ),
                                center = androidx.compose.ui.geometry.Offset(180f, 360f),
                                radius = 780f,
                            ),
                        ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    (if (glass.isDark) Color(0xFFEC4899) else Color(0xFFF472B6)).copy(alpha = if (glass.isDark) 0.22f else 0.18f),
                                    Color.Transparent,
                                ),
                                center = androidx.compose.ui.geometry.Offset(900f, 1180f),
                                radius = 720f,
                            ),
                        ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    (if (glass.isDark) Color(0xFF14B8A6) else Color(0xFF2DD4BF)).copy(alpha = if (glass.isDark) 0.20f else 0.18f),
                                    Color.Transparent,
                                ),
                                center = androidx.compose.ui.geometry.Offset(260f, 1780f),
                                radius = 680f,
                            ),
                        ),
                )
            }
        }

        CompositionLocalProvider(LocalNoiruseHazeState provides hazeState) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .testTag("start_page_list"),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 34.dp,
                    bottom = 128.dp,
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                // Clean Safari-style app mark + title header
                item(key = "header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .staggeredAppear(index = 0)
                            .graphicsLayer {
                                if (!reduceMotion) {
                                    val headerScroll = if (listState.firstVisibleItemIndex == 0) {
                                        listState.firstVisibleItemScrollOffset.toFloat()
                                    } else {
                                        260f
                                    }
                                    translationY = headerScroll * 0.18f - (tiltParallax.y * maxTiltShiftPx * 0.25f)
                                    translationX = -tiltParallax.x * maxTiltShiftPx * 0.25f
                                    alpha = (1f - (headerScroll / 220f)).coerceIn(0.25f, 1f)
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        LiquidGlassSurface(
                            modifier = Modifier.size(44.dp),
                            shape = RoundedCornerShape(14.dp),
                            elevation = 10.dp,
                        ) {
                            AsyncImage(
                                model = R.drawable.ic_noiruse_logo,
                                contentDescription = stringResource(R.string.app_name),
                                placeholder = logoPreviewPainter,
                                error = logoPreviewPainter,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(14.dp)),
                            )
                        }
                        Text(
                            text = stringResource(R.string.start_title),
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = headingColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (isPrivateMode) {
                    item(key = "private_mode_notice") {
                        LiquidGlassSurface(
                            shape = NoiruseRadius.Card,
                            tier = GlassTier.CARD,
                            contourGlow = true,
                            elevation = NoiruseElevation.card,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 600.dp)
                                .staggeredAppear(index = 1)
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

                // Favorites icon grid
                if (showFavorites) {
                    item(key = "favorites_section") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 600.dp)
                                .staggeredAppear(index = 1)
                                .testTag("start_favorites_section"),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.start_favorites_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = headingColor,
                            )
                            val chunked = remember(favorites) { favorites.chunked(4) }
                            if (favorites.isEmpty()) {
                                LiquidGlassSurface(
                                    shape = NoiruseRadius.Card,
                                    tier = GlassTier.CARD,
                                    elevation = NoiruseElevation.card,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.start_favorites_empty),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = subheadingColor,
                                            modifier = Modifier.weight(1f).padding(end = 12.dp),
                                        )
                                        AddFavoriteTile(onClick = { showAddFavoriteDialog = true })
                                    }
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    chunked.forEachIndexed { rowIdx, rowItems ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            rowItems.forEach { fav ->
                                                FavoriteTile(
                                                    bookmark = fav,
                                                    labelColor = headingColor,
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
                                                        labelColor = subheadingColor,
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
                                                    labelColor = subheadingColor,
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

                // Frequently Visited glass card (real visits only)
                if (showFrequentlyVisited && frequentlyVisited.isNotEmpty()) {
                    item(key = "frequent_section") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 600.dp)
                                .staggeredAppear(index = 2)
                                .testTag("start_frequent_section"),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.start_frequently_visited_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = headingColor,
                            )
                            LiquidGlassSurface(
                                shape = NoiruseRadius.Card,
                                tier = GlassTier.CARD,
                                elevation = NoiruseElevation.card,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                    frequentlyVisited.take(6).forEachIndexed { idx, entry ->
                                        if (idx > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp)
                                                    .height(0.6.dp)
                                                    .background(glass.glassDivider),
                                            )
                                        }
                                        val host = UrlResolver.displayHost(entry.url)
                                        val monogram = host.firstOrNull()?.uppercaseChar()?.toString() ?: "W"
                                        val badgeColor = monogramColor(host)
                                        val rowInteraction = remember { MutableInteractionSource() }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .liquidPress(rowInteraction, pressedScale = 0.98f)
                                                .clickable(
                                                    interactionSource = rowInteraction,
                                                    indication = null,
                                                    onClick = {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        onOpenUrl(entry.url)
                                                    },
                                                )
                                                .padding(horizontal = 14.dp, vertical = 11.dp)
                                                .testTag("frequent_item_${entry.id}"),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .clip(NoiruseRadius.Badge)
                                                    .background(
                                                        Brush.linearGradient(
                                                            colors = listOf(badgeColor, badgeColor.copy(alpha = 0.72f)),
                                                        ),
                                                    ),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = monogram,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = Color.White,
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(NoiruseSpacing.sm))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = entry.title.ifBlank { host },
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = headingColor,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = host,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = subheadingColor,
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
                                                color = subheadingColor,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Privacy Report glass card (real blocked tracker count)
                item(key = "privacy_report_card") {
                    val privacyInteraction = remember { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .staggeredAppear(index = 3),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.start_privacy_card_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = headingColor,
                        )
                        LiquidGlassSurface(
                            shape = NoiruseRadius.Card,
                            tier = GlassTier.CARD,
                            contourGlow = true,
                            elevation = NoiruseElevation.card,
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidPress(privacyInteraction, pressedScale = 0.97f)
                                .clip(NoiruseRadius.Card)
                                .clickable(
                                    interactionSource = privacyInteraction,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onOpenPrivacyReport()
                                    },
                                )
                                .testTag("start_privacy_card"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = NoiruseSpacing.md, vertical = NoiruseSpacing.md),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                NoiruseIconBadge(
                                    icon = Icons.Rounded.Shield,
                                    brush = NoiruseGradients.badgeTeal,
                                    size = 42.dp,
                                    iconSize = 22.dp,
                                    contentDescription = stringResource(R.string.start_privacy_card_title),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = when (totalTrackersBlocked) {
                                            0 -> stringResource(R.string.start_privacy_card_empty)
                                            1 -> stringResource(R.string.start_privacy_card_single)
                                            else -> stringResource(R.string.start_privacy_card_count, totalTrackersBlocked)
                                        },
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = headingColor,
                                    )
                                    Text(
                                        text = stringResource(R.string.privacy_report_title),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = subheadingColor,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = subheadingColor,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }

                // Small centered Edit glass pill at the bottom (mirrors iOS Safari Start Page)
                item(key = "edit_pill") {
                    val editInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .staggeredAppear(index = 4),
                        contentAlignment = Alignment.Center,
                    ) {
                        LiquidGlassSurface(
                            shape = RoundedCornerShape(50),
                            elevation = 8.dp,
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .height(48.dp)
                                .liquidPress(editInteraction, pressedScale = 0.94f)
                                .clip(RoundedCornerShape(50))
                                .clickable(
                                    interactionSource = editInteraction,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onOpenCustomize()
                                    },
                                )
                                .testTag("start_edit_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(R.string.start_edit_button),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = headingColor,
                                    maxLines = 1,
                                    softWrap = false,
                                )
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
    labelColor: Color,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val host = UrlResolver.displayHost(bookmark.url)
    val label = bookmark.title.ifBlank { host }
    val monogram = label.firstOrNull()?.uppercaseChar()?.toString() ?: "S"
    val badgeColor = monogramColor(host)
    val removeLabel = stringResource(R.string.bookmark_remove_favorite)
    val interaction = remember { MutableInteractionSource() }
    var menuOpen by remember { mutableStateOf(false) }

    Box(modifier = modifier, contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .liquidPress(interaction, pressedScale = 0.90f)
                .semantics {
                    customActions = listOf(
                        CustomAccessibilityAction(removeLabel) {
                            onRemove()
                            true
                        },
                    )
                }
                .combinedClickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = onClick,
                    onLongClick = { menuOpen = true },
                )
                .padding(vertical = 4.dp, horizontal = 2.dp)
                .testTag("favorite_tile_${bookmark.id}"),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LiquidGlassSurface(
                shape = NoiruseRadius.Tile,
                tier = GlassTier.CARD,
                elevation = NoiruseElevation.chip,
                modifier = Modifier.size(62.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    badgeColor.copy(alpha = 0.30f),
                                    badgeColor.copy(alpha = 0.14f),
                                ),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = monogram,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = badgeColor,
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = labelColor.copy(alpha = 0.92f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
        NoiruseGlassDropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
        ) {
            NoiruseGlassDropdownItem(
                text = removeLabel,
                leadingIcon = Icons.Rounded.Close,
                destructive = true,
                onClick = {
                    menuOpen = false
                    onRemove()
                },
            )
        }
    }
}

@Composable
private fun AddFavoriteTile(
    labelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(NoiruseRadius.Tile)
            .liquidPress(interaction, pressedScale = 0.90f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .testTag("start_add_favorite_button"),
    ) {
        LiquidGlassSurface(
            shape = NoiruseRadius.Tile,
            elevation = 6.dp,
            modifier = Modifier.size(60.dp),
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
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.start_add_favorite),
            style = MaterialTheme.typography.labelSmall,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun monogramColor(seed: String): Color {
    val palette = listOf(
        Color(0xFF0A84FF),
        Color(0xFF8B5CF6),
        Color(0xFFEC4899),
        Color(0xFF0D9488),
        Color(0xFF4F46E5),
        Color(0xFFF59E0B),
    )
    return palette[abs(seed.hashCode()) % palette.size]
}
