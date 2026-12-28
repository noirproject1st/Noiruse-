package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPasteGo
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.browser.BrowserUiState
import com.example.ui.theme.NoiruseThemeTokens
import com.example.util.UrlResolver
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun FloatingBottomBar(
    uiState: BrowserUiState,
    onAddressBarTap: () -> Unit,
    onAddressInputChange: (String) -> Unit,
    onSubmitAddress: (String) -> Unit,
    onCancelEditing: () -> Unit,
    onExpandCompactBar: () -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReloadOrStop: () -> Unit,
    onShare: () -> Unit,
    onNewTab: () -> Unit,
    onOpenTabs: () -> Unit,
    onSwitchTab: (Int) -> Boolean,
    onOpenLibrary: () -> Unit = {},
    onOpenPageActions: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val activeUrl = uiState.activeTab?.url.orEmpty()
    val displayHost = remember(activeUrl) { UrlResolver.displayHost(activeUrl) }
    val isSecure = remember(activeUrl) { UrlResolver.isSecure(activeUrl) }
    val isInsecureHttp = remember(activeUrl) { UrlResolver.isInsecureHttp(activeUrl) }
    val haptics = LocalHapticFeedback.current

    val bottomPadding by animateDpAsState(
        targetValue = if (uiState.isBarCompact && !uiState.isAddressEditing) 8.dp else 10.dp,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "barBottomPad",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 14.dp)
            .padding(bottom = bottomPadding),
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedContent(
            targetState = when {
                uiState.isAddressEditing -> BarMode.EDITING
                uiState.isBarCompact && !uiState.isOnStartPage -> BarMode.COMPACT
                else -> BarMode.EXPANDED
            },
            transitionSpec = {
                (fadeIn(spring(stiffness = Spring.StiffnessMedium)) +
                    scaleIn(
                        initialScale = 0.92f,
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                    )) togetherWith
                    (fadeOut(spring(stiffness = Spring.StiffnessMedium)) +
                        scaleOut(targetScale = 0.94f))
            },
            label = "bottomBarMode",
        ) { mode ->
            when (mode) {
                BarMode.EDITING -> EditingAddressBar(
                    input = uiState.addressInput,
                    clipboardText = uiState.clipboardText,
                    onInputChange = onAddressInputChange,
                    onSubmit = { value ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSubmitAddress(value)
                    },
                    onCancel = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCancelEditing()
                    },
                )

                BarMode.COMPACT -> CompactAddressPill(
                    displayHost = displayHost.ifBlank { stringResource(R.string.app_name) },
                    isSecure = isSecure,
                    isInsecureHttp = isInsecureHttp,
                    isPrivateMode = uiState.isPrivateMode,
                    isLoading = uiState.isLoading,
                    loadProgress = uiState.loadProgress,
                    canSwipeTabs = uiState.tabCount > 1,
                    onSwitchTab = onSwitchTab,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onExpandCompactBar()
                    },
                )

                BarMode.EXPANDED -> ExpandedFloatingDock(
                    displayHost = displayHost,
                    isOnStartPage = uiState.isOnStartPage,
                    isSecure = isSecure,
                    isInsecureHttp = isInsecureHttp,
                    isPrivateMode = uiState.isPrivateMode,
                    isLoading = uiState.isLoading,
                    loadProgress = uiState.loadProgress,
                    canGoBack = uiState.canGoBack,
                    canGoForward = uiState.canGoForward,
                    tabCount = uiState.tabCount,
                    onSwitchTab = onSwitchTab,
                    onAddressBarTap = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAddressBarTap()
                    },
                    onReloadOrStop = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onReloadOrStop()
                    },
                    onBack = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onBack()
                    },
                    onForward = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onForward()
                    },
                    onShare = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onShare()
                    },
                    onNewTab = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onNewTab()
                    },
                    onOpenTabs = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenTabs()
                    },
                    onOpenLibrary = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenLibrary()
                    },
                    onOpenPageActions = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenPageActions()
                    },
                )
            }
        }
    }
}

private enum class BarMode { EXPANDED, COMPACT, EDITING }

@Composable
private fun ExpandedFloatingDock(
    displayHost: String,
    isOnStartPage: Boolean,
    isSecure: Boolean,
    isInsecureHttp: Boolean,
    isPrivateMode: Boolean,
    isLoading: Boolean,
    loadProgress: Float,
    canGoBack: Boolean,
    canGoForward: Boolean,
    tabCount: Int,
    onSwitchTab: (Int) -> Boolean,
    onAddressBarTap: () -> Unit,
    onReloadOrStop: () -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onShare: () -> Unit,
    onNewTab: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenPageActions: () -> Unit,
) {
    val glass = NoiruseThemeTokens.glass
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val dragOffset = remember { Animatable(0f) }
    val switchThresholdPx = with(density) { 54.dp.toPx() }
    val maxOffsetPx = with(density) { 78.dp.toPx() }
    val animatedProgress by animateFloatAsState(
        targetValue = if (isLoading) loadProgress.coerceIn(0.05f, 0.98f) else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "loadProgress",
    )

    Column(
        modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Floating liquid-glass address capsule (swipe left/right to switch tabs)
        LiquidGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .offset { IntOffset(dragOffset.value.roundToInt(), 0) }
                .pointerInput(tabCount) {
                    if (tabCount <= 1) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val delta = when {
                                dragOffset.value <= -switchThresholdPx -> 1
                                dragOffset.value >= switchThresholdPx -> -1
                                else -> 0
                            }
                            if (delta != 0 && onSwitchTab(delta)) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            scope.launch {
                                dragOffset.animateTo(
                                    0f,
                                    spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                                )
                            }
                        },
                        onDragCancel = {
                            scope.launch { dragOffset.animateTo(0f, spring()) }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            val next = (dragOffset.value + dragAmount * 0.8f)
                                .coerceIn(-maxOffsetPx, maxOffsetPx)
                            scope.launch { dragOffset.snapTo(next) }
                        },
                    )
                },
            shape = RoundedCornerShape(26.dp),
            strong = isPrivateMode,
            elevation = 16.dp,
            borderHighlightColor = if (isPrivateMode) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else null,
        ) {
            Box(modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clickable(
                            role = Role.Button,
                            onClick = onAddressBarTap,
                        )
                        .padding(start = 16.dp, end = if (isOnStartPage) 16.dp else 2.dp)
                        .testTag("address_bar"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val leadingIcon = when {
                        isPrivateMode && isOnStartPage -> Icons.Rounded.Lock
                        isOnStartPage -> Icons.Rounded.Search
                        isSecure -> Icons.Rounded.Lock
                        isInsecureHttp -> Icons.Outlined.LockOpen
                        else -> Icons.Rounded.Public
                    }
                    val leadingTint = when {
                        isPrivateMode -> MaterialTheme.colorScheme.primary
                        isOnStartPage -> MaterialTheme.colorScheme.onSurfaceVariant
                        isSecure -> glass.secureTint
                        isInsecureHttp -> glass.warningTint
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val leadingDesc = when {
                        isPrivateMode -> stringResource(R.string.private_mode_badge)
                        isSecure -> stringResource(R.string.ssl_secure_desc)
                        isInsecureHttp -> stringResource(R.string.ssl_insecure_desc)
                        else -> null
                    }

                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = leadingDesc,
                        tint = leadingTint,
                        modifier = Modifier.size(16.dp),
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text = if (isOnStartPage || displayHost.isBlank()) {
                            stringResource(R.string.address_bar_placeholder)
                        } else {
                            displayHost
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isOnStartPage) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )

                    if (!isOnStartPage) {
                        IconButton(
                            onClick = onOpenPageActions,
                            modifier = Modifier.testTag("page_actions_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreHoriz,
                                contentDescription = stringResource(R.string.page_actions_desc),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(
                            onClick = onReloadOrStop,
                            modifier = Modifier.testTag(
                                if (isLoading) "stop_button" else "reload_button",
                            ),
                        ) {
                            Icon(
                                imageVector = if (isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                contentDescription = stringResource(
                                    if (isLoading) R.string.nav_stop else R.string.nav_reload,
                                ),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                // Inline subtle progress hairline at bottom edge of address capsule
                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 18.dp)
                            .fillMaxWidth()
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(glass.progressTrack),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedProgress)
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                }
            }
        }

        // Bottom frosted toolbar pill (Back, Forward, Share, New Tab, Tabs)
        LiquidGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(25.dp),
            strong = false,
            elevation = 14.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = onBack,
                    enabled = canGoBack,
                    modifier = Modifier.testTag("back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.nav_back),
                        tint = if (canGoBack) glass.iconPrimary else glass.iconDisabled,
                        modifier = Modifier.size(21.dp),
                    )
                }

                IconButton(
                    onClick = onForward,
                    enabled = canGoForward,
                    modifier = Modifier.testTag("forward_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = stringResource(R.string.nav_forward),
                        tint = if (canGoForward) glass.iconPrimary else glass.iconDisabled,
                        modifier = Modifier.size(21.dp),
                    )
                }

                IconButton(
                    onClick = onShare,
                    enabled = !isOnStartPage,
                    modifier = Modifier.testTag("share_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.IosShare,
                        contentDescription = stringResource(R.string.nav_share),
                        tint = if (!isOnStartPage) glass.iconPrimary else glass.iconDisabled,
                        modifier = Modifier.size(20.dp),
                    )
                }

                IconButton(
                    onClick = onOpenLibrary,
                    modifier = Modifier.testTag("library_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MenuBook,
                        contentDescription = stringResource(R.string.library_open_desc),
                        tint = glass.iconPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }

                IconButton(
                    onClick = onNewTab,
                    modifier = Modifier.testTag("quick_new_tab_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.nav_new_tab),
                        tint = glass.iconPrimary,
                        modifier = Modifier.size(23.dp),
                    )
                }

                TabCountButton(
                    count = tabCount,
                    onClick = onOpenTabs,
                    modifier = Modifier.testTag("tabs_button"),
                )
            }
        }
    }
}

@Composable
private fun CompactAddressPill(
    displayHost: String,
    isSecure: Boolean,
    isInsecureHttp: Boolean,
    isPrivateMode: Boolean,
    isLoading: Boolean,
    loadProgress: Float,
    canSwipeTabs: Boolean,
    onSwitchTab: (Int) -> Boolean,
    onClick: () -> Unit,
) {
    val glass = NoiruseThemeTokens.glass
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val dragOffset = remember { Animatable(0f) }
    val switchThresholdPx = with(density) { 48.dp.toPx() }
    val maxOffsetPx = with(density) { 72.dp.toPx() }
    val animatedProgress by animateFloatAsState(
        targetValue = if (isLoading) loadProgress.coerceIn(0.05f, 0.98f) else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "compactLoadProgress",
    )

    LiquidGlassSurface(
        modifier = Modifier
            .height(48.dp)
            .widthIn(min = 164.dp, max = 260.dp)
            .offset { IntOffset(dragOffset.value.roundToInt(), 0) }
            .pointerInput(canSwipeTabs) {
                if (!canSwipeTabs) return@pointerInput
                detectHorizontalDragGestures(
                    onDragEnd = {
                        val delta = when {
                            dragOffset.value <= -switchThresholdPx -> 1
                            dragOffset.value >= switchThresholdPx -> -1
                            else -> 0
                        }
                        if (delta != 0 && abs(dragOffset.value) >= switchThresholdPx && onSwitchTab(delta)) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        scope.launch {
                            dragOffset.animateTo(
                                0f,
                                spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                            )
                        }
                    },
                    onDragCancel = {
                        scope.launch { dragOffset.animateTo(0f, spring()) }
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val next = (dragOffset.value + dragAmount * 0.8f)
                            .coerceIn(-maxOffsetPx, maxOffsetPx)
                        scope.launch { dragOffset.snapTo(next) }
                    },
                )
            }
            .clip(RoundedCornerShape(50))
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("compact_address_pill"),
        shape = RoundedCornerShape(50),
        strong = true,
        elevation = 12.dp,
        borderHighlightColor = if (isPrivateMode) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else null,
    ) {
        Box(modifier = Modifier.height(48.dp)) {
            Row(
                modifier = Modifier
                    .height(48.dp)
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = when {
                        isSecure -> Icons.Rounded.Lock
                        isInsecureHttp -> Icons.Outlined.LockOpen
                        else -> Icons.Rounded.Public
                    },
                    contentDescription = null,
                    tint = when {
                        isSecure -> glass.secureTint
                        isInsecureHttp -> glass.warningTint
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(13.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = displayHost,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 22.dp, vertical = 4.dp)
                        .fillMaxWidth()
                        .height(2.dp)
                        .clip(RoundedCornerShape(50))
                        .background(glass.progressTrack),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress)
                            .height(2.dp)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
            }
        }
    }
}

@Composable
private fun EditingAddressBar(
    input: String,
    clipboardText: String?,
    onInputChange: (String) -> Unit,
    onSubmit: (String) -> Unit,
    onCancel: () -> Unit,
) {
    val glass = NoiruseThemeTokens.glass
    val focusRequester = remember { FocusRequester() }
    val trimmed = input.trim()
    val looksLikeUrl = remember(trimmed) { UrlResolver.looksLikeUrl(trimmed) }
    var textFieldValue by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(
            TextFieldValue(
                text = input,
                selection = TextRange(0, input.length),
            ),
        )
    }

    LaunchedEffect(input) {
        if (input != textFieldValue.text) {
            textFieldValue = TextFieldValue(
                text = input,
                selection = TextRange(input.length),
            )
        }
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Column(
        modifier = Modifier.widthIn(max = 580.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Real-time suggestions pill above the floating input (Open URL / Search / Paste & Go)
        if (trimmed.isNotEmpty() || !clipboardText.isNullOrBlank()) {
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                strong = true,
                elevation = 14.dp,
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    if (trimmed.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable { onSubmit(trimmed) }
                                .padding(horizontal = 16.dp)
                                .testTag("suggestion_submit_row"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (looksLikeUrl) Icons.Rounded.Public else Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = if (looksLikeUrl) {
                                    "${stringResource(R.string.open_url)}: ${UrlResolver.displayHost(UrlResolver.resolve(trimmed))}"
                                } else {
                                    stringResource(R.string.search_web_for, trimmed)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (!clipboardText.isNullOrBlank() && clipboardText != trimmed) {
                        if (trimmed.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .height(1.dp)
                                    .background(glass.glassDivider),
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable { onSubmit(clipboardText) }
                                .padding(horizontal = 16.dp)
                                .testTag("paste_and_go_row"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPasteGo,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.paste_and_go),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = clipboardText,
                                    style = MaterialTheme.typography.bodySmall,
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

        // Main floating address editor bar directly above keyboard
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LiquidGlassSurface(
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = RoundedCornerShape(26.dp),
                strong = true,
                elevation = 16.dp,
                borderHighlightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))

                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (input.isEmpty()) {
                            Text(
                                text = stringResource(R.string.address_bar_placeholder),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        BasicTextField(
                            value = textFieldValue,
                            onValueChange = { nextValue ->
                                textFieldValue = nextValue
                                if (nextValue.text != input) {
                                    onInputChange(nextValue.text)
                                }
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Go,
                                autoCorrectEnabled = false,
                            ),
                            keyboardActions = KeyboardActions(
                                onGo = { onSubmit(textFieldValue.text) },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .testTag("address_input_field"),
                        )
                    }

                    if (input.isNotEmpty()) {
                        IconButton(
                            onClick = { onInputChange("") },
                            modifier = Modifier.testTag("clear_address_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cancel,
                                contentDescription = stringResource(R.string.search_field_clear),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            LiquidGlassSurface(
                shape = CircleShape,
                strong = true,
                elevation = 12.dp,
            ) {
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("cancel_address_button"),
                ) {
                    Text(
                        text = stringResource(R.string.search_field_cancel),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun TabCountButton(
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = NoiruseThemeTokens.glass
    val desc = stringResource(R.string.nav_tabs_count, count)
    val label = if (count > 99) "99" else count.toString()

    IconButton(
        onClick = onClick,
        modifier = modifier.semantics { contentDescription = desc },
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .border(
                    width = 1.8.dp,
                    color = glass.iconPrimary,
                    shape = RoundedCornerShape(7.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                fontSize = if (count >= 10) 10.sp else 11.sp,
                fontWeight = FontWeight.Bold,
                color = glass.iconPrimary,
                maxLines = 1,
            )
        }
    }
}
