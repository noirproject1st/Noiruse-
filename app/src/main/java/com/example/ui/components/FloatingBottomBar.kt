package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPasteGo
import androidx.compose.material.icons.rounded.Lock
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.browser.BrowserUiState
import com.example.ui.theme.LocalNoiruseReduceMotion
import com.example.ui.theme.NoiruseElevation
import com.example.ui.theme.NoiruseGradients
import com.example.ui.theme.NoiruseMotion
import com.example.ui.theme.NoiruseRadius
import com.example.ui.theme.NoiruseThemeTokens
import com.example.util.UrlResolver
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Single floating iOS-26-Safari-style Liquid Glass bottom bar with 3 separate glass pieces:
 * - Left: round Back button (Forward appears beside it only when forward is possible)
 * - Middle: rounded address capsule with page-menu icon (left), centered domain, Reload/X (right) + blue progress line
 * - Right: round "•••" button
 *
 * Shrinks to a compact centered domain label pill on scroll-down or manual Hide Toolbar.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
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
    onOpenQuickPageMenu: () -> Unit,
    onOpenMoreMenu: () -> Unit,
    onSwitchTab: (Int) -> Boolean,
    onPasteAndGo: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val activeUrl = uiState.activeTab?.url.orEmpty()
    val displayHost = remember(activeUrl) { UrlResolver.displayHost(activeUrl) }
    val isSecure = remember(activeUrl) { UrlResolver.isSecure(activeUrl) }
    val haptics = LocalHapticFeedback.current
    val bottomTintArgb = uiState.sampledBottomColorArgb ?: uiState.sampledPageColorArgb
    val pageTintColor = if (!uiState.isOnStartPage && bottomTintArgb != null) {
        Color(bottomTintArgb)
    } else {
        null
    }

    val isCompact = uiState.isBarCompact &&
        !uiState.isAddressEditing &&
        !uiState.isOnStartPage
    val reduceMotion = LocalNoiruseReduceMotion.current

    val bottomPadding by animateDpAsState(
        targetValue = if (isCompact) 4.dp else 6.dp,
        animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.dpSpring()),
        label = "barBottomPad",
    )

    SharedTransitionLayout(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            .padding(horizontal = 10.dp)
            .padding(bottom = bottomPadding),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            AnimatedContent(
                targetState = when {
                    uiState.isAddressEditing -> SingleBarMode.EDITING
                    isCompact -> SingleBarMode.COMPACT
                    else -> SingleBarMode.EXPANDED
                },
                transitionSpec = {
                    val enterSpec = NoiruseMotion.adaptive<Float>(reduceMotion, NoiruseMotion.sharedSpring())
                    val exitSpec = NoiruseMotion.adaptive<Float>(reduceMotion, NoiruseMotion.exitSpring())
                    (fadeIn(enterSpec) +
                        scaleIn(initialScale = if (reduceMotion) 1f else 0.94f, animationSpec = enterSpec))
                        .togetherWith(
                            fadeOut(exitSpec) +
                                scaleOut(targetScale = if (reduceMotion) 1f else 0.95f, animationSpec = exitSpec),
                        )
                        .using(
                            SizeTransform(clip = false) { _, _ ->
                                NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sharedSpring())
                            },
                        )
                },
                label = "singleBottomBarMode",
            ) { mode ->
                val capsuleBoundsModifier = Modifier.sharedBounds(
                    sharedContentState = rememberSharedContentState(key = "noiruse_address_capsule"),
                    animatedVisibilityScope = this@AnimatedContent,
                    boundsTransform = { _, _ ->
                        NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sharedSpring())
                    },
                    resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
                )
                when (mode) {
                    SingleBarMode.EDITING -> EditingAddressBar(
                        input = uiState.addressInput,
                        clipboardText = uiState.clipboardText,
                        hasClipboardHint = uiState.hasClipboardHint,
                        sharedBoundsModifier = capsuleBoundsModifier,
                        onInputChange = onAddressInputChange,
                        onSubmit = { value ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSubmitAddress(value)
                        },
                        onPasteAndGo = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPasteAndGo()
                        },
                        onCancel = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCancelEditing()
                        },
                    )

                    SingleBarMode.COMPACT -> CompactDomainPill(
                        displayHost = displayHost.ifBlank { stringResource(R.string.app_name) },
                        isSecure = isSecure,
                        isPrivateMode = uiState.isPrivateMode,
                        isLoading = uiState.isLoading,
                        loadProgress = uiState.loadProgress,
                        pageTintColor = pageTintColor,
                        canSwipeTabs = uiState.tabCount > 1,
                        sharedBoundsModifier = capsuleBoundsModifier,
                        onSwitchTab = onSwitchTab,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onExpandCompactBar()
                        },
                    )

                    SingleBarMode.EXPANDED -> SingleFloatingLiquidRow(
                        displayHost = displayHost,
                        isOnStartPage = uiState.isOnStartPage,
                        isPrivateMode = uiState.isPrivateMode,
                        isLoading = uiState.isLoading,
                        loadProgress = uiState.loadProgress,
                        canGoBack = uiState.canGoBack,
                        canGoForward = uiState.canGoForward,
                        isQuickPageMenuOpen = uiState.isQuickPageMenuOpen,
                        isMoreMenuOpen = uiState.isMoreMenuOpen,
                        tabCount = uiState.tabCount,
                        pageTintColor = pageTintColor,
                        sharedBoundsModifier = capsuleBoundsModifier,
                        onBack = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onBack()
                        },
                        onForward = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onForward()
                        },
                        onOpenQuickPageMenu = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenQuickPageMenu()
                        },
                        onAddressBarTap = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onAddressBarTap()
                        },
                        onReloadOrStop = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onReloadOrStop()
                        },
                        onOpenMoreMenu = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenMoreMenu()
                        },
                        onSwitchTab = onSwitchTab,
                    )
                }
            }
        }
    }
}

private enum class SingleBarMode { EXPANDED, COMPACT, EDITING }

@Composable
private fun SingleFloatingLiquidRow(
    displayHost: String,
    isOnStartPage: Boolean,
    isPrivateMode: Boolean,
    isLoading: Boolean,
    loadProgress: Float,
    canGoBack: Boolean,
    canGoForward: Boolean,
    isQuickPageMenuOpen: Boolean,
    isMoreMenuOpen: Boolean,
    tabCount: Int,
    pageTintColor: Color?,
    sharedBoundsModifier: Modifier = Modifier,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onOpenQuickPageMenu: () -> Unit,
    onAddressBarTap: () -> Unit,
    onReloadOrStop: () -> Unit,
    onOpenMoreMenu: () -> Unit,
    onSwitchTab: (Int) -> Boolean,
) {
    val contentColor = glassContentColor(pageTintColor)
    val mutedColor = glassMutedContentColor(pageTintColor)
    val reduceMotion = LocalNoiruseReduceMotion.current
    val glass = NoiruseThemeTokens.glass
    val progressBrush = if (glass.isDark) NoiruseGradients.progressBarDark else NoiruseGradients.progressBar
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val dragOffset = remember { Animatable(0f) }
    val switchThresholdPx = with(density) { 52.dp.toPx() }
    val maxOffsetPx = with(density) { 74.dp.toPx() }
    val animatedProgress by animateFloatAsState(
        targetValue = if (isLoading) loadProgress.coerceIn(0.06f, 0.98f) else 0f,
        animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.floatSpring()),
        label = "capsuleLoadProgress",
    )
    val dragStretchFraction = if (reduceMotion) 0f else (abs(dragOffset.value) / maxOffsetPx).coerceIn(0f, 1f)
    val capsuleScaleX by animateFloatAsState(
        targetValue = (if (isQuickPageMenuOpen && !reduceMotion) 1.025f else 1f) + 0.032f * dragStretchFraction,
        animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sharedSpring()),
        label = "capsuleBulgeX",
    )
    val capsuleScaleY by animateFloatAsState(
        targetValue = (if (isQuickPageMenuOpen && !reduceMotion) 1.06f else 1f) - 0.025f * dragStretchFraction,
        animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sharedSpring()),
        label = "capsuleBulgeY",
    )
    val moreAlpha by animateFloatAsState(
        targetValue = if (isMoreMenuOpen) 0f else 1f,
        animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.exitSpring()),
        label = "moreDotsFade",
    )
    val moreScale by animateFloatAsState(
        targetValue = if (isMoreMenuOpen && !reduceMotion) 0.80f else 1f,
        animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sharedSpring()),
        label = "moreDotsScale",
    )
    val backInteraction = remember { MutableInteractionSource() }
    val forwardInteraction = remember { MutableInteractionSource() }
    val pageMenuInteraction = remember { MutableInteractionSource() }
    val addressInteraction = remember { MutableInteractionSource() }
    val reloadInteraction = remember { MutableInteractionSource() }
    val moreInteraction = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Piece 1 (Left): Round Back glass button; Forward appears beside it ONLY when forward is possible.
        LiquidGlassSurface(
            shape = CircleShape,
            tier = GlassTier.BAR,
            pageTintColor = pageTintColor,
            elevation = 10.dp,
            borderHighlightColor = if (isPrivateMode) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else null,
            modifier = Modifier.height(50.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.height(50.dp),
            ) {
                IconButton(
                    onClick = onBack,
                    enabled = canGoBack,
                    interactionSource = backInteraction,
                    modifier = Modifier
                        .size(50.dp)
                        .liquidPress(backInteraction, pressedScale = 0.88f)
                        .testTag("back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.nav_back),
                        tint = if (canGoBack) contentColor else contentColor.copy(alpha = 0.30f),
                        modifier = Modifier.size(26.dp),
                    )
                }

                AnimatedVisibility(
                    visible = canGoForward,
                    enter = expandHorizontally(NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sharedSpring())) +
                        fadeIn(NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sharedSpring())),
                    exit = shrinkHorizontally(NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.exitSpring())) +
                        fadeOut(NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.exitSpring())),
                ) {
                    IconButton(
                        onClick = onForward,
                        enabled = canGoForward,
                        interactionSource = forwardInteraction,
                        modifier = Modifier
                            .size(50.dp)
                            .liquidPress(forwardInteraction, pressedScale = 0.88f)
                            .testTag("forward_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.nav_forward),
                            tint = contentColor,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            }
        }

        // Piece 2 (Middle): Rounded address capsule with page-menu icon (left), centered domain, Reload/X (right)
        LiquidGlassSurface(
            shape = RoundedCornerShape(25.dp),
            tier = GlassTier.BAR,
            pageTintColor = pageTintColor,
            highlightShift = (dragOffset.value / maxOffsetPx).coerceIn(-1f, 1f),
            elevation = 10.dp,
            borderHighlightColor = when {
                isQuickPageMenuOpen -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                isPrivateMode -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                else -> null
            },
            modifier = Modifier
                .weight(1f)
                .height(50.dp)
                .then(sharedBoundsModifier)
                .graphicsLayer {
                    scaleX = capsuleScaleX
                    scaleY = capsuleScaleY
                }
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
                                    NoiruseMotion.adaptive(reduceMotion, spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow)),
                                )
                            }
                        },
                        onDragCancel = {
                            scope.launch { dragOffset.animateTo(0f, NoiruseMotion.adaptive(reduceMotion, spring())) }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            val next = (dragOffset.value + dragAmount * 0.75f)
                                .coerceIn(-maxOffsetPx, maxOffsetPx)
                            scope.launch { dragOffset.snapTo(next) }
                        },
                    )
                },
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Centered domain / placeholder tap target spans maximal unobstructed width
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = if (isOnStartPage) 14.dp else 32.dp)
                        .liquidPress(addressInteraction, pressedScale = 0.96f)
                        .clickable(
                            interactionSource = addressInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onAddressBarTap,
                        )
                        .testTag("address_bar"),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isOnStartPage || displayHost.isBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (isPrivateMode) Icons.Rounded.Lock else Icons.Rounded.Search,
                                contentDescription = null,
                                tint = mutedColor,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(R.string.address_bar_placeholder),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = mutedColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else {
                        val domainFontSize = when {
                            displayHost.length > 22 -> 10.5.sp
                            displayHost.length > 18 -> 11.5.sp
                            displayHost.length > 13 -> 12.5.sp
                            else -> 14.sp
                        }
                        Text(
                            text = displayHost,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = domainFontSize,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.25).sp,
                            ),
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                if (!isOnStartPage) {
                    val matchedGeometry = LocalNoiruseMatchedGeometry.current
                    IconButton(
                        onClick = onOpenQuickPageMenu,
                        interactionSource = pageMenuInteraction,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .size(48.dp)
                            .offset(x = (-5).dp)
                            .reportAnchorRect { matchedGeometry?.pageMenuButtonRect = it }
                            .liquidPress(pageMenuInteraction, pressedScale = 0.86f)
                            .testTag("page_menu_icon_button"),
                    ) {
                        PageMenuGlyphIcon(
                            color = if (isQuickPageMenuOpen) MaterialTheme.colorScheme.primary else contentColor,
                            contentDescription = stringResource(R.string.page_menu_desc),
                            modifier = Modifier.size(17.dp),
                        )
                    }

                    IconButton(
                        onClick = onReloadOrStop,
                        interactionSource = reloadInteraction,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .size(48.dp)
                            .offset(x = 4.dp)
                            .liquidPress(reloadInteraction, pressedScale = 0.86f)
                            .testTag(if (isLoading) "stop_button" else "reload_button"),
                    ) {
                        AnimatedContent(
                            targetState = isLoading,
                            transitionSpec = {
                                (fadeIn(NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.pressSpring())) +
                                    scaleIn(initialScale = 0.65f, animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.pressSpring())))
                                    .togetherWith(
                                        fadeOut(NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.exitSpring())) +
                                            scaleOut(targetScale = 0.65f, animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.exitSpring())),
                                    )
                            },
                            label = "reloadStopIconMorph",
                        ) { loading ->
                            Icon(
                                imageVector = if (loading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                contentDescription = stringResource(
                                    if (loading) R.string.nav_stop else R.string.nav_reload,
                                ),
                                tint = contentColor,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                // Vivid blue -> violet -> pink gradient progress line inset neatly inside capsule curve
                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 24.dp, vertical = 2.dp)
                            .fillMaxWidth()
                            .height(2.5.dp)
                            .clip(NoiruseRadius.Pill)
                            .background(contentColor.copy(alpha = 0.14f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedProgress)
                                .height(2.5.dp)
                                .clip(NoiruseRadius.Pill)
                                .background(progressBrush),
                        )
                    }
                }
            }
        }

        // Piece 3 (Right): Round "•••" glass button that smoothly hands off to its morphing popup
        val matchedGeometry = LocalNoiruseMatchedGeometry.current
        LiquidGlassSurface(
            shape = CircleShape,
            tier = GlassTier.BAR,
            pageTintColor = pageTintColor,
            elevation = 10.dp,
            borderHighlightColor = if (isPrivateMode) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else null,
            modifier = Modifier
                .size(50.dp)
                .reportAnchorRect { matchedGeometry?.moreButtonRect = it }
                .graphicsLayer {
                    alpha = moreAlpha
                    scaleX = moreScale
                    scaleY = moreScale
                },
        ) {
            IconButton(
                onClick = onOpenMoreMenu,
                interactionSource = moreInteraction,
                modifier = Modifier
                    .fillMaxSize()
                    .liquidPress(moreInteraction, pressedScale = 0.86f)
                    .testTag("more_menu_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = stringResource(R.string.more_menu_desc),
                    tint = contentColor,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

/**
 * Custom iOS-26-Safari page-menu glyph: rounded box above two clean horizontal lines.
 */
@Composable
fun PageMenuGlyphIcon(
    color: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier.semantics {
            if (contentDescription != null) this.contentDescription = contentDescription
        },
    ) {
        val stroke = (size.minDimension * 0.11f).coerceAtLeast(1.8f)
        val rectHeight = size.height * 0.42f
        val rectTop = size.height * 0.10f
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * 0.10f, rectTop),
            size = Size(size.width * 0.80f, rectHeight),
            cornerRadius = CornerRadius(size.minDimension * 0.16f, size.minDimension * 0.16f),
            style = Stroke(width = stroke),
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.10f, size.height * 0.72f),
            end = Offset(size.width * 0.90f, size.height * 0.72f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.10f, size.height * 0.90f),
            end = Offset(size.width * 0.68f, size.height * 0.90f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun CompactDomainPill(
    displayHost: String,
    isSecure: Boolean,
    isPrivateMode: Boolean,
    isLoading: Boolean,
    loadProgress: Float,
    pageTintColor: Color?,
    canSwipeTabs: Boolean,
    sharedBoundsModifier: Modifier = Modifier,
    onSwitchTab: (Int) -> Boolean,
    onClick: () -> Unit,
) {
    val contentColor = glassContentColor(pageTintColor)
    val reduceMotion = LocalNoiruseReduceMotion.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val dragOffset = remember { Animatable(0f) }
    val switchThresholdPx = with(density) { 46.dp.toPx() }
    val maxOffsetPx = with(density) { 70.dp.toPx() }
    val compactStretch = if (reduceMotion) 0f else (abs(dragOffset.value) / maxOffsetPx).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = if (isLoading) loadProgress.coerceIn(0.06f, 0.98f) else 0f,
        animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.floatSpring()),
        label = "compactLoadProgress",
    )
    val restoreDesc = stringResource(R.string.toolbar_restore_desc)

    LiquidGlassSurface(
        modifier = Modifier
            .height(48.dp)
            .widthIn(min = 128.dp, max = 280.dp)
            .then(sharedBoundsModifier)
            .graphicsLayer {
                scaleX = 1f + 0.045f * compactStretch
                scaleY = 1f - 0.035f * compactStretch
            }
            .offset { IntOffset(dragOffset.value.roundToInt(), 0) }
            .pointerInput(canSwipeTabs, reduceMotion) {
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
                                NoiruseMotion.adaptive(reduceMotion, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)),
                            )
                        }
                    },
                    onDragCancel = {
                        scope.launch { dragOffset.animateTo(0f, NoiruseMotion.adaptive(reduceMotion, spring())) }
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val next = (dragOffset.value + dragAmount * 0.75f)
                            .coerceIn(-maxOffsetPx, maxOffsetPx)
                        scope.launch { dragOffset.snapTo(next) }
                    },
                )
            }
            .clip(RoundedCornerShape(50))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = restoreDesc }
            .testTag("compact_address_pill"),
        shape = RoundedCornerShape(50),
        tier = GlassTier.BAR,
        pageTintColor = pageTintColor,
        highlightShift = (dragOffset.value / maxOffsetPx).coerceIn(-1f, 1f),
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
                if (isSecure) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = contentColor.copy(alpha = 0.75f),
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = displayHost,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isLoading) {
                val glass = NoiruseThemeTokens.glass
                val progressBrush = if (glass.isDark) NoiruseGradients.progressBarDark else NoiruseGradients.progressBar
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 22.dp, vertical = 4.dp)
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .clip(NoiruseRadius.Pill)
                        .background(contentColor.copy(alpha = 0.14f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress)
                            .height(2.5.dp)
                            .clip(NoiruseRadius.Pill)
                            .background(progressBrush),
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
    hasClipboardHint: Boolean,
    sharedBoundsModifier: Modifier = Modifier,
    onInputChange: (String) -> Unit,
    onSubmit: (String) -> Unit,
    onPasteAndGo: () -> Unit,
    onCancel: () -> Unit,
) {
    val glass = NoiruseThemeTokens.glass
    val focusRequester = remember { FocusRequester() }
    val trimmed = input.trim()
    val looksLikeUrl = remember(trimmed) { UrlResolver.looksLikeUrl(trimmed) }
    val showPasteHint = hasClipboardHint || (!clipboardText.isNullOrBlank() && clipboardText != trimmed)
    var textFieldValue by remember {
        mutableStateOf(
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
        modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (trimmed.isNotEmpty() || showPasteHint) {
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = NoiruseRadius.Menu,
                tier = GlassTier.MENU,
                elevation = NoiruseElevation.menu,
                contourGlow = true,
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

                    if (showPasteHint) {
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
                                .clickable {
                                    if (!clipboardText.isNullOrBlank()) {
                                        onSubmit(clipboardText)
                                    } else {
                                        onPasteAndGo()
                                    }
                                }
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
                                    text = clipboardText ?: "Tap to paste link from clipboard",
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LiquidGlassSurface(
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .then(sharedBoundsModifier),
                shape = RoundedCornerShape(25.dp),
                tier = GlassTier.MENU,
                elevation = 16.dp,
                borderHighlightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
            ) {
                val fg = MaterialTheme.colorScheme.onSurface
                val muted = MaterialTheme.colorScheme.onSurfaceVariant
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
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
                                color = muted,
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
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = fg),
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
                                tint = muted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            LiquidGlassSurface(
                shape = CircleShape,
                tier = GlassTier.BAR,
                elevation = 10.dp,
            ) {
                NoiruseGlassTextButton(
                    label = stringResource(R.string.search_field_cancel),
                    onClick = onCancel,
                    modifier = Modifier
                        .height(50.dp)
                        .padding(horizontal = 4.dp)
                        .testTag("cancel_address_button"),
                )
            }
        }
    }
}
