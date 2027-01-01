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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
    val haptics = LocalHapticFeedback.current
    val pinnedTabs = remember(tabs) { tabs.filter { it.isPinned } }
    val regularTabs = remember(tabs) { tabs.filter { !it.isPinned } }
    val hasUnpinnedTabs = regularTabs.isNotEmpty()

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(NoiruseMotion.sharedSpring()) +
            scaleIn(
                initialScale = 1.08f,
                animationSpec = NoiruseMotion.sharedSpring(),
            ),
        exit = fadeOut(NoiruseMotion.exitSpring()) +
            scaleOut(
                targetScale = 1.05f,
                animationSpec = NoiruseMotion.exitSpring(),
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
                        LazyVerticalGrid(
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
                        TextButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onCloseAll()
                            },
                            enabled = hasUnpinnedTabs,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("close_all_tabs_button"),
                        ) {
                            Text(
                                text = stringResource(
                                    if (isPrivateMode) R.string.private_close_all else R.string.nav_close_all_tabs,
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (hasUnpinnedTabs) {
                                    glass.dangerTint
                                } else {
                                    glass.iconDisabled
                                },
                            )
                        }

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

                        TextButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onDone()
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("tab_grid_done_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.nav_done),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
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

                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_unpin_tab)) },
                            leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onUnpin(tab.id)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.nav_close_tab)) },
                            leadingIcon = { Icon(Icons.Rounded.Close, contentDescription = null) },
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
    onClick: () -> Unit,
    onClose: () -> Unit,
    onTogglePin: () -> Unit,
    onMoveToGroup: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = NoiruseThemeTokens.glass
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
            .offset { IntOffset(offsetX.value.roundToInt(), 0) }
            .graphicsLayer {
                alpha = 1f - (progress * 0.55f)
                rotationZ = (offsetX.value / dismissThresholdPx) * 4.5f
            }
            .pointerInput(tab.id) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        val current = offsetX.value
                        if (abs(current) >= dismissThresholdPx) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            scope.launch {
                                val target = if (current >= 0f) dismissTargetPx else -dismissTargetPx
                                offsetX.animateTo(
                                    target,
                                    spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium),
                                )
                                onClose()
                            }
                        } else {
                            scope.launch {
                                offsetX.animateTo(
                                    0f,
                                    spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                                )
                            }
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            offsetX.animateTo(
                                0f,
                                spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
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
                .clickable(role = Role.Button, onClick = onClick),
            shape = com.example.ui.theme.NoiruseRadius.Card,
            tier = GlassTier.SHEET,
            contourGlow = isActive,
            elevation = if (isActive) 16.dp else 8.dp,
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
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                        ) {
                            if (!isPrivateMode) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(
                                                if (tab.isPinned) R.string.action_unpin_tab else R.string.action_pin_tab,
                                            ),
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.PushPin, contentDescription = null)
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onTogglePin()
                                    },
                                )
                                groups.filter { it.id != activeGroupId }.forEach { group ->
                                    DropdownMenuItem(
                                        text = {
                                            Text("${stringResource(R.string.action_move_to_group)}: ${group.name}")
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onMoveToGroup(group.id)
                                        },
                                    )
                                }
                            }
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.nav_close_tab)) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Close, contentDescription = null)
                                },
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
