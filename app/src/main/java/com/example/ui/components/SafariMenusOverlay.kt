package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.BookmarkRemove
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.browser.SitePermissionKind
import com.example.data.SitePermissionEntity
import com.example.data.ThemeMode
import com.example.ui.theme.LocalNoiruseReduceMotion
import com.example.ui.theme.NoiruseMotion
import com.example.ui.theme.NoiruseRadius
import com.example.ui.theme.NoiruseThemeTokens
import com.example.util.ConnectionSecurityInfo
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Right "•••" popup menu that physically morphs out of the bottom-right 48dp circle button
 * using an interruptible spring-driven geometry interpolation (width, height, corner radius,
 * and anchor offset). Strictly follows the Noiruse app theme for consistent readability.
 */
@Composable
fun MoreMenuPopup(
    visible: Boolean,
    isOnStartPage: Boolean,
    isBookmarked: Boolean,
    pageTintColor: Color?,
    onShare: () -> Unit,
    onToggleBookmark: () -> Unit,
    onAddBookmarkTo: () -> Unit,
    onNewTab: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenAllTabs: () -> Unit,
    onDismiss: () -> Unit,
    themeMode: ThemeMode = ThemeMode.AUTO,
    onOpenPrivacyReport: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onCycleThemeMode: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalNoiruseReduceMotion.current
    val morphProgress = remember { Animatable(if (visible) 1f else 0f) }

    LaunchedEffect(visible, reduceMotion) {
        val target = if (visible) 1f else 0f
        if (reduceMotion) {
            morphProgress.snapTo(target)
        } else {
            morphProgress.animateTo(
                targetValue = target,
                animationSpec = if (visible) {
                    NoiruseMotion.sharedSpring()
                } else {
                    NoiruseMotion.exitSpring()
                },
            )
        }
    }

    val p = morphProgress.value.coerceIn(0f, 1.06f)
    if (!visible && p <= 0.01f) return

    val glass = NoiruseThemeTokens.glass
    val density = LocalDensity.current
    var measuredMenuHeightDp by remember { mutableStateOf(510.dp) }
    val targetMenuHeightDp = measuredMenuHeightDp.coerceIn(220.dp, 540.dp)
    val clamped = p.coerceIn(0f, 1f)
    val isMorphSettled = (visible && p >= 0.99f) || (!visible && p <= 0.01f)

    // Matches live Piece 3 ("•••") bounds with safe fallback when unmeasured
    val matchedGeometry = LocalNoiruseMatchedGeometry.current
    val moreRect = matchedGeometry?.moreButtonRect
    val rootSize = matchedGeometry?.rootSize
    val originSizeDp = if (moreRect != null && moreRect.width > 0f) {
        with(density) { moreRect.width.toDp() }.coerceIn(44.dp, 58.dp)
    } else {
        50.dp
    }
    val originEndDp = if (moreRect != null && rootSize != null && rootSize.width > 0) {
        with(density) { (rootSize.width - moreRect.right).toDp() }.coerceIn(6.dp, 80.dp)
    } else {
        10.dp
    }
    val containerWidth = lerp(originSizeDp, 268.dp, p.coerceAtLeast(0f))
    val containerHeight = lerp(originSizeDp, targetMenuHeightDp, p.coerceAtLeast(0f))
    val cornerRadius = lerp(originSizeDp / 2f, 30.dp, clamped)
    val endPad = lerp(originEndDp, 12.dp, clamped)
    val bottomPad = lerp(6.dp, 64.dp, p.coerceAtLeast(0f))
    val contentAlpha = ((clamped - 0.16f) / 0.70f).coerceIn(0f, 1f)
    val buttonIconAlpha = (1f - clamped / 0.25f).coerceIn(0f, 1f)
    val contentShiftPx = with(density) { (1f - clamped) * 12.dp.toPx() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = (0.20f * clamped).coerceIn(0f, 0.20f)))
            .then(
                if (visible) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    )
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.BottomEnd,
    ) {
        // Constant elevation eliminates per-frame RenderNode shadow rebuilds on 120Hz SD 695
        LiquidGlassSurface(
            shape = RoundedCornerShape(cornerRadius),
            tier = GlassTier.MENU,
            elevation = 16.dp,
            highlightShift = (1f - clamped) * 0.85f,
            contentAlignment = Alignment.BottomEnd,
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(end = endPad, bottom = bottomPad)
                .width(containerWidth)
                .height(containerHeight)
                .clickable(enabled = false, onClick = {})
                .testTag("more_menu_popup"),
        ) {
            // Origin glyph fading out right as the circle expands into the menu
            if (buttonIconAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = buttonIconAlpha },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreHoriz,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            val fg = MaterialTheme.colorScheme.onSurface
            val disabledFg = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
            val dividerColor = glass.glassDivider

            Column(
                modifier = Modifier
                    .requiredWidth(268.dp)
                    .heightIn(max = 540.dp)
                    .onSizeChanged { size ->
                        if (size.height > 0 && isMorphSettled) {
                            measuredMenuHeightDp = with(density) { size.height.toDp() }
                        }
                    }
                    .graphicsLayer {
                        alpha = contentAlpha
                        translationY = contentShiftPx
                    }
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
            ) {
                PopupMenuItemRow(
                    icon = Icons.Rounded.IosShare,
                    label = stringResource(R.string.menu_share),
                    tint = if (isOnStartPage) disabledFg else fg,
                    enabled = !isOnStartPage,
                    tag = "more_menu_share",
                    onClick = {
                        if (!isOnStartPage) {
                            onDismiss()
                            onShare()
                        }
                    },
                )
                PopupMenuItemRow(
                    icon = if (isBookmarked) Icons.Rounded.BookmarkRemove else Icons.Rounded.BookmarkBorder,
                    label = stringResource(
                        if (isBookmarked) R.string.menu_remove_bookmark else R.string.menu_add_to_bookmarks,
                    ),
                    tint = if (isOnStartPage) disabledFg else fg,
                    enabled = !isOnStartPage,
                    tag = "more_menu_bookmark",
                    onClick = {
                        if (!isOnStartPage) {
                            onDismiss()
                            onToggleBookmark()
                        }
                    },
                )
                PopupMenuItemRow(
                    icon = Icons.Rounded.BookmarkAdd,
                    label = stringResource(R.string.menu_add_bookmark_to),
                    tint = if (isOnStartPage) disabledFg else fg,
                    enabled = !isOnStartPage,
                    tag = "more_menu_bookmark_to",
                    onClick = {
                        if (!isOnStartPage) {
                            onAddBookmarkTo()
                        }
                    },
                )

                PopupDivider(dividerColor)

                PopupMenuItemRow(
                    icon = Icons.Rounded.Add,
                    label = stringResource(R.string.menu_new_tab),
                    tint = fg,
                    tag = "more_menu_new_tab",
                    onClick = {
                        onDismiss()
                        onNewTab()
                    },
                )
                PopupMenuItemRow(
                    icon = Icons.Rounded.Lock,
                    label = stringResource(R.string.menu_new_private_tab),
                    tint = fg,
                    tag = "more_menu_new_private_tab",
                    onClick = {
                        onDismiss()
                        onNewPrivateTab()
                    },
                )

                PopupDivider(dividerColor)

                PopupMenuItemRow(
                    icon = Icons.Rounded.Shield,
                    label = stringResource(R.string.menu_privacy_report),
                    tint = fg,
                    tag = "more_menu_privacy_report",
                    onClick = {
                        onDismiss()
                        onOpenPrivacyReport()
                    },
                )
                PopupMenuItemRow(
                    icon = Icons.Rounded.Settings,
                    label = stringResource(R.string.menu_settings),
                    tint = fg,
                    tag = "more_menu_settings",
                    onClick = {
                        onDismiss()
                        onOpenSettings()
                    },
                )
                val themeIcon = when (themeMode) {
                    ThemeMode.AUTO -> Icons.Rounded.BrightnessAuto
                    ThemeMode.LIGHT -> Icons.Rounded.LightMode
                    ThemeMode.DARK -> Icons.Rounded.DarkMode
                }
                val themeLabel = when (themeMode) {
                    ThemeMode.AUTO -> stringResource(R.string.theme_system)
                    ThemeMode.LIGHT -> stringResource(R.string.theme_light)
                    ThemeMode.DARK -> stringResource(R.string.theme_dark)
                }
                PopupMenuItemRow(
                    icon = themeIcon,
                    label = stringResource(R.string.menu_theme_mode, themeLabel),
                    tint = fg,
                    tag = "more_menu_theme",
                    onClick = onCycleThemeMode,
                )

                PopupDivider(dividerColor)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BigMenuActionTile(
                        icon = Icons.Rounded.Book,
                        label = stringResource(R.string.menu_bookmarks),
                        fg = fg,
                        bg = fg.copy(alpha = 0.08f),
                        tag = "more_menu_bookmarks_tile",
                        onClick = {
                            onDismiss()
                            onOpenBookmarks()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    BigMenuActionTile(
                        icon = Icons.Rounded.Layers,
                        label = stringResource(R.string.menu_all_tabs),
                        fg = fg,
                        bg = fg.copy(alpha = 0.08f),
                        tag = "more_menu_all_tabs_tile",
                        onClick = {
                            onDismiss()
                            onOpenAllTabs()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/**
 * Compact panel that springs up above the address capsule when tapping the page-menu icon:
 * Hide Distracting Items, Translate, divider, and bottom row [Find on Page | A | A | •••].
 * Uses the unified Noiruse glass theme without square blur flashes.
 */
@Composable
fun QuickPageMenuPanel(
    visible: Boolean,
    hiddenCount: Int,
    pageTintColor: Color?,
    onHideDistracting: () -> Unit,
    onResetHidden: () -> Unit,
    onTranslateEnglish: () -> Unit,
    onTranslateBangla: () -> Unit,
    onFindOnPage: () -> Unit,
    onDecreaseText: () -> Unit,
    onIncreaseText: () -> Unit,
    onOpenFullPageMenu: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalNoiruseReduceMotion.current
    val morphProgress = remember { Animatable(if (visible) 1f else 0f) }

    LaunchedEffect(visible, reduceMotion) {
        val target = if (visible) 1f else 0f
        if (reduceMotion) {
            morphProgress.snapTo(target)
        } else {
            morphProgress.animateTo(
                targetValue = target,
                animationSpec = if (visible) {
                    NoiruseMotion.sharedSpring()
                } else {
                    NoiruseMotion.exitSpring()
                },
            )
        }
    }

    val p = morphProgress.value.coerceIn(0f, 1.04f)
    if (!visible && p <= 0.01f) return

    val glass = NoiruseThemeTokens.glass
    val density = LocalDensity.current
    val fg = MaterialTheme.colorScheme.onSurface
    val targetPanelHeightDp = if (hiddenCount > 0) 268.dp else 220.dp
    val clamped = p.coerceIn(0f, 1f)

    val cornerRadius = lerp(25.dp, 30.dp, clamped)
    val bottomPad = lerp(6.dp, 64.dp, p.coerceAtLeast(0f))
    val contentAlpha = ((clamped - 0.14f) / 0.72f).coerceIn(0f, 1f)
    val contentShiftPx = with(density) { (1f - clamped) * 14.dp.toPx() }
    val scaleX = 0.86f + 0.14f * clamped
    val scaleY = 0.74f + 0.26f * clamped

    val matchedGeometry = LocalNoiruseMatchedGeometry.current
    val pageRect = matchedGeometry?.pageMenuButtonRect
    val rootSize = matchedGeometry?.rootSize
    val originXFraction = if (pageRect != null && rootSize != null && rootSize.width > 0) {
        (pageRect.center.x / rootSize.width.toFloat()).coerceIn(0.12f, 0.55f)
    } else {
        0.32f
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = (0.20f * clamped).coerceIn(0f, 0.20f)))
            .then(
                if (visible) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    )
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        LiquidGlassSurface(
            shape = RoundedCornerShape(cornerRadius),
            tier = GlassTier.MENU,
            elevation = 16.dp,
            highlightShift = (1f - clamped) * -0.75f,
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(horizontal = 14.dp)
                .padding(bottom = bottomPad)
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    this.scaleX = scaleX
                    this.scaleY = scaleY
                    transformOrigin = TransformOrigin(originXFraction, 1f)
                }
                .height(lerp(50.dp, targetPanelHeightDp, p.coerceAtLeast(0f)))
                .clickable(enabled = false, onClick = {})
                .testTag("quick_page_menu_panel"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = contentAlpha
                        translationY = contentShiftPx
                    }
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
            ) {
                    PopupMenuItemRow(
                        icon = Icons.Rounded.VisibilityOff,
                        label = stringResource(R.string.quick_hide_distracting),
                        tint = fg,
                        tag = "quick_menu_hide_distracting",
                        onClick = onHideDistracting,
                    )
                    if (hiddenCount > 0) {
                        PopupMenuItemRow(
                            icon = Icons.Rounded.Visibility,
                            label = stringResource(R.string.quick_hide_clear_all, hiddenCount),
                            tint = MaterialTheme.colorScheme.primary,
                            tag = "quick_menu_restore_hidden",
                            onClick = {
                                onDismiss()
                                onResetHidden()
                            },
                        )
                    }
                    PopupMenuItemRow(
                        icon = Icons.Rounded.Translate,
                        label = stringResource(R.string.quick_translate_en),
                        tint = fg,
                        tag = "quick_menu_translate_en",
                        onClick = onTranslateEnglish,
                    )
                    PopupMenuItemRow(
                        icon = Icons.Rounded.Translate,
                        label = stringResource(R.string.quick_translate_bn),
                        tint = fg,
                        tag = "quick_menu_translate_bn",
                        onClick = onTranslateBangla,
                    )

                    PopupDivider(glass.glassDivider)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        IconButton(
                            onClick = {
                                onDismiss()
                                onFindOnPage()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("quick_menu_find"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = stringResource(R.string.find_action),
                                tint = fg,
                                modifier = Modifier.size(21.dp),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button, onClick = onDecreaseText)
                                .testTag("quick_menu_text_smaller"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "A",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = fg,
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button, onClick = onIncreaseText)
                                .testTag("quick_menu_text_larger"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "A",
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                                color = fg,
                            )
                        }

                        IconButton(
                            onClick = onOpenFullPageMenu,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("quick_menu_more_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreHoriz,
                                contentDescription = stringResource(R.string.page_menu_title),
                                tint = fg,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }
}

/**
 * Full "Page Menu" sheet with round X button, Edit mode, and grouped Liquid Glass cards.
 */
@Composable
fun FullPageMenuSheet(
    visible: Boolean,
    domain: String,
    trackersBlockedOnPage: Int,
    isDesktopSite: Boolean,
    autoReaderEnabled: Boolean,
    isFavorite: Boolean,
    isBookmarked: Boolean,
    isInReadingList: Boolean,
    isPinned: Boolean,
    cameraState: Int,
    microphoneState: Int,
    locationState: Int,
    onOpenPrivacyReport: () -> Unit,
    onHideToolbar: () -> Unit,
    onToggleDesktopSite: (Boolean) -> Unit,
    onToggleAutoReader: (Boolean) -> Unit,
    onPrint: () -> Unit,
    onReportIssue: () -> Unit,
    onOpenSecurityDetails: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleBookmark: () -> Unit,
    onToggleReadingList: () -> Unit,
    onMoveToTabGroup: () -> Unit,
    onTogglePinTab: () -> Unit,
    onUpdatePermission: (SitePermissionKind, Int) -> Unit,
    onDismiss: () -> Unit,
    hiddenActionKeys: Set<String> = emptySet(),
    onToggleActionVisibility: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalNoiruseReduceMotion.current
    AnimatedVisibility(
        visible = visible,
        enter = NoiruseMotion.sheetEnter(reduceMotion),
        exit = NoiruseMotion.sheetExit(reduceMotion),
        modifier = modifier.fillMaxSize(),
    ) {
        val glass = NoiruseThemeTokens.glass
        val density = LocalDensity.current
        val haptics = LocalHapticFeedback.current
        val scope = rememberCoroutineScope()
        val dragOffsetY = remember { Animatable(0f) }
        val dismissThresholdPx = with(density) { 110.dp.toPx() }
        val flingVelocityPxPerSec = with(density) { 820.dp.toPx() }
        val settleSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sheetSpring<Float>())
        var isEditingMenu by remember { mutableStateOf(false) }

        LaunchedEffect(visible) {
            if (visible) {
                dragOffsetY.snapTo(0f)
                isEditingMenu = false
            }
        }

        val dragFade = (dragOffsetY.value / (dismissThresholdPx * 2.4f)).coerceIn(0f, 0.72f)
        val scrimColor = glass.glassScrim.copy(alpha = (glass.glassScrim.alpha * (1f - dragFade)).coerceAtLeast(0f))
        val displayDomain = domain.ifBlank { "this site" }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimColor)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            LiquidGlassSurface(
                shape = com.example.ui.theme.NoiruseRadius.Sheet,
                tier = GlassTier.SHEET,
                elevation = com.example.ui.theme.NoiruseElevation.sheet,
                modifier = Modifier
                    .widthIn(max = 580.dp)
                    .fillMaxWidth()
                    .heightIn(max = 680.dp)
                    .offset { IntOffset(0, dragOffsetY.value.roundToInt().coerceAtLeast(0)) }
                    .clickable(enabled = false, onClick = {})
                    .testTag("full_page_menu_sheet"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(dismissThresholdPx, flingVelocityPxPerSec, reduceMotion) {
                                val velocityTracker = androidx.compose.ui.input.pointer.util.VelocityTracker()
                                detectVerticalDragGestures(
                                    onDragStart = { velocityTracker.resetTracking() },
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
                                        scope.launch {
                                            dragOffsetY.animateTo(0f, settleSpec)
                                        }
                                    },
                                    onVerticalDrag = { change, dragAmount ->
                                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                                        val next = (dragOffsetY.value + dragAmount).coerceAtLeast(0f)
                                        if (next > 0f) change.consume()
                                        scope.launch { dragOffsetY.snapTo(next) }
                                    },
                                )
                            },
                    ) {
                        SheetGrabHandle(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .padding(bottom = 6.dp),
                        )
                        Box(modifier = Modifier.fillMaxWidth()) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .size(48.dp)
                                    .testTag("page_menu_close_button"),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(glass.glassFillInput),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.action_close),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }

                            Text(
                                text = stringResource(R.string.page_menu_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.align(Alignment.Center),
                            )

                            NoiruseGlassTextButton(
                                label = if (isEditingMenu) stringResource(R.string.nav_done) else "Edit",
                                onClick = { isEditingMenu = !isEditingMenu },
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .testTag("page_menu_edit_button"),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        MenuSectionHeader(stringResource(R.string.page_section_actions))
                        MenuGroupedCard {
                            val trackerSubtitle = if (trackersBlockedOnPage <= 0) {
                                stringResource(R.string.page_action_no_trackers)
                            } else {
                                stringResource(R.string.page_action_trackers_count, trackersBlockedOnPage)
                            }
                            val editableItems = listOf(
                                Triple("privacy_report", Icons.Rounded.Shield, stringResource(R.string.privacy_report_title)),
                                Triple("hide_toolbar", Icons.Rounded.UnfoldLess, stringResource(R.string.page_action_hide_toolbar)),
                                Triple(
                                    "desktop_site",
                                    Icons.Rounded.DesktopWindows,
                                    stringResource(if (isDesktopSite) R.string.mobile_site_request else R.string.desktop_site_request),
                                ),
                                Triple("print", Icons.Rounded.Print, stringResource(R.string.page_action_print)),
                                Triple("report_issue", Icons.Rounded.ChatBubbleOutline, stringResource(R.string.page_action_report_issue)),
                                Triple("security", Icons.Rounded.Security, stringResource(R.string.page_action_connection_security)),
                            )
                            val visibleItems = if (isEditingMenu) editableItems else editableItems.filter { it.first !in hiddenActionKeys }
                            visibleItems.forEachIndexed { idx, (key, icon, title) ->
                                if (idx > 0) PopupDivider(glass.glassDivider)
                                if (isEditingMenu) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .clickable { onToggleActionVisibility(key) }
                                            .padding(horizontal = 12.dp)
                                            .testTag("page_menu_edit_row_$key"),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        NoiruseGlassCheckbox(
                                            checked = key !in hiddenActionKeys,
                                            onCheckedChange = { onToggleActionVisibility(key) },
                                        )
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                } else {
                                    when (key) {
                                        "privacy_report" -> GroupedActionRow(
                                            icon = icon,
                                            title = title,
                                            subtitle = trackerSubtitle,
                                            tag = "page_menu_privacy_report",
                                            onClick = {
                                                onDismiss()
                                                onOpenPrivacyReport()
                                            },
                                        )
                                        "hide_toolbar" -> GroupedActionRow(
                                            icon = icon,
                                            title = title,
                                            tag = "page_menu_hide_toolbar",
                                            onClick = onHideToolbar,
                                        )
                                        "desktop_site" -> GroupedActionRow(
                                            icon = icon,
                                            title = title,
                                            tag = "page_menu_desktop_action",
                                            onClick = { onToggleDesktopSite(!isDesktopSite) },
                                        )
                                        "print" -> GroupedActionRow(
                                            icon = icon,
                                            title = title,
                                            tag = "page_menu_print",
                                            onClick = onPrint,
                                        )
                                        "report_issue" -> GroupedActionRow(
                                            icon = icon,
                                            title = title,
                                            tag = "page_menu_report_issue",
                                            onClick = onReportIssue,
                                        )
                                        "security" -> GroupedActionRow(
                                            icon = icon,
                                            title = title,
                                            tag = "page_menu_security_details",
                                            onClick = onOpenSecurityDetails,
                                        )
                                    }
                                }
                            }
                        }

                        MenuSectionHeader(stringResource(R.string.page_section_tab_actions))
                        MenuGroupedCard {
                            GroupedActionRow(
                                icon = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                title = stringResource(
                                    if (isFavorite) R.string.bookmark_remove_favorite else R.string.bookmark_add_favorite,
                                ),
                                tag = "page_menu_favorite",
                                onClick = {
                                    onToggleFavorite()
                                    onDismiss()
                                },
                            )
                            PopupDivider(glass.glassDivider)
                            GroupedActionRow(
                                icon = if (isBookmarked) Icons.Rounded.BookmarkRemove else Icons.Rounded.BookmarkBorder,
                                title = stringResource(
                                    if (isBookmarked) R.string.bookmark_remove else R.string.bookmark_add,
                                ),
                                tag = "page_menu_bookmark",
                                onClick = {
                                    onToggleBookmark()
                                    onDismiss()
                                },
                            )
                            PopupDivider(glass.glassDivider)
                            GroupedActionRow(
                                icon = Icons.AutoMirrored.Rounded.MenuBook,
                                title = stringResource(
                                    if (isInReadingList) R.string.reading_list_remove else R.string.reading_list_add,
                                ),
                                tag = "page_menu_reading_list",
                                onClick = {
                                    onToggleReadingList()
                                    onDismiss()
                                },
                            )
                            PopupDivider(glass.glassDivider)
                            GroupedActionRow(
                                icon = Icons.Rounded.FolderOpen,
                                title = stringResource(R.string.page_action_move_to_group),
                                tag = "page_menu_move_group",
                                onClick = {
                                    onDismiss()
                                    onMoveToTabGroup()
                                },
                            )
                            PopupDivider(glass.glassDivider)
                            GroupedActionRow(
                                icon = Icons.Rounded.PushPin,
                                title = stringResource(
                                    if (isPinned) R.string.page_action_unpin_tab else R.string.page_action_pin_tab,
                                ),
                                tag = "page_menu_pin_tab",
                                onClick = {
                                    onTogglePinTab()
                                    onDismiss()
                                },
                            )
                        }

                        MenuSectionHeader(stringResource(R.string.page_section_website_settings, displayDomain))
                        MenuGroupedCard {
                            GroupedSwitchRow(
                                title = stringResource(R.string.desktop_site_request),
                                checked = isDesktopSite,
                                tag = "site_setting_desktop_switch",
                                onCheckedChange = onToggleDesktopSite,
                            )
                            PopupDivider(glass.glassDivider)
                            GroupedSwitchRow(
                                title = stringResource(R.string.page_action_use_reader_auto),
                                checked = autoReaderEnabled,
                                tag = "site_setting_auto_reader_switch",
                                onCheckedChange = onToggleAutoReader,
                            )
                            PopupDivider(glass.glassDivider)
                            PermissionDropdownRow(
                                icon = Icons.Rounded.Videocam,
                                label = stringResource(R.string.site_perm_camera),
                                state = cameraState,
                                tag = "site_setting_camera",
                                onSelectState = { onUpdatePermission(SitePermissionKind.CAMERA, it) },
                            )
                            PopupDivider(glass.glassDivider)
                            PermissionDropdownRow(
                                icon = Icons.Rounded.Mic,
                                label = stringResource(R.string.site_perm_microphone),
                                state = microphoneState,
                                tag = "site_setting_microphone",
                                onSelectState = { onUpdatePermission(SitePermissionKind.MICROPHONE, it) },
                            )
                            PopupDivider(glass.glassDivider)
                            PermissionDropdownRow(
                                icon = Icons.Rounded.LocationOn,
                                label = stringResource(R.string.site_perm_location),
                                state = locationState,
                                tag = "site_setting_location",
                                onSelectState = { onUpdatePermission(SitePermissionKind.LOCATION, it) },
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
            }
        }
    }
}

/**
 * Floating control pill while user is tapping distracting elements to hide.
 */
@Composable
fun HideModeFloatingBar(
    visible: Boolean,
    hiddenCount: Int,
    onUndo: () -> Unit,
    onReset: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(NoiruseMotion.sharedSpring()) + slideInVertically { it },
        exit = fadeOut(NoiruseMotion.exitSpring()) + slideOutVertically { it },
        modifier = modifier,
    ) {
        LiquidGlassSurface(
            shape = RoundedCornerShape(28.dp),
            tier = GlassTier.MENU,
            elevation = 18.dp,
            borderHighlightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
            modifier = Modifier
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .testTag("hide_mode_bar"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VisibilityOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.hide_mode_banner),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hiddenCount > 0) {
                        NoiruseGlassTextButton(
                            label = stringResource(R.string.hide_mode_undo),
                            onClick = onUndo,
                            modifier = Modifier.testTag("hide_mode_undo"),
                        )
                        NoiruseGlassTextButton(
                            label = stringResource(R.string.hide_mode_reset),
                            onClick = onReset,
                            modifier = Modifier.testTag("hide_mode_reset"),
                        )
                    }
                    NoiruseGlassPillButton(
                        label = stringResource(R.string.hide_mode_done),
                        onClick = onDone,
                        primary = true,
                        modifier = Modifier.testTag("hide_mode_done"),
                    )
                }
            }
        }
    }
}

@Composable
fun AddBookmarkToDialog(
    visible: Boolean,
    onSelectFolder: (folder: String, isFavorite: Boolean) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!visible) return
    val glass = NoiruseThemeTokens.glass
    var customFolder by remember { mutableStateOf("") }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(glass.glassScrim)
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        LiquidGlassSurface(
            shape = RoundedCornerShape(28.dp),
            tier = GlassTier.MENU,
            elevation = 22.dp,
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .padding(20.dp)
                .clickable(enabled = false, onClick = {})
                .testTag("add_bookmark_to_dialog"),
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.menu_add_bookmark_to),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
                PopupMenuItemRow(
                    icon = Icons.Rounded.Star,
                    label = stringResource(R.string.menu_bookmark_folder_favorites),
                    tint = MaterialTheme.colorScheme.onSurface,
                    tag = "bookmark_to_favorites",
                    onClick = { onSelectFolder("Favorites", true) },
                )
                PopupMenuItemRow(
                    icon = Icons.Rounded.Book,
                    label = stringResource(R.string.menu_bookmark_folder_general),
                    tint = MaterialTheme.colorScheme.onSurface,
                    tag = "bookmark_to_general",
                    onClick = { onSelectFolder("", false) },
                )
                PopupMenuItemRow(
                    icon = Icons.AutoMirrored.Rounded.MenuBook,
                    label = stringResource(R.string.menu_bookmark_folder_reading),
                    tint = MaterialTheme.colorScheme.onSurface,
                    tag = "bookmark_to_reading",
                    onClick = { onSelectFolder("Reading List", false) },
                )
                OutlinedTextField(
                    value = customFolder,
                    onValueChange = { customFolder = it },
                    label = { Text(stringResource(R.string.menu_bookmark_folder_hint)) },
                    singleLine = true,
                    shape = NoiruseRadius.Control,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NoiruseGlassTextButton(
                        label = stringResource(R.string.action_cancel),
                        onClick = onDismiss,
                    )
                    NoiruseGlassPillButton(
                        label = stringResource(R.string.action_save),
                        onClick = { onSelectFolder(customFolder.trim(), false) },
                        enabled = customFolder.isNotBlank(),
                        primary = true,
                    )
                }
            }
        }
    }
}

@Composable
fun ConnectionSecurityDialog(
    visible: Boolean,
    info: ConnectionSecurityInfo?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!visible || info == null) return
    val glass = NoiruseThemeTokens.glass
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(glass.glassScrim)
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        LiquidGlassSurface(
            shape = RoundedCornerShape(28.dp),
            tier = GlassTier.MENU,
            elevation = 22.dp,
            modifier = Modifier
                .widthIn(max = 400.dp)
                .fillMaxWidth()
                .padding(20.dp)
                .clickable(enabled = false, onClick = {})
                .testTag("connection_security_dialog"),
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = if (info.isSecure) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                        contentDescription = null,
                        tint = if (info.isSecure) glass.secureTint else glass.warningTint,
                    )
                    Text(
                        text = stringResource(
                            if (info.isSecure) R.string.security_https_title else R.string.security_http_title,
                        ),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
                DetailKeyValue(stringResource(R.string.security_host_label), info.host)
                DetailKeyValue(stringResource(R.string.security_protocol_label), info.protocol)
                if (info.issuedTo != null || info.issuedBy != null) {
                    info.issuedTo?.let { DetailKeyValue(stringResource(R.string.security_issued_to), it) }
                    info.issuedBy?.let { DetailKeyValue(stringResource(R.string.security_issued_by), it) }
                    info.validUntil?.let { DetailKeyValue(stringResource(R.string.security_valid_until), it) }
                } else {
                    Text(
                        text = stringResource(R.string.security_no_cert),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    NoiruseGlassPillButton(
                        label = stringResource(R.string.action_close),
                        onClick = onDismiss,
                        primary = true,
                    )
                }
            }
        }
    }
}

@Composable
fun ReportIssueDialog(
    visible: Boolean,
    host: String,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!visible) return
    val glass = NoiruseThemeTokens.glass
    var note by remember { mutableStateOf("") }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(glass.glassScrim)
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        LiquidGlassSurface(
            shape = RoundedCornerShape(28.dp),
            tier = GlassTier.MENU,
            elevation = 22.dp,
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .padding(20.dp)
                .clickable(enabled = false, onClick = {})
                .testTag("report_issue_dialog"),
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.report_issue_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
                if (host.isNotBlank()) {
                    Text(
                        text = host,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.report_issue_note_hint)) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 4,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NoiruseGlassPillButton(
                        label = stringResource(R.string.report_issue_copy),
                        onClick = { onCopy(note) },
                        primary = false,
                    )
                    NoiruseGlassPillButton(
                        label = stringResource(R.string.report_issue_share),
                        onClick = { onShare(note) },
                        primary = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun PopupMenuItemRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    tag: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .then(if (enabled) Modifier.liquidPress(interaction, pressedScale = 0.96f) else Modifier)
            .padding(horizontal = 18.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BigMenuActionTile(
    icon: ImageVector,
    label: String,
    fg: Color,
    bg: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .height(74.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .liquidPress(interaction, pressedScale = 0.94f)
            .padding(horizontal = 8.dp, vertical = 10.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
private fun MenuSectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 12.dp, bottom = 4.dp),
    )
}

@Composable
private fun MenuGroupedCard(content: @Composable () -> Unit) {
    val glass = NoiruseThemeTokens.glass
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(glass.glassFillInput),
    ) {
        content()
    }
}

@Composable
private fun GroupedActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    tag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun GroupedSwitchRow(
    title: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        NoiruseGlassSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PermissionDropdownRow(
    icon: ImageVector,
    label: String,
    state: Int,
    tag: String,
    onSelectState: (Int) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val stateLabel = when (state) {
        SitePermissionEntity.PERMISSION_ALLOW -> stringResource(R.string.site_perm_state_allow)
        SitePermissionEntity.PERMISSION_BLOCK -> stringResource(R.string.site_perm_state_deny)
        else -> stringResource(R.string.site_perm_state_ask)
    }
    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clickable { expanded = true }
                .padding(horizontal = 16.dp)
                .testTag(tag),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stateLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Icon(
                imageVector = Icons.Rounded.UnfoldMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }
        NoiruseGlassDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            NoiruseGlassDropdownItem(
                text = stringResource(R.string.site_perm_state_ask),
                onClick = {
                    expanded = false
                    onSelectState(SitePermissionEntity.PERMISSION_ASK)
                },
            )
            NoiruseGlassDropdownItem(
                text = stringResource(R.string.site_perm_state_allow),
                onClick = {
                    expanded = false
                    onSelectState(SitePermissionEntity.PERMISSION_ALLOW)
                },
            )
            NoiruseGlassDropdownItem(
                text = stringResource(R.string.site_perm_state_deny),
                destructive = true,
                onClick = {
                    expanded = false
                    onSelectState(SitePermissionEntity.PERMISSION_BLOCK)
                },
            )
        }
    }
}

@Composable
private fun PopupDivider(color: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .height(0.8.dp)
            .background(color),
    )
}

@Composable
private fun DetailKeyValue(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
