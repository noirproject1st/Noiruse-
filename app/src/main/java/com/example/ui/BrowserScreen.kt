package com.example.ui

import android.app.Activity
import android.content.pm.PackageManager
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.browser.BrowserViewModel
import com.example.data.TabEntity
import com.example.ui.components.AutofillVaultSheet
import com.example.ui.components.ClearDataSheet
import com.example.ui.components.DownloadsSheet
import com.example.ui.components.EdgeSwipeBackForwardOverlay
import com.example.ui.components.FindInPageBar
import com.example.ui.components.FloatingBottomBar
import com.example.ui.components.LibrarySheet
import com.example.ui.components.LinkPreviewSheet
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.ListenMiniBar
import com.example.ui.components.PageActionsSheet
import com.example.ui.components.PrivacyReportSheet
import com.example.ui.components.PrivateLockOverlay
import com.example.ui.components.ProfilesSheet
import com.example.ui.components.ReaderOverlay
import com.example.ui.components.RecentlyClosedSheet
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
import com.example.ui.theme.NoiruseThemeTokens
import com.example.util.AutofillSystemHelper
import com.example.util.DownloadHelper
import com.example.util.PrivateLockHelper
import com.example.util.ShareHelper
import com.example.util.UrlResolver
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun BrowserScreen(
    viewModel: BrowserViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val glass = NoiruseThemeTokens.glass
    val activeTab = uiState.activeTab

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
    val anyOverlayOpen = isPrivateLocked ||
        uiState.isTabGridOpen ||
        uiState.isAddressEditing ||
        uiState.isGroupsSheetOpen ||
        uiState.isRecentlyClosedSheetOpen ||
        uiState.isLibrarySheetOpen ||
        uiState.isPageActionsOpen ||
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

    // Handle system Back cleanly in priority order
    val hasBackAction = anyOverlayOpen || uiState.canGoBack

    BackHandler(enabled = hasBackAction) {
        when {
            uiState.pendingSitePermission != null -> viewModel.resolvePendingPermission(
                allow = false,
                rememberForSite = false,
            )
            uiState.linkPreview != null -> viewModel.dismissLinkPreview()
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
            uiState.isPageActionsOpen -> viewModel.closePageActions()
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val error = uiState.pageError
        when {
            uiState.isRestoring -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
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
                PullToRefreshWebContainer(
                    tabId = activeTab.id,
                    isRefreshing = uiState.isRefreshing,
                    isAtTop = { viewModel.webViewManager.isAtTop(activeTab.id) },
                    enabled = !anyOverlayOpen,
                    onRefresh = viewModel::pullToRefresh,
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding(),
                ) {
                    ActiveWebViewHost(
                        tab = activeTab,
                        webViewVersion = uiState.webViewVersion,
                        viewModel = viewModel,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                // Safari-style left/right edge swipe navigation
                if (!anyOverlayOpen) {
                    EdgeSwipeBackForwardOverlay(
                        canGoBack = uiState.canGoBack,
                        canGoForward = uiState.canGoForward,
                        onBack = viewModel::goBack,
                        onForward = viewModel::goForward,
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding(),
                    )
                }
            }
        }

        // Top floating status pill (offline alert / slow page notice)
        if (!uiState.isTabGridOpen && !isPrivateLocked) {
            TopStatusPill(
                isOnline = uiState.isOnline,
                isSlowPage = uiState.isSlowPage,
                onDismissSlowPage = viewModel::dismissSlowPageBanner,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }

        // Soft scrim when editing address bar so tapping outside cancels cleanly
        AnimatedVisibility(
            visible = uiState.isAddressEditing && !uiState.isTabGridOpen && !isPrivateLocked,
            enter = fadeIn(),
            exit = fadeOut(),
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

        // Floating Safari-style liquid glass bottom bar
        if (!uiState.isTabGridOpen && !uiState.isRestoring && !isPrivateLocked) {
            FloatingBottomBar(
                uiState = uiState,
                onAddressBarTap = viewModel::startAddressEditing,
                onAddressInputChange = viewModel::updateAddressInput,
                onSubmitAddress = viewModel::submitAddress,
                onCancelEditing = viewModel::cancelAddressEditing,
                onExpandCompactBar = viewModel::expandCompactBar,
                onBack = viewModel::goBack,
                onForward = viewModel::goForward,
                onReloadOrStop = viewModel::reloadOrStop,
                onShare = {
                    val tab = uiState.activeTab ?: return@FloatingBottomBar
                    if (!tab.isBlank && !UrlResolver.isOfflineFile(tab.url)) {
                        ShareHelper.sharePage(context, tab.url, tab.title)
                    }
                },
                onNewTab = { viewModel.createNewTab(openAddressEditor = true) },
                onOpenTabs = viewModel::openTabGrid,
                onSwitchTab = viewModel::switchAdjacentTab,
                onOpenLibrary = { viewModel.openLibrarySheet() },
                onOpenPageActions = viewModel::openPageActions,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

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
            onNewTab = { viewModel.createNewTab(openAddressEditor = true) },
            onCloseAll = viewModel::closeAllTabs,
            onDone = viewModel::closeTabGrid,
            isPrivateMode = uiState.isPrivateMode,
            privateLockEnabled = uiState.privacySettings.privateLockEnabled,
            onTogglePrivateMode = viewModel::setPrivateMode,
            onLockPrivateNow = viewModel::lockPrivateModeNow,
        )

        // Tab Groups sheet
        AnimatedVisibility(
            visible = uiState.isGroupsSheetOpen,
            enter = fadeIn(),
            exit = fadeOut(),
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
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Recently Closed tabs sheet
        AnimatedVisibility(
            visible = uiState.isRecentlyClosedSheetOpen,
            enter = fadeIn(),
            exit = fadeOut(),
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
            enter = fadeIn(),
            exit = fadeOut(),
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

        // Page Actions sheet (bookmark, favorite, reading list, save offline, share, library)
        AnimatedVisibility(
            visible = uiState.isPageActionsOpen && activeTab != null && !activeTab.isBlank,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (activeTab != null && !activeTab.isBlank) {
                PageActionsSheet(
                    url = activeTab.url,
                    title = activeTab.title,
                    isBookmarked = uiState.isCurrentPageBookmarked,
                    isFavorite = uiState.isCurrentPageFavorite,
                    isInReadingList = uiState.isCurrentPageInReadingList,
                    isSavedOffline = uiState.isCurrentPageSavedOffline,
                    isPrivateMode = uiState.isPrivateMode,
                    isDesktopSite = uiState.isDesktopSiteActive,
                    textZoomPercent = uiState.generalSettings.textZoomPercent,
                    onToggleBookmark = viewModel::toggleCurrentBookmark,
                    onToggleFavorite = viewModel::toggleCurrentFavorite,
                    onToggleReadingList = viewModel::toggleCurrentReadingList,
                    onSaveOffline = viewModel::saveCurrentPageOffline,
                    onShare = {
                        if (!UrlResolver.isOfflineFile(activeTab.url)) {
                            ShareHelper.sharePage(context, activeTab.url, activeTab.title)
                        }
                    },
                    onOpenLibrary = { viewModel.openLibrarySheet() },
                    onOpenPrivacyReport = viewModel::openPrivacyReport,
                    onOpenSitePermissions = viewModel::openSitePermissions,
                    onOpenClearData = viewModel::openClearDataSheet,
                    onTogglePrivateMode = { viewModel.setPrivateMode(!uiState.isPrivateMode) },
                    onOpenReader = viewModel::openReaderMode,
                    onListenToPage = viewModel::listenToCurrentPage,
                    onOpenTranslate = viewModel::openTranslateSheet,
                    onOpenFindInPage = viewModel::openFindInPage,
                    onAdjustTextZoom = viewModel::adjustTextZoom,
                    onResetTextZoom = viewModel::resetTextZoom,
                    onToggleDesktopSite = viewModel::toggleDesktopSiteForActiveTab,
                    onAddToHomeScreen = viewModel::pinCurrentPageToHomeScreen,
                    onOpenDownloads = viewModel::openDownloadsSheet,
                    onOpenAutofill = viewModel::openAutofillSheet,
                    onOpenSettings = viewModel::openSettingsSheet,
                    onDismiss = viewModel::closePageActions,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // Privacy Report sheet (real tracker stats + live protection toggles)
        AnimatedVisibility(
            visible = uiState.isPrivacyReportOpen,
            enter = fadeIn(),
            exit = fadeOut(),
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
            enter = fadeIn(),
            exit = fadeOut(),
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
            enter = fadeIn(),
            exit = fadeOut(),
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
            enter = fadeIn(),
            exit = fadeOut(),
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
            enter = fadeIn(),
            exit = fadeOut(),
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
            enter = fadeIn(),
            exit = fadeOut(),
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
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            ReaderOverlay(
                article = uiState.readerArticle,
                isLoading = uiState.isReaderLoading,
                fontFamily = uiState.generalSettings.readerFontFamily,
                readerTheme = uiState.generalSettings.readerTheme,
                fontSizeSp = uiState.generalSettings.readerFontSizeSp,
                onSelectFont = viewModel::setReaderFont,
                onSelectTheme = viewModel::setReaderTheme,
                onAdjustFontSize = viewModel::adjustReaderFontSize,
                onListen = viewModel::listenToCurrentPage,
                onTranslate = viewModel::openTranslateSheet,
                onDismiss = viewModel::closeReaderMode,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Phase 5: Floating Listen (Text-to-Speech) mini player
        AnimatedVisibility(
            visible = uiState.speechState.isActive && !uiState.isTabGridOpen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 104.dp),
        ) {
            ListenMiniBar(
                state = uiState.speechState,
                onTogglePauseResume = viewModel::toggleSpeechPauseResume,
                onCycleRate = viewModel::cycleSpeechRate,
                onStop = viewModel::stopSpeech,
            )
        }

        // Phase 5: Floating Find in Page bar
        AnimatedVisibility(
            visible = uiState.isFindInPageOpen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 96.dp),
        ) {
            FindInPageBar(
                query = uiState.findQuery,
                activeIndex = uiState.findActiveIndex,
                totalMatches = uiState.findTotalMatches,
                onQueryChange = viewModel::updateFindQuery,
                onFindPrev = { viewModel.findNextMatch(forward = false) },
                onFindNext = { viewModel.findNextMatch(forward = true) },
                onClose = viewModel::closeFindInPage,
            )
        }

        // Phase 5: Translate sheet
        AnimatedVisibility(
            visible = uiState.isTranslateSheetOpen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            TranslateSheet(
                onSelectLanguage = viewModel::translateCurrentPage,
                onDismiss = viewModel::closeTranslateSheet,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Phase 5: Downloads sheet
        AnimatedVisibility(
            visible = uiState.isDownloadsSheetOpen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            DownloadsSheet(
                downloads = uiState.downloads,
                onOpenDownload = viewModel::openDownloadItem,
                onDeleteRecord = viewModel::deleteDownloadRecord,
                onClearRecords = viewModel::clearDownloadRecords,
                onRefreshStatuses = viewModel::refreshDownloadStatuses,
                onOpenSystemDownloads = { DownloadHelper.openDownloadsApp(context) },
                onDismiss = viewModel::closeDownloadsSheet,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Phase 5: Profiles sheet
        AnimatedVisibility(
            visible = uiState.isProfilesSheetOpen,
            enter = fadeIn(),
            exit = fadeOut(),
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
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            AutofillVaultSheet(
                currentHost = uiState.currentHost,
                logins = uiState.savedLogins,
                passkeyStatus = uiState.passkeyStatus,
                onOpenSystemSettings = { AutofillSystemHelper.openSystemAutofillSettings(context) },
                onSaveLogin = viewModel::saveAutofillLogin,
                onFillLogin = viewModel::autofillLoginOnActivePage,
                onCopyPassword = viewModel::copyDecryptedPassword,
                onDeleteLogin = viewModel::deleteAutofillLogin,
                onDismiss = viewModel::closeAutofillSheet,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Phase 5: Unified Settings sheet
        AnimatedVisibility(
            visible = uiState.isSettingsSheetOpen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            SettingsSheet(
                generalSettings = uiState.generalSettings,
                themeMode = uiState.themeMode,
                activeProfileName = uiState.activeProfile?.name ?: "Personal",
                privateLockEnabled = uiState.privacySettings.privateLockEnabled,
                onSelectSearchEngine = viewModel::setSearchEngine,
                onAdjustTextZoom = viewModel::adjustTextZoom,
                onResetTextZoom = viewModel::resetTextZoom,
                onToggleDesktopDefault = viewModel::setDesktopSiteDefault,
                onSelectThemeMode = viewModel::setThemeMode,
                onTogglePrivateLock = viewModel::setPrivateLockEnabled,
                onOpenCustomizeStart = viewModel::openCustomizeStart,
                onOpenProfiles = viewModel::openProfilesSheet,
                onOpenDownloads = viewModel::openDownloadsSheet,
                onOpenAutofill = viewModel::openAutofillSheet,
                onOpenPrivacyReport = viewModel::openPrivacyReport,
                onOpenSitePermissions = viewModel::openSitePermissions,
                onOpenClearData = viewModel::openClearDataSheet,
                onDismiss = viewModel::closeSettingsSheet,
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
    }
}

@Composable
private fun PullToRefreshWebContainer(
    tabId: String,
    isRefreshing: Boolean,
    isAtTop: () -> Boolean,
    enabled: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val triggerPx = with(density) { 80.dp.toPx() }
    val maxPullPx = with(density) { 124.dp.toPx() }
    val edgeGuardPx = with(density) { 26.dp.toPx() }

    val pullOffset = remember { Animatable(0f) }
    var armed by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.pointerInput(tabId, enabled, isRefreshing) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                // Skip pulls starting in the left/right edge swipe zones
                if (down.position.x < edgeGuardPx || down.position.x > size.width - edgeGuardPx) {
                    return@awaitEachGesture
                }
                if (isRefreshing || !isAtTop()) {
                    return@awaitEachGesture
                }

                val startX = down.position.x
                val startY = down.position.y
                var isPulling = false
                var currentPull = 0f

                while (true) {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break

                    val dx = change.position.x - startX
                    val dy = change.position.y - startY

                    if (!isPulling) {
                        if (dy < -12f || abs(dx) > 18f) {
                            break
                        }
                        if (dy > 16f && abs(dy) > abs(dx) * 1.4f && isAtTop()) {
                            isPulling = true
                        }
                    }

                    if (isPulling) {
                        currentPull = ((dy - 16f) * 0.48f).coerceIn(0f, maxPullPx)
                        if (currentPull > 0f) {
                            change.consume()
                        }
                        val nowArmed = currentPull >= triggerPx
                        if (nowArmed && !armed) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        armed = nowArmed
                        scope.launch { pullOffset.snapTo(currentPull) }
                    }
                }

                val shouldRefresh = isPulling && currentPull >= triggerPx
                armed = false
                scope.launch {
                    pullOffset.animateTo(
                        0f,
                        spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
                    )
                }
                if (shouldRefresh) {
                    onRefresh()
                }
            }
        },
    ) {
        content()

        val showIndicator = isRefreshing || pullOffset.value > 6f
        if (showIndicator) {
            val progress = if (isRefreshing) 1f else (pullOffset.value / triggerPx).coerceIn(0f, 1f)
            val indicatorOffsetY = if (isRefreshing) {
                with(density) { 18.dp.roundToPx() }
            } else {
                (pullOffset.value * 0.65f).roundToInt() - with(density) { 12.dp.roundToPx() }
            }
            LiquidGlassSurface(
                shape = CircleShape,
                strong = true,
                elevation = 12.dp,
                borderHighlightColor = if (armed || isRefreshing) MaterialTheme.colorScheme.primary else null,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset { IntOffset(0, indicatorOffsetY.coerceAtLeast(12)) }
                    .size(44.dp)
                    .graphicsLayer {
                        alpha = progress.coerceIn(0.2f, 1f)
                        scaleX = 0.72f + 0.28f * progress
                        scaleY = 0.72f + 0.28f * progress
                    }
                    .testTag("pull_to_refresh_indicator"),
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.5.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.pull_to_refresh),
                            tint = if (armed) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer { rotationZ = progress * 240f },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveWebViewHost(
    tab: TabEntity,
    webViewVersion: Int,
    viewModel: BrowserViewModel,
    modifier: Modifier = Modifier,
) {
    var currentWebView by remember(tab.id, webViewVersion) { mutableStateOf<WebView?>(null) }

    LaunchedEffect(tab.id, webViewVersion) {
        currentWebView = viewModel.getOrRestoreWebView(tab)
    }

    val webView = currentWebView
    if (webView == null) {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
    } else {
        AndroidView(
            modifier = modifier,
            factory = { ctx ->
                FrameLayout(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            },
            update = { container ->
                viewModel.webViewManager.attachToContainer(container, webView)
            },
            onRelease = { container ->
                container.removeAllViews()
            },
        )
    }
}
