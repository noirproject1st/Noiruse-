package com.example.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.browser.BrowserViewModel
import com.example.browser.LibraryTab
import com.example.browser.SitePermissionKind
import com.example.browser.WebViewManager
import com.example.data.SitePermissionEntity
import com.example.data.TabEntity
import com.example.ui.components.AddBookmarkToDialog
import com.example.ui.components.AutofillVaultSheet
import com.example.ui.components.ClearDataSheet
import com.example.ui.components.ConnectionSecurityDialog
import com.example.ui.components.DownloadsSheet
import com.example.ui.components.EdgeSwipeBackForwardOverlay
import com.example.ui.components.FindInPageBar
import com.example.ui.components.FloatingBottomBar
import com.example.ui.components.FullPageMenuSheet
import com.example.ui.components.HideModeFloatingBar
import com.example.ui.components.LibrarySheet
import com.example.ui.components.LinkPreviewSheet
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.LocalNoiruseMatchedGeometry
import com.example.ui.components.ListenMiniBar
import com.example.ui.components.MoreMenuPopup
import com.example.ui.components.NoiruseGlassPillButton
import com.example.ui.components.NoiruseMatchedGeometryState
import com.example.ui.components.PrivacyReportSheet
import com.example.ui.components.PrivateLockOverlay
import com.example.ui.components.ProfilesSheet
import com.example.ui.components.QuickPageMenuPanel
import com.example.ui.components.ReaderOverlay
import com.example.ui.components.RecentlyClosedSheet
import com.example.ui.components.LiveDownloadCapsule
import com.example.ui.components.ReportIssueDialog
import com.example.ui.components.SettingsSheet
import com.example.ui.components.SitePermissionPromptDialog
import com.example.ui.components.SitePermissionsSheet
import com.example.ui.components.StartPageCustomizeSheet
import com.example.ui.components.StartPageView
import com.example.ui.components.StatusToastBanner
import com.example.ui.components.TabGridOverlay
import com.example.ui.components.TabGroupsSheet
import com.example.ui.components.TopStatusPill
import com.example.ui.components.TranslateSheet
import com.example.ui.components.UndoTabClosedBanner
import com.example.ui.components.WebErrorOverlay
import androidx.compose.foundation.layout.statusBars
import com.example.data.ThemeMode
import com.example.ui.theme.LocalNoiruseReduceMotion
import com.example.ui.theme.NoiruseMotion
import com.example.ui.theme.NoiruseRadius
import com.example.ui.theme.NoiruseThemeTokens
import com.example.util.PrivateLockHelper
import com.example.util.SegmentedDownloadEngine
import com.example.util.ShareHelper
import com.example.util.UrlResolver
import kotlinx.coroutines.launch

@Composable
fun BrowserScreen(
    viewModel: BrowserViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val fullscreenView by viewModel.fullscreenVideoView.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val view = LocalView.current
    val glass = NoiruseThemeTokens.glass
    val reduceMotion = LocalNoiruseReduceMotion.current
    val activeTab = uiState.activeTab

    // Enter landscape + immersive mode whenever HTML5 fullscreen video is active
    DisposableEffect(fullscreenView) {
        val activity = context.findActivity()
        val window = activity?.window
        if (fullscreenView != null && activity != null && window != null) {
            val previousOrientation = activity.requestedOrientation
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
            onDispose {
                activity.requestedOrientation = previousOrientation
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        } else {
            if (activity != null && window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
            onDispose { }
        }
    }

    // Zero-permission Android Photo Picker for custom Start Page wallpaper
    val wallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.setCustomWallpaperFromUri(uri)
        }
    }

    // Track pending "remember" choice while the OS runtime permission dialog is shown
    var pendingRememberChoice by remember { mutableStateOf(false) }
    val sitePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val granted = results.values.any { it } && results.isNotEmpty()
        viewModel.resolvePendingPermission(
            allow = true,
            rememberForSite = pendingRememberChoice,
            androidPermissionsGranted = granted,
        )
    }

    // Fallback credential launcher for API 24-27 or when BiometricPrompt is unavailable
    val privateCredentialLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.unlockPrivateMode()
        }
    }

    val promptTitle = stringResource(R.string.private_lock_prompt_title)
    val promptSubtitle = stringResource(R.string.private_lock_prompt_subtitle)
    val launchPrivateUnlock: () -> Unit = {
        val usedBiometric = PrivateLockHelper.canUseBiometricPrompt(context) &&
            PrivateLockHelper.authenticateWithBiometricPrompt(
                context = context,
                title = promptTitle,
                subtitle = promptSubtitle,
                onSuccess = viewModel::unlockPrivateMode,
                onError = { _ -> },
            )
        if (!usedBiometric) {
            val intent = PrivateLockHelper.createCredentialIntent(
                context = context,
                title = promptTitle,
                description = promptSubtitle,
            )
            if (intent != null) {
                privateCredentialLauncher.launch(intent)
            } else {
                // Only reached if user disabled their device lock after enabling Private Lock.
                viewModel.unlockPrivateMode()
            }
        }
    }

    val isPrivateLocked = uiState.isPrivateMode && uiState.isPrivateLocked
    val anyOverlayOpen = fullscreenView != null ||
        isPrivateLocked ||
        uiState.isTabGridOpen ||
        uiState.isAddressEditing ||
        uiState.isGroupsSheetOpen ||
        uiState.isRecentlyClosedSheetOpen ||
        uiState.isLibrarySheetOpen ||
        uiState.isMoreMenuOpen ||
        uiState.isQuickPageMenuOpen ||
        uiState.isPageMenuSheetOpen ||
        uiState.isAddBookmarkToOpen ||
        uiState.isHideModeActive ||
        uiState.isConnectionSecurityOpen ||
        uiState.isReportIssueOpen ||
        uiState.isCustomizeStartOpen ||
        uiState.isPrivacyReportOpen ||
        uiState.isSitePermissionsOpen ||
        uiState.isClearDataOpen ||
        uiState.isReaderOpen ||
        uiState.isFindInPageOpen ||
        uiState.isTranslateSheetOpen ||
        uiState.isDownloadsSheetOpen ||
        uiState.isProfilesSheetOpen ||
        uiState.isAutofillSheetOpen ||
        uiState.isSettingsSheetOpen ||
        uiState.pendingSitePermission != null ||
        uiState.linkPreview != null

    val density = LocalDensity.current
    val isImeOpen = WindowInsets.ime.getBottom(density) > 0
    val hideBarForPageInput = isImeOpen && !uiState.isAddressEditing && !uiState.isOnStartPage

    val topPageColorRaw = if (!uiState.isOnStartPage) {
        (uiState.sampledTopColorArgb ?: uiState.sampledPageColorArgb)?.let { Color(it) }
    } else {
        null
    }
    val bottomPageColorRaw = if (!uiState.isOnStartPage) {
        (uiState.sampledBottomColorArgb ?: uiState.sampledTopColorArgb ?: uiState.sampledPageColorArgb)
            ?.let { Color(it) }
    } else {
        null
    }
    val topPageColor by animateColorAsState(
        targetValue = topPageColorRaw ?: MaterialTheme.colorScheme.background,
        animationSpec = NoiruseMotion.sharedSpring(),
        label = "topPageColor",
    )
    val bottomPageColor by animateColorAsState(
        targetValue = bottomPageColorRaw ?: MaterialTheme.colorScheme.background,
        animationSpec = NoiruseMotion.sharedSpring(),
        label = "bottomPageColor",
    )
    val pageTintColor = bottomPageColorRaw

    // Reserved bottom height inside the actual WebView container so fixed-bottom web toolbars
    // (like aistudio.google.com, YouTube, etc.) stay completely visible above the floating bar.
    val showBottomBar = !uiState.isTabGridOpen &&
        !uiState.isRestoring &&
        !isPrivateLocked &&
        !uiState.isHideModeActive &&
        !uiState.isToolbarManuallyHidden &&
        !hideBarForPageInput

    val targetWebViewBottomBarInset = when {
        uiState.isOnStartPage -> 0.dp
        hideBarForPageInput -> 0.dp
        uiState.isToolbarManuallyHidden -> 0.dp
        uiState.isBarCompact -> 54.dp
        else -> 64.dp
    }
    val animatedWebViewBottomInset by animateDpAsState(
        targetValue = targetWebViewBottomBarInset,
        animationSpec = NoiruseMotion.dpSpring(),
        label = "webViewBottomInset",
    )
    val topScrollGlassAlpha by animateFloatAsState(
        targetValue = if (!uiState.isOnStartPage && uiState.activePageScrollY > 24) 1f else 0f,
        animationSpec = NoiruseMotion.floatSpring(),
        label = "topScrollGlassAlpha",
    )

    // Handle system Back cleanly in priority order
    val hasBackAction = anyOverlayOpen || uiState.canGoBack

    BackHandler(enabled = hasBackAction) {
        when {
            fullscreenView != null -> viewModel.exitFullscreenVideo()
            uiState.pendingSitePermission != null -> viewModel.resolvePendingPermission(
                allow = false,
                rememberForSite = false,
            )
            uiState.linkPreview != null -> viewModel.dismissLinkPreview()
            uiState.isConnectionSecurityOpen -> viewModel.closeConnectionSecurity()
            uiState.isReportIssueOpen -> viewModel.closeReportIssue()
            uiState.isAddBookmarkToOpen -> viewModel.closeAddBookmarkToDialog()
            uiState.isHideModeActive -> viewModel.stopHideMode()
            uiState.isClearDataOpen -> viewModel.closeClearDataSheet()
            uiState.isSitePermissionsOpen -> viewModel.closeSitePermissions()
            uiState.isPrivacyReportOpen -> viewModel.closePrivacyReport()
            uiState.isAutofillSheetOpen -> viewModel.closeAutofillSheet()
            uiState.isProfilesSheetOpen -> viewModel.closeProfilesSheet()
            uiState.isDownloadsSheetOpen -> viewModel.closeDownloadsSheet()
            uiState.isTranslateSheetOpen -> viewModel.closeTranslateSheet()
            uiState.isSettingsSheetOpen -> viewModel.closeSettingsSheet()
            uiState.isFindInPageOpen -> viewModel.closeFindInPage()
            uiState.isReaderOpen -> viewModel.closeReaderMode()
            uiState.isPageMenuSheetOpen -> viewModel.closePageMenuSheet()
            uiState.isQuickPageMenuOpen -> viewModel.closeQuickPageMenu()
            uiState.isMoreMenuOpen -> viewModel.closeMoreMenu()
            uiState.isCustomizeStartOpen -> viewModel.closeCustomizeStart()
            uiState.isLibrarySheetOpen -> viewModel.closeLibrarySheet()
            uiState.isGroupsSheetOpen -> viewModel.closeGroupsSheet()
            uiState.isRecentlyClosedSheetOpen -> viewModel.closeRecentlyClosedSheet()
            uiState.isAddressEditing -> viewModel.cancelAddressEditing()
            uiState.isTabGridOpen -> viewModel.closeTabGrid()
            isPrivateLocked -> viewModel.setPrivateMode(false)
            uiState.canGoBack -> viewModel.goBack()
        }
    }

    // Smooth app-launch zoom (~0.3s shared spring)
    val launchScale = remember { Animatable(0.95f) }
    val launchAlpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch {
            launchScale.animateTo(1f, NoiruseMotion.sharedSpring())
        }
        launch {
            launchAlpha.animateTo(1f, NoiruseMotion.sharedSpring())
        }
    }

    // Persisted Page Menu Edit-mode hidden action keys
    val pageMenuPrefs = remember(context) {
        context.getSharedPreferences("noiruse_page_menu", Context.MODE_PRIVATE)
    }
    var hiddenPageActionKeys by remember {
        mutableStateOf(pageMenuPrefs.getStringSet("hidden_actions", emptySet())?.toSet() ?: emptySet())
    }

    val matchedGeometry = remember { NoiruseMatchedGeometryState() }

    val anySheetOpen = uiState.isGroupsSheetOpen ||
        uiState.isRecentlyClosedSheetOpen ||
        uiState.isLibrarySheetOpen ||
        uiState.isPageMenuSheetOpen ||
        uiState.isCustomizeStartOpen ||
        uiState.isPrivacyReportOpen ||
        uiState.isSitePermissionsOpen ||
        uiState.isClearDataOpen ||
        uiState.isTranslateSheetOpen ||
        uiState.isDownloadsSheetOpen ||
        uiState.isProfilesSheetOpen ||
        uiState.isAutofillSheetOpen ||
        uiState.isSettingsSheetOpen ||
        uiState.linkPreview != null
    val targetRecessScale = when {
        reduceMotion -> 1f
        uiState.isTabGridOpen -> 0.92f
        anySheetOpen -> 0.94f
        else -> 1f
    }
    val targetRecessCorner = when {
        reduceMotion -> 0.dp
        uiState.isTabGridOpen -> 28.dp
        anySheetOpen -> 24.dp
        else -> 0.dp
    }
    val targetRecessAlpha = when {
        reduceMotion -> 1f
        uiState.isTabGridOpen -> 0.84f
        anySheetOpen -> 0.92f
        else -> 1f
    }
    val recessScale by animateFloatAsState(
        targetValue = targetRecessScale,
        animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sheetSpring()),
        label = "recessScale",
    )
    val recessCorner by animateDpAsState(
        targetValue = targetRecessCorner,
        animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sheetSpring()),
        label = "recessCorner",
    )
    val recessAlpha by animateFloatAsState(
        targetValue = targetRecessAlpha,
        animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sheetSpring()),
        label = "recessAlpha",
    )

    CompositionLocalProvider(LocalNoiruseMatchedGeometry provides matchedGeometry) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .onSizeChanged { matchedGeometry.rootSize = it }
                .graphicsLayer {
                    scaleX = launchScale.value
                    scaleY = launchScale.value
                    alpha = launchAlpha.value
                }
                .background(MaterialTheme.colorScheme.background),
        ) {
        // Recessed background stack container (flat 2D scale/clip/alpha so AndroidView WebView stays artifact-free)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = recessScale
                    scaleY = recessScale
                    alpha = recessAlpha
                    if (recessCorner > 0.5.dp) {
                        shape = RoundedCornerShape(recessCorner)
                        clip = true
                    }
                }
                .background(bottomPageColor),
        ) {
        val error = uiState.pageError
        when {
            uiState.isRestoring -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    com.example.ui.components.NoiruseGlassCircularLoader(
                        size = 30.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            isPrivateLocked -> {
                PrivateLockOverlay(
                    onUnlock = launchPrivateUnlock,
                    onSwitchToRegular = { viewModel.setPrivateMode(false) },
                )
            }

            activeTab == null || activeTab.isBlank -> {
                StartPageView(
                    themeMode = uiState.themeMode,
                    wallpaper = uiState.wallpaper,
                    customWallpaperPath = uiState.customWallpaperPath,
                    showFavorites = uiState.showFavorites,
                    showFrequentlyVisited = uiState.showFrequentlyVisited,
                    favorites = uiState.favoritesForActiveProfile,
                    frequentlyVisited = uiState.frequentlyVisited,
                    totalTrackersBlocked = uiState.totalTrackersBlocked,
                    onSelectThemeMode = viewModel::setThemeMode,
                    onFocusSearch = viewModel::startAddressEditing,
                    onOpenUrl = viewModel::openUrlFromLibrary,
                    onAddFavorite = { url, title ->
                        viewModel.addBookmark(url, title, isFavorite = true)
                    },
                    onRemoveFavorite = { id ->
                        viewModel.toggleBookmarkFavorite(id, isFavorite = false)
                    },
                    onOpenLibraryTab = viewModel::openLibrarySheet,
                    onOpenCustomize = viewModel::openCustomizeStart,
                    isPrivateMode = uiState.isPrivateMode,
                    onOpenPrivacyReport = viewModel::openPrivacyReport,
                    onOpenSettings = viewModel::openSettingsSheet,
                )
            }

            error != null -> {
                WebErrorOverlay(
                    error = error,
                    onRetry = viewModel::retryCurrentTab,
                    onGoHome = viewModel::goToStartPageForActiveTab,
                    modifier = Modifier.statusBarsPadding(),
                )
            }

            else -> {
                // Edge-to-edge top status bar color band matching the webpage top color (no white strip)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsTopHeight(WindowInsets.statusBars)
                        .background(topPageColor),
                )

                // Resize the actual WebView container cleanly above the floating bottom bar & IME
                // so fixed-bottom website controls are never hidden behind the bar or keyboard.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .then(
                            if (hideBarForPageInput) {
                                Modifier.windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                            } else {
                                Modifier
                                    .navigationBarsPadding()
                                    .padding(bottom = animatedWebViewBottomInset)
                            },
                        ),
                ) {
                    ActiveWebViewHost(
                        tab = activeTab,
                        webViewVersion = uiState.webViewVersion,
                        viewModel = viewModel,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                // Uniform translucent glass top bar fades in smoothly when scrolled under status bar
                if (topScrollGlassAlpha > 0.01f) {
                    val isDarkTop = topPageColor.luminance() < 0.45f
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsTopHeight(WindowInsets.statusBars)
                            .graphicsLayer { alpha = topScrollGlassAlpha }
                            .background(
                                Brush.verticalGradient(
                                    colors = if (isDarkTop) {
                                        listOf(
                                            topPageColor.copy(alpha = 0.88f),
                                            topPageColor.copy(alpha = 0.56f),
                                        )
                                    } else {
                                        listOf(
                                            topPageColor.copy(alpha = 0.90f),
                                            topPageColor.copy(alpha = 0.60f),
                                        )
                                    },
                                ),
                            ),
                    )
                }

                // Safari-style left/right edge swipe navigation with cached history bitmap previews
                if (!anyOverlayOpen) {
                    EdgeSwipeBackForwardOverlay(
                        canGoBack = uiState.canGoBack,
                        canGoForward = uiState.canGoForward,
                        onBack = viewModel::goBack,
                        onForward = viewModel::goForward,
                        backPreviewProvider = viewModel::getBackPreview,
                        forwardPreviewProvider = viewModel::getForwardPreview,
                        onPreparePreview = viewModel::captureCurrentHistorySnapshot,
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding(),
                    )
                }
            }
        }
        } // end recessed background stack container

        // Top floating status pill (offline alert / slow page notice)
        if (!uiState.isTabGridOpen && !isPrivateLocked) {
            TopStatusPill(
                isOnline = uiState.isOnline,
                isSlowPage = uiState.isSlowPage,
                onDismissSlowPage = viewModel::dismissSlowPageBanner,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }

        // ColorOS-17-style Live Download Capsule when one or more downloads are actively running
        val runningDownloads = remember(uiState.downloadLiveProgress) {
            uiState.downloadLiveProgress.values.filter {
                it.status == SegmentedDownloadEngine.STATUS_RUNNING
            }
        }
        if (
            runningDownloads.isNotEmpty() &&
            !uiState.isDownloadsSheetOpen &&
            !uiState.isTabGridOpen &&
            !isPrivateLocked &&
            !uiState.showGoogleSignInBanner &&
            uiState.isOnline &&
            !uiState.isSlowPage
        ) {
            LiveDownloadCapsule(
                activeDownloads = runningDownloads,
                onClick = viewModel::openDownloadsSheet,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }

        // Honest Google Sign-In Custom Tab banner (no UA spoofing)
        AnimatedVisibility(
            visible = uiState.showGoogleSignInBanner && !uiState.isTabGridOpen && !isPrivateLocked,
            enter = NoiruseMotion.bannerEnter(reduceMotion),
            exit = NoiruseMotion.bannerExit(reduceMotion),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            LiquidGlassSurface(
                shape = NoiruseRadius.Card,
                tier = com.example.ui.components.GlassTier.MENU,
                elevation = 16.dp,
                borderHighlightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .testTag("google_signin_banner"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInBrowser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(20.dp),
                        )
                        Text(
                            text = stringResource(R.string.google_signin_banner),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = viewModel::dismissGoogleSignInBanner,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("google_signin_dismiss"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_close),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 8.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        NoiruseGlassPillButton(
                            label = stringResource(R.string.google_signin_open_custom_tab),
                            onClick = { viewModel.openCurrentInCustomTab(context) },
                            primary = true,
                            modifier = Modifier.testTag("google_signin_open_custom_tab"),
                        )
                    }
                }
            }
        }

        // Soft scrim when editing address bar so tapping outside cancels cleanly
        AnimatedVisibility(
            visible = uiState.isAddressEditing && !uiState.isTabGridOpen && !isPrivateLocked,
            enter = fadeIn(NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sharedSpring())),
            exit = fadeOut(NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.exitSpring())),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(glass.glassScrim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = viewModel::cancelAddressEditing,
                    ),
            )
        }

        // Cohesive safe-area backdrop directly behind the gesture indicator / 3-button nav bar
        // so the Android system navigation controls remain cleanly separated and always legible.
        if (!uiState.isTabGridOpen && !isPrivateLocked && !uiState.isOnStartPage && !hideBarForPageInput) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsBottomHeight(WindowInsets.navigationBars)
                    .background(bottomPageColor.copy(alpha = 0.94f)),
            )
        }

        // Single floating iOS-Safari-style Liquid Glass bottom bar
        AnimatedVisibility(
            visible = showBottomBar,
            enter = NoiruseMotion.floatingBarEnter(reduceMotion),
            exit = NoiruseMotion.floatingBarExit(reduceMotion),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            FloatingBottomBar(
                uiState = uiState,
                onAddressBarTap = viewModel::startAddressEditing,
                onAddressInputChange = viewModel::updateAddressInput,
                onSubmitAddress = viewModel::submitAddress,
                onCancelEditing = viewModel::cancelAddressEditing,
                onExpandCompactBar = viewModel::showToolbarManually,
                onBack = viewModel::goBack,
                onForward = viewModel::goForward,
                onReloadOrStop = viewModel::reloadOrStop,
                onOpenQuickPageMenu = viewModel::openQuickPageMenu,
                onOpenMoreMenu = viewModel::openMoreMenu,
                onSwitchTab = viewModel::switchAdjacentTab,
                onPasteAndGo = viewModel::pasteAndGo,
            )
        }

        // Subtle easy-to-tap restore pill when the user chooses "Hide Toolbar"
        AnimatedVisibility(
            visible = uiState.isToolbarManuallyHidden &&
                !uiState.isOnStartPage &&
                !uiState.isTabGridOpen &&
                !isPrivateLocked &&
                !uiState.isHideModeActive &&
                !hideBarForPageInput,
            enter = NoiruseMotion.floatingBarEnter(reduceMotion),
            exit = NoiruseMotion.floatingBarExit(reduceMotion),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 8.dp),
        ) {
            val fg = if (bottomPageColor.luminance() < 0.45f) Color.White else com.example.ui.theme.NoiruseSurfaceTokens.onLightPageInk()
            LiquidGlassSurface(
                shape = NoiruseRadius.Pill,
                pageTintColor = pageTintColor,
                elevation = 10.dp,
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(48.dp)
                    .clip(NoiruseRadius.Pill)
                    .clickable(role = Role.Button, onClick = viewModel::showToolbarManually)
                    .testTag("restore_toolbar_pill"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = stringResource(R.string.toolbar_restore_desc),
                        tint = fg,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = UrlResolver.displayHost(activeTab?.url.orEmpty())
                            .ifBlank { stringResource(R.string.toolbar_restore_desc) },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Floating control bar while user is tapping distracting elements to hide
        HideModeFloatingBar(
            visible = uiState.isHideModeActive && !uiState.isTabGridOpen && !isPrivateLocked,
            hiddenCount = uiState.hiddenSelectorsForCurrentHost.size,
            onUndo = viewModel::undoLastHiddenElement,
            onReset = viewModel::resetHiddenElementsForCurrentHost,
            onDone = viewModel::stopHideMode,
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        // Tab overview grid overlay (scoped to active Tab Group with Pinned strip)
        TabGridOverlay(
            visible = uiState.isTabGridOpen,
            tabs = uiState.tabsInActiveGroup,
            groups = uiState.groups,
            activeGroupId = uiState.activeGroupId,
            activeGroupName = uiState.activeGroup?.name ?: stringResource(R.string.app_name),
            activeTabId = uiState.activeTabId,
            recentlyClosedCount = uiState.recentlyClosedList.size,
            thumbnailsVersion = uiState.thumbnailsVersion,
            getThumbnailFile = viewModel::getThumbnailFile,
            onSelectTab = viewModel::selectTab,
            onCloseTab = viewModel::closeTab,
            onTogglePinTab = viewModel::togglePinTab,
            onMoveTabToGroup = viewModel::moveTabToGroup,
            onOpenGroupsSheet = viewModel::openGroupsSheet,
            onOpenRecentlyClosed = viewModel::openRecentlyClosedSheet,
            onNewTab = {
                matchedGeometry.activeTabCardRect = null
                viewModel.createNewTab(openAddressEditor = true)
            },
            onCloseAll = {
                matchedGeometry.activeTabCardRect = null
                viewModel.closeAllTabs()
            },
            onDone = viewModel::closeTabGrid,
            isPrivateMode = uiState.isPrivateMode,
            privateLockEnabled = uiState.privacySettings.privateLockEnabled,
            onTogglePrivateMode = viewModel::setPrivateMode,
            onLockPrivateNow = viewModel::lockPrivateModeNow,
        )

        // Tab Groups sheet
        AnimatedVisibility(
            visible = uiState.isGroupsSheetOpen,
            enter = NoiruseMotion.sheetEnter(reduceMotion),
            exit = NoiruseMotion.sheetExit(reduceMotion),
            modifier = Modifier.fillMaxSize(),
        ) {
            TabGroupsSheet(
                groups = uiState.groups,
                activeGroupId = uiState.activeGroupId,
                allTabs = uiState.tabs,
                onSelectGroup = viewModel::selectTabGroup,
                onCreateGroup = viewModel::createTabGroup,
                onRenameGroup = viewModel::renameTabGroup,
                onDeleteGroup = viewModel::deleteTabGroup,
                onDismiss = viewModel::closeGroupsSheet,
                isMultiProfileSupported = uiState.isMultiProfileSupported,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Recently Closed tabs sheet
        AnimatedVisibility(
            visible = uiState.isRecentlyClosedSheetOpen,
            enter = NoiruseMotion.sheetEnter(reduceMotion),
            exit = NoiruseMotion.sheetExit(reduceMotion),
            modifier = Modifier.fillMaxSize(),
        ) {
            RecentlyClosedSheet(
                entries = uiState.recentlyClosedList,
                onReopen = viewModel::reopenRecentlyClosed,
                onClearAll = viewModel::clearRecentlyClosed,
                onDismiss = viewModel::closeRecentlyClosedSheet,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Start Page Customize sheet
        AnimatedVisibility(
            visible = uiState.isCustomizeStartOpen,
            enter = NoiruseMotion.sheetEnter(reduceMotion),
            exit = NoiruseMotion.sheetExit(reduceMotion),
            modifier = Modifier.fillMaxSize(),
        ) {
            StartPageCustomizeSheet(
                wallpaper = uiState.wallpaper,
                customWallpaperPath = uiState.customWallpaperPath,
                showFavorites = uiState.showFavorites,
                showFrequentlyVisited = uiState.showFrequentlyVisited,
                onSelectWallpaper = viewModel::setStartWallpaper,
                onPickCustomPhoto = {
                    wallpaperPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
                onToggleFavorites = viewModel::setShowFavorites,
                onToggleFrequentlyVisited = viewModel::setShowFrequentlyVisited,
                onDismiss = viewModel::closeCustomizeStart,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Right "•••" popup morphing out of the bottom-right button
        MoreMenuPopup(
            visible = uiState.isMoreMenuOpen,
            isOnStartPage = uiState.isOnStartPage,
            isBookmarked = uiState.isCurrentPageBookmarked,
            pageTintColor = pageTintColor,
            onShare = {
                val tab = uiState.activeTab ?: return@MoreMenuPopup
                if (!tab.isBlank && !UrlResolver.isOfflineFile(tab.url)) {
                    ShareHelper.sharePage(context, tab.url, tab.title)
                }
            },
            onToggleBookmark = viewModel::toggleCurrentBookmark,
            onAddBookmarkTo = viewModel::openAddBookmarkToDialog,
            onNewTab = { viewModel.createNewTab(openAddressEditor = true) },
            onNewPrivateTab = {
                viewModel.setPrivateMode(true)
                viewModel.createNewTab(openAddressEditor = true)
            },
            onOpenBookmarks = { viewModel.openLibrarySheet(LibraryTab.BOOKMARKS) },
            onOpenAllTabs = viewModel::openTabGrid,
            onDismiss = viewModel::closeMoreMenu,
            themeMode = uiState.themeMode,
            onOpenPrivacyReport = viewModel::openPrivacyReport,
            onOpenSettings = viewModel::openSettingsSheet,
            onCycleThemeMode = {
                val next = when (uiState.themeMode) {
                    ThemeMode.AUTO -> ThemeMode.LIGHT
                    ThemeMode.LIGHT -> ThemeMode.DARK
                    ThemeMode.DARK -> ThemeMode.AUTO
                }
                viewModel.setThemeMode(next)
            },
        )

        // Compact quick page-menu panel morphing above the address capsule
        QuickPageMenuPanel(
            visible = uiState.isQuickPageMenuOpen && !uiState.isOnStartPage,
            hiddenCount = uiState.hiddenSelectorsForCurrentHost.size,
            pageTintColor = pageTintColor,
            onHideDistracting = viewModel::startHideMode,
            onResetHidden = viewModel::resetHiddenElementsForCurrentHost,
            onTranslateEnglish = {
                viewModel.closeQuickPageMenu()
                viewModel.translateWithMlKit("en")
            },
            onTranslateBangla = {
                viewModel.closeQuickPageMenu()
                viewModel.translateWithMlKit("bn")
            },
            onFindOnPage = viewModel::openFindInPage,
            onDecreaseText = { viewModel.adjustTextZoom(-15) },
            onIncreaseText = { viewModel.adjustTextZoom(15) },
            onOpenFullPageMenu = viewModel::openPageMenuSheet,
            onDismiss = viewModel::closeQuickPageMenu,
        )

        // Full "Page Menu" sheet with Page Actions, Tab Actions, and Website Settings
        val currentSiteRule = uiState.sitePermissions.firstOrNull {
            it.host.equals(uiState.currentHost, ignoreCase = true)
        }
        FullPageMenuSheet(
            visible = uiState.isPageMenuSheetOpen && activeTab != null && !activeTab.isBlank,
            domain = uiState.currentHost,
            trackersBlockedOnPage = uiState.currentPageTrackersBlocked,
            isDesktopSite = uiState.isDesktopSiteActive,
            autoReaderEnabled = currentSiteRule?.autoReader ?: false,
            isFavorite = uiState.isCurrentPageFavorite,
            isBookmarked = uiState.isCurrentPageBookmarked,
            isInReadingList = uiState.isCurrentPageInReadingList,
            isPinned = activeTab?.isPinned ?: false,
            cameraState = currentSiteRule?.camera ?: SitePermissionEntity.PERMISSION_ASK,
            microphoneState = currentSiteRule?.microphone ?: SitePermissionEntity.PERMISSION_ASK,
            locationState = currentSiteRule?.location ?: SitePermissionEntity.PERMISSION_ASK,
            onOpenPrivacyReport = viewModel::openPrivacyReport,
            onHideToolbar = viewModel::hideToolbarManually,
            onToggleDesktopSite = { enabled ->
                if (uiState.currentHost.isNotBlank()) {
                    viewModel.toggleDesktopSiteForHost(uiState.currentHost, enabled)
                } else {
                    viewModel.toggleDesktopSiteForActiveTab()
                }
            },
            onToggleAutoReader = { enabled ->
                viewModel.toggleAutoReaderForHost(uiState.currentHost, enabled)
            },
            onPrint = { viewModel.printCurrentPage(context) },
            onReportIssue = viewModel::openReportIssue,
            onOpenSecurityDetails = viewModel::openConnectionSecurity,
            onToggleFavorite = viewModel::toggleCurrentFavorite,
            onToggleBookmark = viewModel::toggleCurrentBookmark,
            onToggleReadingList = viewModel::toggleCurrentReadingList,
            onMoveToTabGroup = viewModel::openGroupsSheet,
            onTogglePinTab = {
                activeTab?.id?.let(viewModel::togglePinTab)
            },
            onUpdatePermission = { kind, state ->
                val host = uiState.currentHost
                if (host.isNotBlank()) {
                    when (kind) {
                        SitePermissionKind.CAMERA -> viewModel.setSitePermissionRule(host = host, camera = state)
                        SitePermissionKind.MICROPHONE -> viewModel.setSitePermissionRule(host = host, microphone = state)
                        SitePermissionKind.LOCATION -> viewModel.setSitePermissionRule(host = host, location = state)
                    }
                }
            },
            hiddenActionKeys = hiddenPageActionKeys,
            onToggleActionVisibility = { key ->
                val updated = if (key in hiddenPageActionKeys) {
                    hiddenPageActionKeys - key
                } else {
                    hiddenPageActionKeys + key
                }
                hiddenPageActionKeys = updated
                pageMenuPrefs.edit().putStringSet("hidden_actions", updated).apply()
            },
            onDismiss = viewModel::closePageMenuSheet,
        )

        AddBookmarkToDialog(
            visible = uiState.isAddBookmarkToOpen,
            onSelectFolder = viewModel::saveBookmarkToFolder,
            onDismiss = viewModel::closeAddBookmarkToDialog,
        )

        ConnectionSecurityDialog(
            visible = uiState.isConnectionSecurityOpen,
            info = uiState.connectionSecurityInfo,
            onDismiss = viewModel::closeConnectionSecurity,
        )

        ReportIssueDialog(
            visible = uiState.isReportIssueOpen,
            host = uiState.currentHost,
            onCopy = { note ->
                val report = viewModel.buildWebsiteIssueReport(note)
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText("Noiruse Issue Report", report))
                viewModel.closeReportIssue()
            },
            onShare = { note ->
                val report = viewModel.buildWebsiteIssueReport(note)
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Noiruse Issue Report")
                    putExtra(Intent.EXTRA_TEXT, report)
                }
                val chooser = Intent.createChooser(sendIntent, null).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { context.startActivity(chooser) }
                viewModel.closeReportIssue()
            },
            onDismiss = viewModel::closeReportIssue,
        )

        // Privacy Report sheet (real tracker stats + live protection toggles)
        AnimatedVisibility(
            visible = uiState.isPrivacyReportOpen,
            enter = NoiruseMotion.sheetEnter(reduceMotion),
            exit = NoiruseMotion.sheetExit(reduceMotion),
            modifier = Modifier.fillMaxSize(),
        ) {
            PrivacyReportSheet(
                totalBlocked = uiState.totalTrackersBlocked,
                privateSessionBlocked = uiState.privateSessionBlockedCount,
                isPrivateMode = uiState.isPrivateMode,
                topTrackers = uiState.topBlockedTrackers,
                protectedSites = uiState.recentProtectedSites,
                settings = uiState.privacySettings,
                onToggleContentBlocker = viewModel::setContentBlockerEnabled,
                onTogglePopupBlocker = viewModel::setPopupBlockerEnabled,
                onToggleTrackingProtection = viewModel::setTrackingProtectionEnabled,
                onToggleThirdPartyCookies = viewModel::setBlockThirdPartyCookies,
                onToggleFraudWarning = viewModel::setFraudWarningEnabled,
                onTogglePrivateLock = viewModel::setPrivateLockEnabled,
                onOpenSitePermissions = viewModel::openSitePermissions,
                onOpenClearData = viewModel::openClearDataSheet,
                onDismiss = viewModel::closePrivacyReport,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Site Permissions sheet (per-site camera, mic, location, popup, tracker rules)
        AnimatedVisibility(
            visible = uiState.isSitePermissionsOpen,
            enter = NoiruseMotion.sheetEnter(reduceMotion),
            exit = NoiruseMotion.sheetExit(reduceMotion),
            modifier = Modifier.fillMaxSize(),
        ) {
            SitePermissionsSheet(
                currentHost = uiState.currentHost,
                rules = uiState.sitePermissions,
                onUpdateRule = viewModel::setSitePermissionRule,
                onRemoveRule = viewModel::removeSitePermission,
                onDismiss = viewModel::closeSitePermissions,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Clear Browsing Data sheet
        AnimatedVisibility(
            visible = uiState.isClearDataOpen,
            enter = NoiruseMotion.sheetEnter(reduceMotion),
            exit = NoiruseMotion.sheetExit(reduceMotion),
            modifier = Modifier.fillMaxSize(),
        ) {
            ClearDataSheet(
                onClearSelected = viewModel::clearBrowsingData,
                onDismiss = viewModel::closeClearDataSheet,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // In-app site permission prompt (triggers OS runtime permission only on Allow)
        val pendingPrompt = uiState.pendingSitePermission
        AnimatedVisibility(
            visible = pendingPrompt != null,
            enter = NoiruseMotion.dialogEnter(reduceMotion),
            exit = NoiruseMotion.dialogExit(reduceMotion),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (pendingPrompt != null) {
                SitePermissionPromptDialog(
                    prompt = pendingPrompt,
                    onAllow = { rememberChoice ->
                        val required = viewModel.requiredAndroidPermissionsFor(pendingPrompt.kinds)
                        val missing = required.filter {
                            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
                        }
                        if (missing.isEmpty()) {
                            viewModel.resolvePendingPermission(
                                allow = true,
                                rememberForSite = rememberChoice,
                                androidPermissionsGranted = true,
                            )
                        } else {
                            pendingRememberChoice = rememberChoice
                            sitePermissionLauncher.launch(required)
                        }
                    },
                    onBlock = { rememberChoice ->
                        viewModel.resolvePendingPermission(
                            allow = false,
                            rememberForSite = rememberChoice,
                            androidPermissionsGranted = false,
                        )
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // Library sheet (Bookmarks, Reading List, History with search, Offline Pages)
        AnimatedVisibility(
            visible = uiState.isLibrarySheetOpen,
            enter = NoiruseMotion.sheetEnter(reduceMotion),
            exit = NoiruseMotion.sheetExit(reduceMotion),
            modifier = Modifier.fillMaxSize(),
        ) {
            LibrarySheet(
                activeTab = uiState.activeLibraryTab,
                bookmarks = uiState.bookmarksForActiveProfile,
                readingList = uiState.readingList,
                historyEntries = uiState.historyEntries,
                offlinePages = uiState.offlinePages,
                historySearchQuery = uiState.historySearchQuery,
                onSelectTab = viewModel::selectLibraryTab,
                onOpenUrl = viewModel::openUrlFromLibrary,
                onAddBookmark = viewModel::addBookmark,
                onToggleBookmarkFavorite = viewModel::toggleBookmarkFavorite,
                onDeleteBookmark = viewModel::deleteBookmark,
                onToggleReadingRead = viewModel::toggleReadingListRead,
                onDeleteReadingItem = viewModel::deleteReadingListItem,
                onHistorySearchChange = viewModel::updateHistorySearch,
                onDeleteHistoryEntry = viewModel::deleteHistoryEntry,
                onClearHistory = viewModel::clearHistory,
                onOpenOfflinePage = viewModel::openOfflinePage,
                onDeleteOfflinePage = viewModel::deleteOfflinePage,
                onClearOfflinePages = viewModel::clearOfflinePages,
                onDismiss = viewModel::closeLibrarySheet,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Long-press link / image preview sheet
        val previewTarget = uiState.linkPreview
        AnimatedVisibility(
            visible = previewTarget != null,
            enter = NoiruseMotion.sheetEnter(reduceMotion),
            exit = NoiruseMotion.sheetExit(reduceMotion),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (previewTarget != null) {
                LinkPreviewSheet(
                    target = previewTarget,
                    onOpen = { viewModel.openLinkPreview(previewTarget) },
                    onOpenNewTab = { viewModel.openLinkPreviewInNewTab(previewTarget) },
                    onCopy = { viewModel.copyLinkToClipboard(previewTarget.url) },
                    onAddToReadingList = {
                        viewModel.dismissLinkPreview()
                        viewModel.addLinkToReadingList(previewTarget.url)
                    },
                    onShare = {
                        viewModel.dismissLinkPreview()
                        ShareHelper.sharePage(context, previewTarget.url, null)
                    },
                    onDismiss = viewModel::dismissLinkPreview,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // Phase 5: Native Reader View
        AnimatedVisibility(
            visible = uiState.isReaderOpen,
            enter = NoiruseMotion.overlayEnter(reduceMotion),
            exit = NoiruseMotion.overlayExit(reduceMotion),
            modifier = Modifier.fillMaxSize(),
        ) {
            ReaderOverlay(
                article = uiState.readerArticle,
                isLoading = uiState.isReaderLoading,
                readerTheme = uiState.generalSettings.readerTheme,
                readerFont = uiState.generalSettings.readerFont,
                fontScale = uiState.generalSettings.readerFontScale,
                onSelectTheme = viewModel::setReaderTheme,
                onSelectFont = viewModel::setReaderFont,
                onAdjustScale = viewModel::adjustReaderFontScale,
                onListen = viewModel::listenToCurrentPage,
                onDismiss = viewModel::closeReaderMode,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Phase 5: Floating Listen (Text-to-Speech) mini player
        AnimatedVisibility(
            visible = uiState.speechState.isActive && !uiState.isTabGridOpen,
            enter = NoiruseMotion.floatingBarEnter(reduceMotion),
            exit = NoiruseMotion.floatingBarExit(reduceMotion),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 104.dp),
        ) {
            ListenMiniBar(
                speechState = uiState.speechState,
                onTogglePlayPause = viewModel::toggleSpeechPlayPause,
                onSelectRate = viewModel::setSpeechRate,
                onStop = viewModel::stopSpeech,
            )
        }

        // Phase 5: Floating Find in Page bar
        AnimatedVisibility(
            visible = uiState.isFindInPageOpen,
            enter = NoiruseMotion.floatingBarEnter(reduceMotion),
            exit = NoiruseMotion.floatingBarExit(reduceMotion),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 96.dp),
        ) {
            FindInPageBar(
                query = uiState.findQuery,
                activeMatch = uiState.findActiveMatch,
                totalMatches = uiState.findTotalMatches,
                onQueryChange = viewModel::updateFindQuery,
                onNext = { viewModel.findNextMatch(forward = true) },
                onPrevious = { viewModel.findNextMatch(forward = false) },
                onClose = viewModel::closeFindInPage,
            )
        }

        // Phase 5: Translate sheet
        AnimatedVisibility(
            visible = uiState.isTranslateSheetOpen,
            enter = NoiruseMotion.sheetEnter(reduceMotion),
            exit = NoiruseMotion.sheetExit(reduceMotion),
            modifier = Modifier.fillMaxSize(),
        ) {
            TranslateSheet(
                onSelectLanguage = viewModel::translateCurrentPage,
                onDismiss = viewModel::closeTranslateSheet,
                onTranslateOnDevice = viewModel::translateWithMlKit,
                isTranslating = uiState.isTranslatingOnDevice,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Phase 5: Downloads sheet
        AnimatedVisibility(
            visible = uiState.isDownloadsSheetOpen,
            enter = NoiruseMotion.sheetEnter(reduceMotion),
            exit = NoiruseMotion.sheetExit(reduceMotion),
            modifier = Modifier.fillMaxSize(),
        ) {
            DownloadsSheet(
                downloads = uiState.downloads,
                onRefresh = viewModel::refreshDownloadStatuses,
                onDelete = viewModel::deleteDownloadRecord,
                onClearAll = viewModel::clearDownloadRecords,
                onDismiss = viewModel::closeDownloadsSheet,
                progressBytes = uiState.downloadProgressBytes,
                liveProgressMap = uiState.downloadLiveProgress,
                onPause = viewModel::pauseDownload,
                onResume = viewModel::resumeDownload,
                onCancel = viewModel::cancelDownload,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Phase 5: Profiles sheet
        AnimatedVisibility(
            visible = uiState.isProfilesSheetOpen,
            enter = NoiruseMotion.sheetEnter(reduceMotion),
            exit = NoiruseMotion.sheetExit(reduceMotion),
            modifier = Modifier.fillMaxSize(),
        ) {
            ProfilesSheet(
                profiles = uiState.profiles,
                activeProfileId = uiState.activeProfileId,
                onSwitchProfile = viewModel::switchProfile,
                onCreateProfile = viewModel::createProfile,
                onDeleteProfile = viewModel::deleteProfile,
                onDismiss = viewModel::closeProfilesSheet,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Phase 5: Autofill & Passkeys sheet
        AnimatedVisibility(
            visible = uiState.isAutofillSheetOpen,
            enter = NoiruseMotion.sheetEnter(reduceMotion),
            exit = NoiruseMotion.sheetExit(reduceMotion),
            modifier = Modifier.fillMaxSize(),
        ) {
            AutofillVaultSheet(
                logins = uiState.savedLoginsForActiveProfile,
                currentHost = uiState.currentHost,
                isCurrentPageHttps = UrlResolver.isSecure(activeTab?.url.orEmpty()),
                onSaveLogin = viewModel::saveAutofillLogin,
                onFillLogin = viewModel::autofillLoginOnActivePage,
                onDeleteLogin = viewModel::deleteAutofillLogin,
                onDismiss = viewModel::closeAutofillSheet,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Phase 5: Unified Settings sheet
        AnimatedVisibility(
            visible = uiState.isSettingsSheetOpen,
            enter = NoiruseMotion.sheetEnter(reduceMotion),
            exit = NoiruseMotion.sheetExit(reduceMotion),
            modifier = Modifier.fillMaxSize(),
        ) {
            SettingsSheet(
                settings = uiState.generalSettings,
                effectiveSearchEngine = uiState.effectiveSearchEngine,
                activeProfileName = uiState.activeProfile?.name ?: "Personal",
                themeMode = uiState.themeMode,
                onSelectSearchEngine = viewModel::setSearchEngine,
                onSelectThemeMode = viewModel::setThemeMode,
                onSetDefaultTextZoom = viewModel::setDefaultTextZoom,
                onToggleDesktopDefault = viewModel::setDesktopSiteDefault,
                onToggleJavaScript = viewModel::setJavaScriptEnabled,
                onToggleExternalApps = viewModel::setOpenExternalAppsEnabled,
                onOpenProfiles = viewModel::openProfilesSheet,
                onOpenAutofill = viewModel::openAutofillSheet,
                onOpenDownloads = viewModel::openDownloadsSheet,
                onOpenPrivacyReport = viewModel::openPrivacyReport,
                onOpenSitePermissions = viewModel::openSitePermissions,
                onOpenClearData = viewModel::openClearDataSheet,
                onDismiss = viewModel::closeSettingsSheet,
                onSetLiquidGlassIntensity = viewModel::setLiquidGlassIntensity,
                onToggleReduceTransparency = viewModel::setReduceTransparency,
                onToggleIncreaseContrast = viewModel::setIncreaseContrast,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Undo banner shown briefly after closing a non-blank tab
        UndoTabClosedBanner(
            closedTab = uiState.recentlyClosed,
            onUndo = viewModel::undoCloseTab,
            onDismiss = viewModel::dismissUndoBanner,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = if (uiState.isTabGridOpen) 80.dp else 128.dp,
                ),
        )

        // Status confirmation toast pill
        StatusToastBanner(
            message = uiState.statusToast,
            onDismiss = viewModel::dismissToast,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = if (uiState.isTabGridOpen) 80.dp else 132.dp,
                ),
        )
        // HTML5 Fullscreen video overlay (YouTube, etc.) rendered above all browser chrome
        val customFullscreenView = fullscreenView
        if (customFullscreenView != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .testTag("fullscreen_video_overlay"),
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            setBackgroundColor(android.graphics.Color.BLACK)
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                        }
                    },
                    update = { container ->
                        if (customFullscreenView.parent !== container) {
                            (customFullscreenView.parent as? ViewGroup)?.removeView(customFullscreenView)
                            container.removeAllViews()
                            container.addView(
                                customFullscreenView,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                ),
                            )
                        }
                    },
                    onRelease = { container ->
                        container.removeAllViews()
                    },
                )
            }
        }
    }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun ActiveWebViewHost(
    tab: TabEntity,
    webViewVersion: Int,
    viewModel: BrowserViewModel,
    modifier: Modifier = Modifier,
) {
    val glass = NoiruseThemeTokens.glass
    val containerBg = if (glass.isDark) WebViewManager.DARK_WEBVIEW_BG else WebViewManager.LIGHT_WEBVIEW_BG
    var currentWebView by remember(tab.id, webViewVersion) { mutableStateOf<WebView?>(null) }

    LaunchedEffect(tab.id, webViewVersion) {
        currentWebView = viewModel.getOrRestoreWebView(tab)
    }

    val webView = currentWebView
    if (webView == null) {
        Box(
            modifier = modifier.background(Color(containerBg)),
            contentAlignment = Alignment.Center,
        ) {
            com.example.ui.components.NoiruseGlassCircularLoader(
                size = 28.dp,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    } else {
        AndroidView(
            modifier = modifier.background(Color(containerBg)),
            factory = { ctx ->
                FrameLayout(ctx).apply {
                    setBackgroundColor(containerBg)
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            },
            update = { container ->
                container.setBackgroundColor(containerBg)
                viewModel.webViewManager.attachToContainer(container, webView)
            },
            onRelease = { container ->
                container.removeAllViews()
            },
        )
    }
}
