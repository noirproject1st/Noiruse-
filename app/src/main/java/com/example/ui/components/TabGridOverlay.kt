package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.TabEntity
import com.example.data.TabGroupEntity
import com.example.ui.theme.LocalNoiruseReduceMotion
import com.example.ui.theme.NoiruseMotion
import com.example.ui.theme.NoiruseThemeTokens
import com.example.util.UrlResolver
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun TabGridOverlay(
    visible: Boolean,
    tabs: List<TabEntity>,
    groups: List<TabGroupEntity>,
    activeGroupId: String,
    activeGroupName: String,
    activeTabId: String?,
    recentlyClosedCount: Int,
    thumbnailsVersion: Int,
    getThumbnailFile: (String) -> File,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onTogglePinTab: (String) -> Unit,
    onMoveTabToGroup: (String, String) -> Unit,
    onOpenGroupsSheet: () -> Unit,
    onOpenRecentlyClosed: () -> Unit,
    onNewTab: () -> Unit,
    onCloseAll: () -> Unit,
    onDone: () -> Unit,
    isPrivateMode: Boolean = false,
    privateLockEnabled: Boolean = false,
    onTogglePrivateMode: (Boolean) -> Unit = {},
    onLockPrivateNow: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val glass = NoiruseThemeTokens.glass
    val reduceMotion = LocalNoiruseReduceMotion.current
    val matchedGeometry = LocalNoiruseMatchedGeometry.current
    val haptics = LocalHapticFeedback.current
    val pinnedTabs = remember(tabs) { tabs.filter { it.isPinned } }
    val regularTabs = remember(tabs) { tabs.filter { !it.isPinned } }
    val hasUnpinnedTabs = regularTabs.isNotEmpty()
    val cardOrigin = transformOriginForAnchor(
        anchor = matchedGeometry?.activeTabCardRect,
        containerSize = matchedGeometry?.rootSize ?: androidx.compose.ui.unit.IntSize.Zero,
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sharedSpring())) +
            scaleIn(
                initialScale = if (reduceMotion) 1f else 0.90f,
                transformOrigin = cardOrigin,
                animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sharedSpring()),
            ),
        exit = fadeOut(NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.exitSpring())) +
            scaleOut(
                targetScale = if (reduceMotion) 1f else 0.88f,
                transformOrigin = cardOrigin,
                animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.exitSpring()),
            ),
        modifier = modifier.fillMaxSize(),
    ) {
        val backdropBrush = if (glass.isDark) {
            androidx.compose.ui.graphics.Brush.verticalGradient(
                colors = listOf(
                    androidx.compose.ui.graphics.Color(0xFA0A0E16),
                    androidx.compose.ui.graphics.Color(0xF8101624),
                    androidx.compose.ui.graphics.Color(0xFA090C13),
                ),
            )
        } else {
            androidx.compose.ui.graphics.Brush.verticalGradient(
                colors = listOf(
                    androidx.compose.ui.graphics.Color(0xFAEBF0F9),
                    androidx.compose.ui.graphics.Color(0xF8F4F7FC),
                    androidx.compose.ui.graphics.Color(0xFAE8EEF8),
                ),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(backdropBrush),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
            ) {
                // Header with Tab Group picker / Private switcher + Lock or Recently Closed button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (isPrivateMode) {
                        LiquidGlassSurface(
                            shape = com.example.ui.theme.NoiruseRadius.Pill,
                            tier = GlassTier.MENU,
                            contourGlow = true,
                            elevation = 8.dp,
                            borderHighlightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(48.dp)
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(R.string.private_mode_badge),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "· ${tabs.size}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        LiquidGlassSurface(
                            shape = com.example.ui.theme.NoiruseRadius.Pill,
                            tier = GlassTier.MENU,
                            elevation = 8.dp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(role = Role.Button, onClick = onOpenGroupsSheet)
                                .testTag("tab_group_picker_pill"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(48.dp)
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FolderOpen,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = activeGroupName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "· ${tabs.size}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isPrivateMode && privateLockEnabled) {
                            IconButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onLockPrivateNow()
                                },
                                modifier = Modifier.testTag("private_lock_now_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = stringResource(R.string.private_lock_now),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        if (!isPrivateMode) {
                            IconButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onOpenRecentlyClosed()
                                },
                                modifier = Modifier.testTag("recently_closed_button"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = stringResource(R.string.recently_closed_desc),
                                        tint = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    if (recentlyClosedCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Segmented Regular / Private mode toggle pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    LiquidGlassSurface(
                        shape = com.example.ui.theme.NoiruseRadius.Pill,
                        tier = GlassTier.MENU,
                        elevation = 6.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            ModeSegmentChip(
                                label = stringResource(R.string.regular_mode_label),
                                selected = !isPrivateMode,
                                tag = "tab_mode_regular",
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onTogglePrivateMode(false)
                                },
                            )
                            ModeSegmentChip(
                                label = stringResource(R.string.private_mode_label),
                                selected = isPrivateMode,
                                showLockIcon = true,
                                tag = "tab_mode_private",
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onTogglePrivateMode(true)
                                },
                            )
                        }
                    }
                }

                if (regularTabs.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.swipe_to_close_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f),
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(bottom = 8.dp),
                    )
                }

                // Adaptive tab grid with sleek Pinned strip + regular tab cards
                if (tabs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.Tab,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(40.dp),
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.tab_grid_empty_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.tab_grid_empty_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        val columns = when {
                            maxWidth >= 900.dp -> 4
                            maxWidth >= 600.dp -> 3
                            else -> 2
                        }
                        val gridState = rememberLazyGridState()
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Fixed(columns),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 4.dp,
                                bottom = 112.dp,
                            ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("tab_grid_list"),
                        ) {
                            if (pinnedTabs.isNotEmpty()) {
                                item(
                                    key = "pinned_strip_header",
                                    span = { GridItemSpan(maxLineSpan) },
                                ) {
                                    PinnedTabsStrip(
                                        pinnedTabs = pinnedTabs,
                                        activeTabId = activeTabId,
                                        onSelectTab = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectTab(it)
                                        },
                                        onUnpin = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onTogglePinTab(it)
                                        },
                                        onClose = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onCloseTab(it)
                                        },
                                    )
                                }
                            }

                            items(regularTabs, key = { it.id }) { tab ->
                                val isActive = tab.id == activeTabId
                                val thumbFile = remember(tab.id, thumbnailsVersion) {
                                    getThumbnailFile(tab.id)
                                }
                                TabPreviewCard(
                                    tab = tab,
                                    groups = groups,
                                    activeGroupId = activeGroupId,
                                    isActive = isActive,
                                    isPrivateMode = isPrivateMode,
                                    thumbnailFile = thumbFile,
                                    thumbnailsVersion = thumbnailsVersion,
                                    gridState = gridState,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectTab(tab.id)
                                    },
                                    onClose = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onCloseTab(tab.id)
                                    },
                                    onTogglePin = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onTogglePinTab(tab.id)
                                    },
                                    onMoveToGroup = { targetGroupId ->
                                        onMoveTabToGroup(tab.id, targetGroupId)
                                    },
                                    modifier = Modifier.animateItem(
                                        placementSpec = NoiruseMotion.placementSpring(),
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            // Floating bottom tab-overview dock
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                LiquidGlassSurface(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = com.example.ui.theme.NoiruseRadius.Pill,
                    tier = GlassTier.BAR,
                    elevation = 16.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        NoiruseGlassTextButton(
                            label = stringResource(
                                if (isPrivateMode) R.string.private_close_all else R.string.nav_close_all_tabs,
                            ),
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onCloseAll()
                            },
                            enabled = hasUnpinnedTabs,
                            destructive = hasUnpinnedTabs,
                            tint = glass.iconDisabled,
                            modifier = Modifier.testTag("close_all_tabs_button"),
                        )

                        IconButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onNewTab()
                            },
                            modifier = Modifier.testTag("tab_grid_new_tab_button"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = stringResource(R.string.nav_new_tab),
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }

                        NoiruseGlassTextButton(
                            label = stringResource(R.string.nav_done),
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onDone()
                            },
                            modifier = Modifier.testTag("tab_grid_done_button"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PinnedTabsStrip(
    pinnedTabs: List<TabEntity>,
    activeTabId: String?,
    onSelectTab: (String) -> Unit,
    onUnpin: (String) -> Unit,
    onClose: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp)
            .testTag("pinned_tabs_strip"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 2.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.PushPin,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = stringResource(R.string.pinned_section_title),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(pinnedTabs, key = { it.id }) { tab ->
                val isActive = tab.id == activeTabId
                val label = when {
                    tab.isBlank -> stringResource(R.string.new_tab_title)
                    else -> UrlResolver.displayHost(tab.url).ifBlank { tab.title }
                }
                var menuOpen by remember { mutableStateOf(false) }

                Box {
                    LiquidGlassSurface(
                        shape = com.example.ui.theme.NoiruseRadius.Tile,
                        tier = GlassTier.MENU,
                        contourGlow = isActive,
                        elevation = if (isActive) 12.dp else 6.dp,
                        borderHighlightColor = if (isActive) MaterialTheme.colorScheme.primary else null,
                        modifier = Modifier
                            .clip(com.example.ui.theme.NoiruseRadius.Tile)
                            .clickable { onSelectTab(tab.id) }
                            .testTag("pinned_tab_${tab.id}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .height(48.dp)
                                .padding(start = 12.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (UrlResolver.isSecure(tab.url)) {
                                    Icons.Rounded.Lock
                                } else {
                                    Icons.Rounded.Public
                                },
                                contentDescription = null,
                                tint = if (isActive) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 120.dp),
                            )
                            IconButton(
                                onClick = { menuOpen = true },
                                modifier = Modifier.testTag("pinned_menu_${tab.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreHoriz,
                                    contentDescription = stringResource(R.string.action_tab_options),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }

                    NoiruseGlassDropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                    ) {
                        NoiruseGlassDropdownItem(
                            text = stringResource(R.string.action_unpin_tab),
                            leadingIcon = Icons.Rounded.PushPin,
                            onClick = {
                                menuOpen = false
                                onUnpin(tab.id)
                            },
                        )
                        NoiruseGlassDropdownItem(
                            text = stringResource(R.string.nav_close_tab),
                            leadingIcon = Icons.Rounded.Close,
                            destructive = true,
                            onClick = {
                                menuOpen = false
                                onClose(tab.id)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabPreviewCard(
    tab: TabEntity,
    groups: List<TabGroupEntity>,
    activeGroupId: String,
    isActive: Boolean,
    isPrivateMode: Boolean,
    thumbnailFile: File,
    thumbnailsVersion: Int,
    gridState: LazyGridState,
    onClick: () -> Unit,
    onClose: () -> Unit,
    onTogglePin: () -> Unit,
    onMoveToGroup: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = NoiruseThemeTokens.glass
    val reduceMotion = LocalNoiruseReduceMotion.current
    val performanceTier = NoiruseThemeTokens.performanceTier
    val matchedGeometry = LocalNoiruseMatchedGeometry.current
    var cardBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    val titleText = when {
        tab.title.isNotBlank() -> tab.title
        !tab.isBlank -> UrlResolver.displayHost(tab.url)
        else -> stringResource(R.string.new_tab_title)
    }
    val hostText = if (tab.isBlank) "" else UrlResolver.displayHost(tab.url)
    val isSecure = UrlResolver.isSecure(tab.url)
    val hasThumbnail = !isPrivateMode && !tab.isBlank && thumbnailFile.exists()
    var menuExpanded by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val offsetX = remember { Animatable(0f) }
    val dismissThresholdPx = with(density) { 108.dp.toPx() }
    val dismissTargetPx = with(density) { 360.dp.toPx() }
    val progress = (abs(offsetX.value) / dismissThresholdPx).coerceIn(0f, 1f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .reportAnchorRect { rect ->
                cardBounds = rect
                if (isActive) matchedGeometry?.activeTabCardRect = rect
            }
            .offset { IntOffset(offsetX.value.roundToInt(), 0) }
            .graphicsLayer {
                alpha = 1f - (progress * 0.55f)
                if (!reduceMotion && performanceTier.allow3dCardDepth) {
                    cameraDistance = 14f * density.density
                    val layoutInfo = gridState.layoutInfo
                    val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == tab.id }
                    val normFromCenter = if (itemInfo != null && layoutInfo.viewportEndOffset > 0) {
                        val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) * 0.5f
                        val itemCenter = itemInfo.offset.y + itemInfo.size.height * 0.5f
                        ((itemCenter - viewportCenter) / viewportCenter.coerceAtLeast(1f)).coerceIn(-1f, 1f)
                    } else {
                        0f
                    }
                    val scrollScale = 1f - (abs(normFromCenter) * 0.032f)
                    val activeLift = if (isActive) 1.016f else 1f
                    scaleX = scrollScale * activeLift
                    scaleY = scrollScale * activeLift
                    rotationX = -normFromCenter * 4.2f
                    val swipeFraction = offsetX.value / dismissThresholdPx
                    rotationY = swipeFraction * 13.5f
                    rotationZ = swipeFraction * 4.5f
                }
            }
            .pointerInput(tab.id, reduceMotion) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        val current = offsetX.value
                        if (abs(current) >= dismissThresholdPx) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            scope.launch {
                                val target = if (current >= 0f) dismissTargetPx else -dismissTargetPx
                                offsetX.animateTo(
                                    target,
                                    NoiruseMotion.adaptive(reduceMotion, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium)),
                                )
                                onClose()
                            }
                        } else {
                            scope.launch {
                                offsetX.animateTo(
                                    0f,
                                    NoiruseMotion.adaptive(reduceMotion, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)),
                                )
                            }
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            offsetX.animateTo(
                                0f,
                                NoiruseMotion.adaptive(reduceMotion, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)),
                            )
                        }
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        scope.launch { offsetX.snapTo(offsetX.value + dragAmount) }
                    },
                )
            }
            .testTag("tab_card_${tab.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.76f)
                .clip(com.example.ui.theme.NoiruseRadius.Card)
                .clickable(
                    role = Role.Button,
                    onClick = {
                        cardBounds?.let { matchedGeometry?.activeTabCardRect = it }
                        onClick()
                    },
                ),
            shape = com.example.ui.theme.NoiruseRadius.Card,
            tier = GlassTier.SHEET,
            contourGlow = isActive,
            elevation = if (isActive) 18.dp else 8.dp,
            borderHighlightColor = if (isActive) MaterialTheme.colorScheme.primary else null,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (hasThumbnail) {
                    val context = LocalContext.current
                    val thumbRequest = remember(thumbnailFile, thumbnailsVersion) {
                        ImageRequest.Builder(context)
                            .data(thumbnailFile)
                            .memoryCacheKey("${thumbnailFile.absolutePath}_$thumbnailsVersion")
                            .diskCacheKey("${thumbnailFile.absolutePath}_$thumbnailsVersion")
                            .crossfade(true)
                            .build()
                    }
                    AsyncImage(
                        model = thumbRequest,
                        contentDescription = titleText,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(glass.tabCardPlaceholder),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (tab.isBlank) {
                            AsyncImage(
                                model = R.drawable.ic_noiruse_logo,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }
                }

                // Frosted top header bar inside each tab card with accessible 48.dp close & pin controls
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .background(glass.glassFillStrong)
                        .padding(start = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!tab.isBlank) {
                        Icon(
                            imageVector = if (isSecure) Icons.Rounded.Lock else Icons.Rounded.Public,
                            contentDescription = null,
                            tint = if (isSecure) glass.secureTint else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                    }
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.testTag("tab_options_${tab.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreHoriz,
                                contentDescription = stringResource(R.string.action_tab_options),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        NoiruseGlassDropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                        ) {
                            if (!isPrivateMode) {
                                NoiruseGlassDropdownItem(
                                    text = stringResource(
                                        if (tab.isPinned) R.string.action_unpin_tab else R.string.action_pin_tab,
                                    ),
                                    leadingIcon = Icons.Rounded.PushPin,
                                    onClick = {
                                        menuExpanded = false
                                        onTogglePin()
                                    },
                                )
                                groups.filter { it.id != activeGroupId }.forEach { group ->
                                    NoiruseGlassDropdownItem(
                                        text = "${stringResource(R.string.action_move_to_group)}: ${group.name}",
                                        leadingIcon = Icons.Rounded.FolderOpen,
                                        onClick = {
                                            menuExpanded = false
                                            onMoveToGroup(group.id)
                                        },
                                    )
                                }
                            }
                            NoiruseGlassDropdownItem(
                                text = stringResource(R.string.nav_close_tab),
                                leadingIcon = Icons.Rounded.Close,
                                destructive = true,
                                onClick = {
                                    menuExpanded = false
                                    onClose()
                                },
                            )
                        }
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("close_tab_${tab.id}"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(glass.glassFillInput),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.nav_close_tab),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = hostText.ifBlank { stringResource(R.string.new_tab_title) },
            style = MaterialTheme.typography.labelMedium,
            color = if (isActive) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ModeSegmentChip(
    label: String,
    selected: Boolean,
    tag: String,
    showLockIcon: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(50))
            .background(
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0f),
            )
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 18.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (showLockIcon) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
