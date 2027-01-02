package com.example.browser

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.WebView
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.AppearancePreferences
import com.example.data.BrowserPreferences
import com.example.data.BrowserProfileEntity
import com.example.data.DownloadEntity
import com.example.data.HiddenElementDao
import com.example.data.HiddenElementEntity
import com.example.data.LibraryRepository
import com.example.data.OfflinePageEntity
import com.example.data.Phase5Repository
import com.example.data.PrivacyPreferences
import com.example.data.PrivacyRepository
import com.example.data.PrivacySettings
import com.example.data.ReaderFont
import com.example.data.ReaderTheme
import com.example.data.RecentlyClosedTabEntity
import com.example.data.SavedLoginEntity
import com.example.data.SearchEngine
import com.example.data.SessionRepository
import com.example.data.SitePermissionEntity
import com.example.data.StartWallpaper
import com.example.data.TabEntity
import com.example.data.TabGroupEntity
import com.example.data.ThemeMode
import com.example.util.AutofillSystemHelper
import com.example.util.ConnectivityMonitor
import com.example.util.CustomTabHelper
import com.example.util.DownloadHelper
import com.example.util.HomeShortcutHelper
import com.example.util.MlKitTranslateHelper
import com.example.util.PageSpeechHelper
import com.example.util.PrivateLockHelper
import com.example.util.SegmentedDownloadEngine
import com.example.util.SegmentedDownloadService
import com.example.util.TranslateHelper
import com.example.util.UrlResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class BrowserViewModel(
    private val appContext: Context,
    private val sessionRepository: SessionRepository,
    private val libraryRepository: LibraryRepository,
    private val privacyRepository: PrivacyRepository,
    private val privacyPreferences: PrivacyPreferences,
    private val connectivityMonitor: ConnectivityMonitor,
    private val appearancePreferences: AppearancePreferences,
    private val phase5Repository: Phase5Repository? = null,
    private val browserPreferences: BrowserPreferences = BrowserPreferences(appContext),
    private val hiddenElementDao: HiddenElementDao? = null,
) : ViewModel() {

    private val speechHelper = PageSpeechHelper(appContext)
    private var loginObserveJob: Job? = null

    private val _uiState = MutableStateFlow(BrowserUiState(isOnline = connectivityMonitor.isOnline.value))
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    private val _fullscreenVideoView = MutableStateFlow<android.view.View?>(null)
    val fullscreenVideoView: StateFlow<android.view.View?> = _fullscreenVideoView.asStateFlow()

    private val tabErrors = mutableMapOf<String, WebErrorState>()
    private val tabLoading = mutableMapOf<String, Boolean>()
    private val tabProgress = mutableMapOf<String, Float>()
    private val tabCanGoBack = mutableMapOf<String, Boolean>()
    private val tabCanGoForward = mutableMapOf<String, Boolean>()
    private val tabPageColors = mutableMapOf<String, Int>()
    private val tabBottomPageColors = mutableMapOf<String, Int>()
    private val tabPageTrackers = mutableMapOf<String, Int>()
    private val hiddenUndoStack = mutableMapOf<String, ArrayDeque<String>>()
    private val activeDownloadJobs = mutableMapOf<String, Job>()
    private val autoReaderTriggeredForUrl = mutableSetOf<String>()
    private var slowPageJob: Job? = null
    private var undoClearJob: Job? = null
    private var toastClearJob: Job? = null
    private var historySearchJob: Job? = null
    private var restoredInitial = false
    private var privateSessionUnlocked = false
    private var pendingExternalLaunchUrl: String? = null

    private sealed interface ActivePermissionHandle {
        data class Media(val request: PermissionRequest) : ActivePermissionHandle
        data class Geo(val origin: String, val callback: GeolocationPermissions.Callback) : ActivePermissionHandle
    }

    private val pendingPermissionHandles = mutableMapOf<String, ActivePermissionHandle>()
    private val pendingPermissionQueue = ArrayDeque<PendingSitePermissionRequest>()

    val webViewManager: WebViewManager = WebViewManager(
        appContext = appContext,
        callbacks = object : WebViewCallbacks {
            override fun onPageStarted(tabId: String, url: String) {
                tabErrors.remove(tabId)
                tabLoading[tabId] = true
                tabProgress[tabId] = 0.08f
                tabPageTrackers[tabId] = 0
                val host = PrivacyRepository.normalizeHost(url)
                val siteRule = _uiState.value.sitePermissions.firstOrNull { it.host == host }
                if (siteRule != null && siteRule.desktopSite != webViewManager.isDesktopMode(tabId)) {
                    webViewManager.setDesktopMode(tabId, siteRule.desktopSite)
                }
                val isGoogleAuth = CustomTabHelper.isGoogleSignInUrl(url)
                updateTabMetaLocalAndDb(tabId, url, title = null)
                if (tabId == _uiState.value.currentActiveTabId) {
                    _uiState.update {
                        it.copy(
                            isLoading = true,
                            loadProgress = 0.08f,
                            isSlowPage = false,
                            pageError = null,
                            isBarCompact = false,
                            currentPageTrackersBlocked = 0,
                            showGoogleSignInBanner = isGoogleAuth,
                            isHideModeActive = false,
                        )
                    }
                    restartSlowPageWatchdog(tabId)
                }
            }

            override fun onPageFinished(
                tabId: String,
                url: String,
                title: String,
                canGoBack: Boolean,
                canGoForward: Boolean,
            ) {
                tabLoading[tabId] = false
                tabProgress[tabId] = 1f
                tabCanGoBack[tabId] = canGoBack
                tabCanGoForward[tabId] = canGoForward
                val cleanTitle = title.ifBlank { UrlResolver.displayHost(url) }
                val isPrivate = isPrivateTabId(tabId)
                if (isPrivate) {
                    updatePrivateTabLocal(tabId) { it.copy(url = url, title = cleanTitle) }
                } else {
                    val bundle = webViewManager.saveState(tabId)
                    viewModelScope.launch {
                        val saved = if (bundle != null) {
                            sessionRepository.saveWebState(tabId, bundle)
                        } else {
                            false
                        }
                        sessionRepository.updatePageMeta(
                            tabId = tabId,
                            url = url,
                            title = cleanTitle,
                            hasHistoryState = saved || bundle != null,
                        )
                        if (!UrlResolver.isOfflineFile(url)) {
                            libraryRepository.recordVisit(url = url, title = cleanTitle)
                        }
                        captureThumbnailAsync(tabId)
                    }
                }
                val pageHost = PrivacyRepository.normalizeHost(url)
                if (pageHost.isNotBlank()) {
                    applySavedHiddenElementsForHost(tabId, pageHost)
                    val siteRule = _uiState.value.sitePermissions.firstOrNull { it.host == pageHost }
                    if (siteRule?.autoReader == true && tabId == _uiState.value.currentActiveTabId && autoReaderTriggeredForUrl.add(url)) {
                        openReaderMode()
                    }
                }
                if (tabId == _uiState.value.currentActiveTabId) {
                    slowPageJob?.cancel()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            loadProgress = 1f,
                            isSlowPage = false,
                            canGoBack = canGoBack,
                            canGoForward = canGoForward,
                            isDesktopSiteActive = webViewManager.isDesktopMode(tabId),
                            showGoogleSignInBanner = CustomTabHelper.isGoogleSignInUrl(url),
                        )
                    }
                }
            }

            override fun onProgressChanged(tabId: String, progress: Int) {
                val fraction = (progress / 100f).coerceIn(0f, 1f)
                tabProgress[tabId] = fraction
                if (tabId == _uiState.value.currentActiveTabId) {
                    val done = progress >= 100
                    if (done) slowPageJob?.cancel()
                    _uiState.update {
                        it.copy(
                            loadProgress = fraction,
                            isLoading = if (done) false else it.isLoading,
                            isSlowPage = if (done) false else it.isSlowPage,
                        )
                    }
                }
            }

            override fun onTitleChanged(tabId: String, title: String) {
                if (isPrivateTabId(tabId)) {
                    updatePrivateTabLocal(tabId) { current ->
                        if (current.url.isBlank() || title == current.title) current else current.copy(title = title)
                    }
                    return
                }
                val currentTab = _uiState.value.tabs.firstOrNull { it.id == tabId } ?: return
                if (currentTab.url.isBlank() || title == currentTab.title) return
                viewModelScope.launch {
                    sessionRepository.updatePageMeta(
                        tabId = tabId,
                        url = currentTab.url,
                        title = title,
                        hasHistoryState = currentTab.hasHistoryState,
                    )
                }
            }

            override fun onHistoryUpdated(
                tabId: String,
                url: String?,
                canGoBack: Boolean,
                canGoForward: Boolean,
            ) {
                tabCanGoBack[tabId] = canGoBack
                tabCanGoForward[tabId] = canGoForward
                if (!url.isNullOrBlank() && url != TabEntity.ABOUT_BLANK) {
                    val existing = findAnyTab(tabId)
                    if (existing != null && existing.url != url) {
                        updateTabMetaLocalAndDb(tabId, url, title = null)
                    }
                }
                if (tabId == _uiState.value.currentActiveTabId) {
                    _uiState.update {
                        it.copy(canGoBack = canGoBack, canGoForward = canGoForward)
                    }
                }
            }

            override fun onScrollChanged(tabId: String, scrollY: Int, deltaY: Int) {
                if (tabId != _uiState.value.currentActiveTabId) return
                if (_uiState.value.isAddressEditing || _uiState.value.isTabGridOpen) return
                val shouldCompact = when {
                    scrollY <= 12 -> false
                    deltaY > 0 -> true
                    deltaY < 0 -> false
                    else -> _uiState.value.isBarCompact
                }
                val scrollChanged = kotlin.math.abs(scrollY - _uiState.value.activePageScrollY) >= 12 || scrollY == 0
                if (shouldCompact != _uiState.value.isBarCompact || scrollChanged) {
                    _uiState.update {
                        it.copy(
                            isBarCompact = shouldCompact,
                            activePageScrollY = scrollY.coerceAtLeast(0),
                        )
                    }
                }
            }

            override fun onPageError(tabId: String, error: WebErrorState) {
                tabErrors[tabId] = error
                tabLoading[tabId] = false
                if (tabId == _uiState.value.currentActiveTabId) {
                    slowPageJob?.cancel()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isSlowPage = false,
                            pageError = error,
                            isBarCompact = false,
                        )
                    }
                }
            }

            override fun onWebViewRecreatedOrDestroyed(tabId: String) {
                if (tabId == _uiState.value.currentActiveTabId) {
                    _uiState.update { it.copy(webViewVersion = it.webViewVersion + 1) }
                }
            }

            override fun onLongPressPreview(tabId: String, target: LinkPreviewTarget) {
                if (tabId == _uiState.value.currentActiveTabId && !_uiState.value.isTabGridOpen) {
                    _uiState.update { it.copy(linkPreview = target) }
                }
            }

            override fun onTrackerBlocked(
                tabId: String,
                isPrivate: Boolean,
                pageHost: String,
                trackerHost: String,
                category: String,
            ) {
                val nextPageCount = (tabPageTrackers[tabId] ?: 0) + 1
                tabPageTrackers[tabId] = nextPageCount
                if (tabId == _uiState.value.currentActiveTabId) {
                    _uiState.update { it.copy(currentPageTrackersBlocked = nextPageCount) }
                }
                if (isPrivate) {
                    // Never write private browsing tracker logs to disk.
                    _uiState.update { it.copy(privateSessionBlockedCount = it.privateSessionBlockedCount + 1) }
                } else {
                    viewModelScope.launch {
                        privacyRepository.recordBlockedTracker(
                            pageHost = pageHost,
                            trackerHost = trackerHost,
                            category = category,
                        )
                    }
                }
            }

            override fun onPopupBlocked(tabId: String, url: String) {
                if (tabId == _uiState.value.currentActiveTabId) {
                    showToast(appContext.getString(R.string.toast_popup_blocked))
                }
            }

            override fun onOpenPopupTab(isPrivate: Boolean, url: String) {
                createNewTab(
                    openAddressEditor = false,
                    initialUrl = url,
                    inPrivateMode = isPrivate,
                )
            }

            override fun onPermissionRequest(
                tabId: String,
                isPrivate: Boolean,
                request: PermissionRequest,
            ) {
                handleIncomingMediaPermission(isPrivate, request)
            }

            override fun onGeolocationPermissionRequest(
                tabId: String,
                isPrivate: Boolean,
                origin: String,
                callback: GeolocationPermissions.Callback,
            ) {
                handleIncomingGeolocationPermission(isPrivate, origin, callback)
            }

            override fun onDownloadRequested(
                tabId: String,
                isPrivate: Boolean,
                url: String,
                userAgent: String?,
                contentDisposition: String?,
                mimeType: String?,
                referer: String?,
            ) {
                handleDownloadRequest(isPrivate, url, userAgent, contentDisposition, mimeType, referer)
            }

            override fun onBlobOrDataDownload(
                tabId: String,
                isPrivate: Boolean,
                dataUrl: String,
                suggestedName: String,
                mimeType: String?,
            ) {
                handleBlobOrDataDownload(isPrivate, dataUrl, suggestedName, mimeType)
            }

            override fun onFindResult(
                tabId: String,
                activeMatchOrdinal: Int,
                numberOfMatches: Int,
                isDoneCounting: Boolean,
            ) {
                if (tabId == _uiState.value.currentActiveTabId) {
                    _uiState.update {
                        it.copy(
                            findActiveMatch = if (numberOfMatches > 0) activeMatchOrdinal + 1 else 0,
                            findTotalMatches = numberOfMatches,
                        )
                    }
                }
            }

            override fun onPageColorSampled(tabId: String, colorArgb: Int?) {
                onPageColorsSampled(tabId, colorArgb, colorArgb)
            }

            override fun onPageColorsSampled(tabId: String, topArgb: Int?, bottomArgb: Int?) {
                val resolvedTop = topArgb ?: bottomArgb
                val resolvedBottom = bottomArgb ?: topArgb
                if (resolvedTop != null) {
                    tabPageColors[tabId] = resolvedTop
                } else {
                    tabPageColors.remove(tabId)
                }
                if (resolvedBottom != null) {
                    tabBottomPageColors[tabId] = resolvedBottom
                } else {
                    tabBottomPageColors.remove(tabId)
                }
                if (tabId == _uiState.value.currentActiveTabId) {
                    _uiState.update {
                        it.copy(
                            sampledPageColorArgb = resolvedTop,
                            sampledTopColorArgb = resolvedTop,
                            sampledBottomColorArgb = resolvedBottom,
                        )
                    }
                }
            }

            override fun onElementHidden(tabId: String, url: String, selector: String) {
                recordHiddenElement(tabId, url, selector)
            }

            override fun onShowFullscreenVideo(
                view: android.view.View,
                callback: android.webkit.WebChromeClient.CustomViewCallback,
            ) {
                _fullscreenVideoView.value = view
            }

            override fun onHideFullscreenVideo() {
                _fullscreenVideoView.value = null
            }
        },
    ).apply {
        setOnEvictListener { evictedTabId, bundle ->
            if (!isPrivateTabId(evictedTabId)) {
                viewModelScope.launch {
                    sessionRepository.saveWebState(evictedTabId, bundle)
                }
            }
        }
    }

    init {
        _uiState.update { it.copy(isMultiProfileSupported = webViewManager.isMultiProfileSupported()) }
        observeConnectivity()
        observeAppearance()
        observePrivacy()
        observePhase5()
        observeLibrary()
        observeGroups()
        observeRecentlyClosed()
        observeTabs()
    }

    private fun observeConnectivity() {
        viewModelScope.launch {
            connectivityMonitor.isOnline.collect { online ->
                _uiState.update { it.copy(isOnline = online) }
            }
        }
    }

    private fun observeAppearance() {
        viewModelScope.launch {
            appearancePreferences.themeMode.collect { mode ->
                _uiState.update { it.copy(themeMode = mode) }
            }
        }
        viewModelScope.launch {
            appearancePreferences.wallpaper.collect { wallpaper ->
                _uiState.update { it.copy(wallpaper = wallpaper) }
            }
        }
        viewModelScope.launch {
            appearancePreferences.customWallpaperPath.collect { path ->
                _uiState.update { it.copy(customWallpaperPath = path) }
            }
        }
        viewModelScope.launch {
            appearancePreferences.showFavorites.collect { show ->
                _uiState.update { it.copy(showFavorites = show) }
            }
        }
        viewModelScope.launch {
            appearancePreferences.showFrequentlyVisited.collect { show ->
                _uiState.update { it.copy(showFrequentlyVisited = show) }
            }
        }
    }

    private fun observePrivacy() {
        viewModelScope.launch {
            privacyPreferences.settings.collect { settings ->
                webViewManager.updatePrivacySettings(settings)
                _uiState.update { state ->
                    state.copy(
                        privacySettings = settings,
                        isPrivateLocked = if (!settings.privateLockEnabled) false else state.isPrivateLocked,
                    )
                }
            }
        }
        viewModelScope.launch {
            privacyRepository.totalBlockedFlow.collect { total ->
                _uiState.update { it.copy(totalTrackersBlocked = total) }
            }
        }
        viewModelScope.launch {
            privacyRepository.topBlockedTrackersFlow.collect { top ->
                _uiState.update { it.copy(topBlockedTrackers = top) }
            }
        }
        viewModelScope.launch {
            privacyRepository.recentProtectedSitesFlow.collect { sites ->
                _uiState.update { it.copy(recentProtectedSites = sites) }
            }
        }
        viewModelScope.launch {
            privacyRepository.sitePermissionsFlow.collect { rules ->
                val allowContent = rules.filter { it.contentBlockerAllowed }.map { it.host }.toSet()
                val allowPopups = rules.filter { it.popupsAllowed }.map { it.host }.toSet()
                webViewManager.updateSiteRuleHosts(allowContent, allowPopups)
                _uiState.update { it.copy(sitePermissions = rules) }
            }
        }
    }

    private fun observeLibrary() {
        viewModelScope.launch {
            libraryRepository.bookmarksFlow.collect { items ->
                _uiState.update { it.copy(bookmarks = items) }
            }
        }
        viewModelScope.launch {
            libraryRepository.favoritesFlow.collect { items ->
                _uiState.update { it.copy(favorites = items) }
            }
        }
        viewModelScope.launch {
            libraryRepository.frequentlyVisitedFlow.collect { items ->
                _uiState.update { it.copy(frequentlyVisited = items) }
            }
        }
        viewModelScope.launch {
            libraryRepository.readingListFlow.collect { items ->
                _uiState.update { it.copy(readingList = items) }
            }
        }
        viewModelScope.launch {
            libraryRepository.offlinePagesFlow.collect { items ->
                _uiState.update { it.copy(offlinePages = items) }
            }
        }
        restartHistoryObserver("")
    }

    private fun restartHistoryObserver(query: String) {
        historySearchJob?.cancel()
        historySearchJob = viewModelScope.launch {
            libraryRepository.searchHistory(query).collect { entries ->
                _uiState.update { it.copy(historyEntries = entries) }
            }
        }
    }

    private fun observeGroups() {
        viewModelScope.launch {
            sessionRepository.ensureDefaultGroupExists()
            sessionRepository.groupsFlow.collect { storedGroups ->
                val resolvedGroupId = storedGroups.firstOrNull { it.isActive }?.id
                    ?: storedGroups.firstOrNull { it.id == _uiState.value.activeGroupId }?.id
                    ?: storedGroups.firstOrNull()?.id
                    ?: TabGroupEntity.DEFAULT_GROUP_ID
                _uiState.update {
                    it.copy(
                        groups = storedGroups,
                        activeGroupId = resolvedGroupId,
                    )
                }
            }
        }
    }

    private fun observeRecentlyClosed() {
        viewModelScope.launch {
            sessionRepository.recentlyClosedFlow.collect { closedList ->
                _uiState.update { it.copy(recentlyClosedList = closedList) }
            }
        }
    }

    private fun observeTabs() {
        viewModelScope.launch {
            sessionRepository.tabsFlow.collect { storedTabs ->
                if (!restoredInitial) {
                    restoredInitial = true
                    sessionRepository.ensureDefaultGroupExists()
                    if (storedTabs.isEmpty()) {
                        val initial = createTabEntity(
                            sortOrder = 0,
                            isActive = true,
                            groupId = TabGroupEntity.DEFAULT_GROUP_ID,
                        )
                        sessionRepository.saveNewActiveTab(initial)
                        return@collect
                    }
                }

                val currentGroupId = _uiState.value.activeGroupId
                val groupTabs = storedTabs.filter { it.groupId == currentGroupId }
                val currentActiveId = _uiState.value.activeTabId
                val resolvedActiveId = groupTabs.firstOrNull { it.isActive }?.id
                    ?: storedTabs.firstOrNull { it.isActive }?.id
                    ?: groupTabs.firstOrNull { it.id == currentActiveId }?.id
                    ?: groupTabs.firstOrNull()?.id
                    ?: storedTabs.firstOrNull()?.id

                _uiState.update { state ->
                    val inPrivate = state.isPrivateMode
                    val activeChanged = !inPrivate && resolvedActiveId != state.activeTabId
                    state.copy(
                        tabs = storedTabs,
                        activeTabId = resolvedActiveId,
                        isRestoring = false,
                        isLoading = if (activeChanged) (tabLoading[resolvedActiveId] ?: false) else state.isLoading,
                        loadProgress = if (activeChanged) (tabProgress[resolvedActiveId] ?: 0f) else state.loadProgress,
                        pageError = if (activeChanged) tabErrors[resolvedActiveId] else state.pageError,
                        canGoBack = if (activeChanged) (tabCanGoBack[resolvedActiveId] ?: false) else state.canGoBack,
                        canGoForward = if (activeChanged) (tabCanGoForward[resolvedActiveId] ?: false) else state.canGoForward,
                        isBarCompact = if (activeChanged) false else state.isBarCompact,
                        isDesktopSiteActive = if (activeChanged && resolvedActiveId != null) {
                            webViewManager.isDesktopMode(resolvedActiveId)
                        } else {
                            state.isDesktopSiteActive
                        },
                        activeTextZoomPercent = if (activeChanged && resolvedActiveId != null) {
                            webViewManager.textZoomPercent(resolvedActiveId)
                        } else {
                            state.activeTextZoomPercent
                        },
                        sampledPageColorArgb = if (activeChanged) tabPageColors[resolvedActiveId] else state.sampledPageColorArgb,
                        sampledTopColorArgb = if (activeChanged) tabPageColors[resolvedActiveId] else state.sampledTopColorArgb,
                        sampledBottomColorArgb = if (activeChanged) tabBottomPageColors[resolvedActiveId] else state.sampledBottomColorArgb,
                        activePageScrollY = if (activeChanged) 0 else state.activePageScrollY,
                        currentPageTrackersBlocked = if (activeChanged) (tabPageTrackers[resolvedActiveId] ?: 0) else state.currentPageTrackersBlocked,
                    )
                }
                pendingExternalLaunchUrl?.let { launchUrl ->
                    pendingExternalLaunchUrl = null
                    createNewTab(openAddressEditor = false, initialUrl = launchUrl)
                }
            }
        }
    }

    fun attachHostContext(hostContext: Context) {
        webViewManager.attachHostContext(hostContext)
    }

    fun detachHostContext() {
        webViewManager.detachHostContext()
    }

    suspend fun getOrRestoreWebView(tab: TabEntity): WebView = withContext(Dispatchers.Main.immediate) {
        webViewManager.getExisting(tab.id)?.let { return@withContext it }
        val isPrivate = isPrivateTabId(tab.id)
        val bundle: Bundle? = if (!isPrivate && tab.hasHistoryState) {
            sessionRepository.loadWebState(tab.id)
        } else {
            null
        }
        val wv = webViewManager.getOrCreate(
            tabId = tab.id,
            restoreBundle = bundle,
            initialUrl = tab.url.takeIf { it.isNotBlank() },
            initialScrollY = if (isPrivate) 0 else tab.scrollY,
            isPrivate = isPrivate,
            groupId = tab.groupId,
        )
        tabCanGoBack[tab.id] = wv.canGoBack()
        tabCanGoForward[tab.id] = wv.canGoForward()
        if (tab.id == _uiState.value.currentActiveTabId) {
            _uiState.update {
                it.copy(
                    canGoBack = wv.canGoBack(),
                    canGoForward = wv.canGoForward(),
                )
            }
        }
        wv
    }

    fun getThumbnailFile(tabId: String): File =
        sessionRepository.stateStorage.thumbnailFile(tabId)

    fun exitFullscreenVideo() {
        webViewManager.hideFullscreenVideo()
        _fullscreenVideoView.value = null
    }

    fun startAddressEditing() {
        val currentUrl = _uiState.value.activeTab?.url.orEmpty()
        // Privacy fix: only check MIME hint without calling getPrimaryClip()!
        val hasClipboardHint = UrlResolver.hasClipboardTextHint(appContext)
        _uiState.update {
            it.copy(
                isAddressEditing = true,
                isBarCompact = false,
                addressInput = if (currentUrl == TabEntity.ABOUT_BLANK) "" else currentUrl,
                clipboardText = null,
                hasClipboardHint = hasClipboardHint,
            )
        }
    }

    /**
     * Reads clipboard contents ONLY after the user explicitly taps "Paste & Go".
     */
    fun pasteAndGo() {
        val text = UrlResolver.extractClipboardText(appContext)?.trim()
        if (text.isNullOrEmpty()) {
            _uiState.update { it.copy(hasClipboardHint = false, clipboardText = null) }
            showToast("Clipboard is empty or has no text")
            return
        }
        _uiState.update { it.copy(clipboardText = null, hasClipboardHint = false) }
        submitAddress(text)
    }

    fun updateAddressInput(value: String) {
        _uiState.update { it.copy(addressInput = value) }
    }

    fun cancelAddressEditing() {
        _uiState.update {
            it.copy(
                isAddressEditing = false,
                addressInput = "",
                clipboardText = null,
                hasClipboardHint = false,
            )
        }
    }

    fun expandCompactBar() {
        _uiState.update { it.copy(isBarCompact = false) }
    }

    fun submitAddress(rawInput: String = _uiState.value.addressInput) {
        val resolved = UrlResolver.resolve(rawInput, _uiState.value.effectiveSearchEngine)
        if (resolved.isEmpty()) {
            cancelAddressEditing()
            return
        }
        val activeId = _uiState.value.currentActiveTabId ?: return
        val inPrivate = _uiState.value.isPrivateMode
        tabErrors.remove(activeId)
        _uiState.update {
            it.copy(
                isAddressEditing = false,
                addressInput = "",
                isTabGridOpen = false,
                isBarCompact = false,
                pageError = null,
            )
        }

        if (_uiState.value.privacySettings.fraudWarningEnabled) {
            val warning = FraudDetector.inspectUrl(resolved)
            if (warning != null) {
                val fraudError = WebErrorState.FraudulentSite(warning.url, warning.reason)
                tabErrors[activeId] = fraudError
                updateTabMetaLocalAndDb(activeId, resolved, UrlResolver.displayHost(resolved))
                _uiState.update { it.copy(isLoading = false, pageError = fraudError) }
                return
            }
        }

        if (!connectivityMonitor.checkCurrentConnectivity() && resolved != TabEntity.ABOUT_BLANK) {
            val offlineError = WebErrorState.Offline(resolved)
            tabErrors[activeId] = offlineError
            updateTabMetaLocalAndDb(activeId, resolved, UrlResolver.displayHost(resolved))
            _uiState.update {
                it.copy(
                    isOnline = false,
                    isLoading = false,
                    pageError = offlineError,
                )
            }
            return
        }

        updateTabMetaLocalAndDb(activeId, resolved, UrlResolver.displayHost(resolved))
        webViewManager.loadUrl(activeId, resolved, isPrivate = inPrivate)
        restartSlowPageWatchdog(activeId)
    }

    fun goBack() {
        val activeId = _uiState.value.currentActiveTabId ?: return
        tabErrors.remove(activeId)
        _uiState.update { it.copy(pageError = null, isBarCompact = false) }
        webViewManager.goBack(activeId)
    }

    fun goForward() {
        val activeId = _uiState.value.currentActiveTabId ?: return
        tabErrors.remove(activeId)
        _uiState.update { it.copy(pageError = null, isBarCompact = false) }
        webViewManager.goForward(activeId)
    }

    fun getBackPreview(): WebViewManager.HistoryPreviewTarget? {
        val activeId = _uiState.value.currentActiveTabId ?: return null
        return webViewManager.getBackPreview(activeId)
    }

    fun getForwardPreview(): WebViewManager.HistoryPreviewTarget? {
        val activeId = _uiState.value.currentActiveTabId ?: return null
        return webViewManager.getForwardPreview(activeId)
    }

    fun captureCurrentHistorySnapshot() {
        val activeId = _uiState.value.currentActiveTabId ?: return
        webViewManager.captureHistorySnapshot(activeId)
    }

    fun reloadOrStop() {
        val activeTab = _uiState.value.activeTab ?: return
        if (_uiState.value.isLoading) {
            slowPageJob?.cancel()
            webViewManager.stopLoading(activeTab.id)
            tabLoading[activeTab.id] = false
            _uiState.update { it.copy(isLoading = false, isSlowPage = false) }
            return
        }
        retryCurrentTab()
    }

    fun retryCurrentTab() {
        val activeTab = _uiState.value.activeTab ?: return
        val targetUrl = _uiState.value.pageError?.failingUrl?.takeIf { it.isNotBlank() }
            ?: activeTab.url
        if (targetUrl.isBlank() || targetUrl == TabEntity.ABOUT_BLANK) return

        if (!connectivityMonitor.checkCurrentConnectivity()) {
            val offlineError = WebErrorState.Offline(targetUrl)
            tabErrors[activeTab.id] = offlineError
            _uiState.update { it.copy(isOnline = false, pageError = offlineError, isLoading = false) }
            return
        }

        tabErrors.remove(activeTab.id)
        _uiState.update {
            it.copy(
                pageError = null,
                isLoading = true,
                isSlowPage = false,
                loadProgress = 0.1f,
                isBarCompact = false,
            )
        }
        webViewManager.reload(activeTab.id, fallbackUrl = targetUrl)
        restartSlowPageWatchdog(activeTab.id)
    }

    fun goToStartPageForActiveTab() {
        val activeId = _uiState.value.currentActiveTabId ?: return
        val inPrivate = _uiState.value.isPrivateMode
        slowPageJob?.cancel()
        tabErrors.remove(activeId)
        tabLoading[activeId] = false
        tabCanGoBack[activeId] = false
        tabCanGoForward[activeId] = false
        webViewManager.destroyTab(activeId)
        if (inPrivate) {
            updatePrivateTabLocal(activeId) { it.copy(url = "", title = "", hasHistoryState = false) }
            _uiState.update {
                it.copy(
                    pageError = null,
                    isLoading = false,
                    isSlowPage = false,
                    canGoBack = false,
                    canGoForward = false,
                    isBarCompact = false,
                )
            }
            return
        }
        viewModelScope.launch {
            sessionRepository.stateStorage.deleteTabArtifacts(activeId)
            sessionRepository.updatePageMeta(
                tabId = activeId,
                url = "",
                title = "",
                hasHistoryState = false,
            )
            _uiState.update {
                it.copy(
                    pageError = null,
                    isLoading = false,
                    isSlowPage = false,
                    canGoBack = false,
                    canGoForward = false,
                    isBarCompact = false,
                )
            }
        }
    }

    fun openTabGrid() {
        val activeTab = _uiState.value.activeTab
        if (activeTab != null && !activeTab.isBlank && !_uiState.value.isPrivateMode) {
            captureThumbnailSyncAndSave(activeTab.id)
        }
        webViewManager.updateRendererPriorities(null)
        _uiState.update {
            it.copy(
                isTabGridOpen = true,
                isAddressEditing = false,
                isBarCompact = false,
            )
        }
    }

    fun closeTabGrid() {
        webViewManager.updateRendererPriorities(_uiState.value.currentActiveTabId)
        _uiState.update { it.copy(isTabGridOpen = false) }
    }

    fun selectTab(tabId: String) {
        val inPrivate = _uiState.value.isPrivateMode
        val currentActiveId = _uiState.value.currentActiveTabId
        if (!inPrivate && currentActiveId != null && currentActiveId != tabId) {
            captureThumbnailSyncAndSave(currentActiveId)
            persistScrollForTab(currentActiveId)
        }
        slowPageJob?.cancel()
        webViewManager.updateRendererPriorities(tabId)
        if (!inPrivate) {
            viewModelScope.launch {
                sessionRepository.setActiveTab(tabId)
            }
        }
        _uiState.update {
            it.copy(
                activeTabId = if (inPrivate) it.activeTabId else tabId,
                activePrivateTabId = if (inPrivate) tabId else it.activePrivateTabId,
                isTabGridOpen = false,
                isAddressEditing = false,
                isBarCompact = false,
                isSlowPage = false,
                isLoading = tabLoading[tabId] ?: false,
                loadProgress = tabProgress[tabId] ?: 0f,
                pageError = tabErrors[tabId],
                canGoBack = tabCanGoBack[tabId] ?: false,
                canGoForward = tabCanGoForward[tabId] ?: false,
                isDesktopSiteActive = webViewManager.isDesktopMode(tabId),
                isReaderOpen = false,
                isFindInPageOpen = false,
            )
        }
    }

    fun createNewTab(
        openAddressEditor: Boolean = false,
        initialUrl: String? = null,
        groupId: String = _uiState.value.activeGroupId,
        inPrivateMode: Boolean = _uiState.value.isPrivateMode,
    ) {
        if (inPrivateMode) {
            val resolvedUrl = initialUrl?.let { UrlResolver.resolve(it) }.orEmpty()
            val nextSort = (_uiState.value.privateTabs.maxOfOrNull { it.sortOrder } ?: -1) + 1
            val newTab = createTabEntity(
                sortOrder = nextSort,
                isActive = true,
                groupId = PRIVATE_GROUP_ID,
                url = resolvedUrl,
                title = if (resolvedUrl.isNotBlank()) UrlResolver.displayHost(resolvedUrl) else "",
            )
            val hasHint = if (openAddressEditor) UrlResolver.hasClipboardTextHint(appContext) else false
            slowPageJob?.cancel()
            _uiState.update {
                it.copy(
                    privateTabs = it.privateTabs + newTab,
                    activePrivateTabId = newTab.id,
                    isPrivateMode = true,
                    isPrivateLocked = false,
                    isTabGridOpen = false,
                    isGroupsSheetOpen = false,
                    isRecentlyClosedSheetOpen = false,
                    isAddressEditing = openAddressEditor && resolvedUrl.isBlank(),
                    addressInput = "",
                    clipboardText = null,
                    hasClipboardHint = hasHint,
                    isBarCompact = false,
                    isLoading = resolvedUrl.isNotBlank(),
                    loadProgress = if (resolvedUrl.isNotBlank()) 0.08f else 0f,
                    isSlowPage = false,
                    pageError = null,
                    canGoBack = false,
                    canGoForward = false,
                )
            }
            if (resolvedUrl.isNotBlank()) {
                webViewManager.loadUrl(newTab.id, resolvedUrl, isPrivate = true)
                restartSlowPageWatchdog(newTab.id)
            }
            return
        }

        val currentActiveId = _uiState.value.activeTabId
        if (currentActiveId != null) {
            captureThumbnailSyncAndSave(currentActiveId)
            persistScrollForTab(currentActiveId)
        }
        val nextSort = (_uiState.value.tabs.maxOfOrNull { it.sortOrder } ?: -1) + 1
        val resolvedUrl = initialUrl?.let { UrlResolver.resolve(it) }.orEmpty()
        val newTab = createTabEntity(
            sortOrder = nextSort,
            isActive = true,
            groupId = groupId,
            url = resolvedUrl,
            title = if (resolvedUrl.isNotBlank()) UrlResolver.displayHost(resolvedUrl) else "",
        )
        val hasHint = if (openAddressEditor) UrlResolver.hasClipboardTextHint(appContext) else false
        slowPageJob?.cancel()
        viewModelScope.launch {
            sessionRepository.saveNewActiveTab(newTab)
        }
        _uiState.update {
            it.copy(
                activeTabId = newTab.id,
                activeGroupId = groupId,
                isPrivateMode = false,
                isTabGridOpen = false,
                isGroupsSheetOpen = false,
                isRecentlyClosedSheetOpen = false,
                isAddressEditing = openAddressEditor && resolvedUrl.isBlank(),
                addressInput = "",
                clipboardText = null,
                hasClipboardHint = hasHint,
                isBarCompact = false,
                isLoading = resolvedUrl.isNotBlank(),
                loadProgress = if (resolvedUrl.isNotBlank()) 0.08f else 0f,
                isSlowPage = false,
                pageError = null,
                canGoBack = false,
                canGoForward = false,
            )
        }
        if (resolvedUrl.isNotBlank()) {
            webViewManager.loadUrl(newTab.id, resolvedUrl, isPrivate = false)
            restartSlowPageWatchdog(newTab.id)
        }
    }

    fun closeTab(tabId: String) {
        if (isPrivateTabId(tabId)) {
            val remaining = _uiState.value.privateTabs.filter { it.id != tabId }
            val wasActive = _uiState.value.activePrivateTabId == tabId
            tabErrors.remove(tabId)
            tabLoading.remove(tabId)
            tabProgress.remove(tabId)
            tabCanGoBack.remove(tabId)
            tabCanGoForward.remove(tabId)
            webViewManager.destroyTab(tabId)
            if (remaining.isEmpty()) {
                val fresh = createTabEntity(sortOrder = 0, isActive = true, groupId = PRIVATE_GROUP_ID)
                _uiState.update {
                    it.copy(
                        privateTabs = listOf(fresh),
                        activePrivateTabId = fresh.id,
                        isLoading = false,
                        pageError = null,
                        canGoBack = false,
                        canGoForward = false,
                    )
                }
            } else {
                val nextActive = if (wasActive) remaining.last() else remaining.firstOrNull { it.id == _uiState.value.activePrivateTabId } ?: remaining.last()
                _uiState.update {
                    it.copy(
                        privateTabs = remaining,
                        activePrivateTabId = nextActive.id,
                        isLoading = tabLoading[nextActive.id] ?: false,
                        loadProgress = tabProgress[nextActive.id] ?: 0f,
                        pageError = tabErrors[nextActive.id],
                        canGoBack = tabCanGoBack[nextActive.id] ?: false,
                        canGoForward = tabCanGoForward[nextActive.id] ?: false,
                    )
                }
            }
            return
        }

        val currentTabs = _uiState.value.tabs
        val closingTab = currentTabs.firstOrNull { it.id == tabId } ?: return
        val wasActive = closingTab.id == _uiState.value.activeTabId
        val remainingInGroup = currentTabs.filter { it.id != tabId && it.groupId == closingTab.groupId }

        if (wasActive) {
            saveTabBundleSync(tabId)
        }
        tabErrors.remove(tabId)
        tabLoading.remove(tabId)
        tabProgress.remove(tabId)
        tabCanGoBack.remove(tabId)
        tabCanGoForward.remove(tabId)
        webViewManager.destroyTab(tabId)

        viewModelScope.launch {
            if (!closingTab.isBlank) {
                sessionRepository.recordRecentlyClosed(closingTab)
            }
            sessionRepository.deleteTab(tabId, deleteArtifacts = closingTab.isBlank)
            if (remainingInGroup.isEmpty()) {
                val fresh = createTabEntity(
                    sortOrder = 0,
                    isActive = true,
                    groupId = closingTab.groupId,
                )
                sessionRepository.saveNewActiveTab(fresh)
            } else if (wasActive) {
                val groupList = currentTabs.filter { it.groupId == closingTab.groupId }
                val idx = groupList.indexOfFirst { it.id == tabId }.coerceIn(0, remainingInGroup.lastIndex)
                val nextActive = remainingInGroup[idx]
                sessionRepository.setActiveTab(nextActive.id)
            }
        }

        if (!closingTab.isBlank) {
            showUndoBanner(ClosedTabUndo(tab = closingTab, wasActive = wasActive))
        }
    }

    fun undoCloseTab() {
        val pending = _uiState.value.recentlyClosed ?: return
        undoClearJob?.cancel()
        _uiState.update { it.copy(recentlyClosed = null) }
        viewModelScope.launch {
            sessionRepository.removeRecentlyClosed(pending.tab.id)
            if (pending.wasActive) {
                sessionRepository.saveNewActiveTab(pending.tab.copy(isActive = true))
            } else {
                sessionRepository.upsertTab(pending.tab.copy(isActive = false))
            }
        }
    }

    fun dismissUndoBanner() {
        val pending = _uiState.value.recentlyClosed ?: return
        undoClearJob?.cancel()
        _uiState.update { it.copy(recentlyClosed = null) }
        viewModelScope.launch {
            sessionRepository.stateStorage.deleteTabArtifacts(pending.tab.id)
        }
    }

    fun closeAllTabs() {
        if (_uiState.value.isPrivateMode) {
            closeAllPrivateTabs()
            return
        }
        val activeGroupId = _uiState.value.activeGroupId
        val unpinnedToClose = _uiState.value.tabs.filter { it.groupId == activeGroupId && !it.isPinned }
        val pinnedInGroup = _uiState.value.tabs.filter { it.groupId == activeGroupId && it.isPinned }
        slowPageJob?.cancel()

        unpinnedToClose.forEach { tab ->
            tabErrors.remove(tab.id)
            tabLoading.remove(tab.id)
            tabProgress.remove(tab.id)
            tabCanGoBack.remove(tab.id)
            tabCanGoForward.remove(tab.id)
            webViewManager.destroyTab(tab.id)
        }

        viewModelScope.launch {
            unpinnedToClose.forEach { tab ->
                if (!tab.isBlank) {
                    sessionRepository.recordRecentlyClosed(tab)
                }
                sessionRepository.stateStorage.deleteTabArtifacts(tab.id)
            }
            sessionRepository.deleteUnpinnedInGroup(activeGroupId)
            if (pinnedInGroup.isEmpty()) {
                val fresh = createTabEntity(
                    sortOrder = 0,
                    isActive = true,
                    groupId = activeGroupId,
                )
                sessionRepository.saveNewActiveTab(fresh)
            } else {
                sessionRepository.setActiveTab(pinnedInGroup.first().id)
            }
        }
        _uiState.update {
            it.copy(
                isTabGridOpen = pinnedInGroup.isNotEmpty() && it.isTabGridOpen,
                isAddressEditing = false,
                isLoading = false,
                isSlowPage = false,
                pageError = null,
                canGoBack = false,
                canGoForward = false,
                recentlyClosed = null,
            )
        }
    }

    // Pull-to-refresh intentionally removed: pulling down anywhere never reloads a page.

    fun switchAdjacentTab(delta: Int): Boolean {
        val ordered = _uiState.value.tabsInActiveGroup
        if (ordered.size <= 1) return false
        val currentIdx = ordered.indexOfFirst { it.id == _uiState.value.currentActiveTabId }
        if (currentIdx == -1) return false
        val nextIdx = (currentIdx + delta).coerceIn(0, ordered.lastIndex)
        if (nextIdx == currentIdx) return false
        selectTab(ordered[nextIdx].id)
        return true
    }

    fun togglePinTab(tabId: String) {
        val tab = _uiState.value.tabs.firstOrNull { it.id == tabId } ?: return
        viewModelScope.launch {
            sessionRepository.setTabPinned(tabId, !tab.isPinned)
        }
    }

    fun moveTabToGroup(tabId: String, targetGroupId: String) {
        val tab = _uiState.value.tabs.firstOrNull { it.id == tabId } ?: return
        if (tab.groupId == targetGroupId) return
        viewModelScope.launch {
            sessionRepository.moveTabToGroup(tabId, targetGroupId)
        }
    }

    fun openGroupsSheet() {
        _uiState.update { it.copy(isGroupsSheetOpen = true) }
    }

    fun closeGroupsSheet() {
        _uiState.update { it.copy(isGroupsSheetOpen = false) }
    }

    fun createTabGroup(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val nextSort = (_uiState.value.groups.maxOfOrNull { it.sortOrder } ?: 0) + 1
        val newGroup = TabGroupEntity(
            id = UUID.randomUUID().toString(),
            name = clean,
            sortOrder = nextSort,
            isActive = true,
            profileId = _uiState.value.activeProfileId,
        )
        val initialTab = createTabEntity(sortOrder = 0, isActive = true, groupId = newGroup.id)
        viewModelScope.launch {
            sessionRepository.createGroup(newGroup)
            sessionRepository.saveNewActiveTab(initialTab)
        }
        _uiState.update {
            it.copy(
                activeGroupId = newGroup.id,
                activeTabId = initialTab.id,
                isGroupsSheetOpen = false,
            )
        }
    }

    fun renameTabGroup(groupId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            sessionRepository.renameGroup(groupId, clean)
        }
    }

    fun selectTabGroup(groupId: String) {
        if (groupId == _uiState.value.activeGroupId) {
            _uiState.update { it.copy(isGroupsSheetOpen = false) }
            return
        }
        val currentActive = _uiState.value.activeTabId
        if (currentActive != null) {
            captureThumbnailSyncAndSave(currentActive)
            persistScrollForTab(currentActive)
        }
        val tabsInTarget = _uiState.value.tabs.filter { it.groupId == groupId }
        viewModelScope.launch {
            sessionRepository.setActiveGroup(groupId)
            if (tabsInTarget.isEmpty()) {
                val fresh = createTabEntity(sortOrder = 0, isActive = true, groupId = groupId)
                sessionRepository.saveNewActiveTab(fresh)
            } else {
                sessionRepository.setActiveTab(tabsInTarget.first().id)
            }
        }
        _uiState.update {
            it.copy(
                activeGroupId = groupId,
                isGroupsSheetOpen = false,
            )
        }
    }

    fun deleteTabGroup(groupId: String) {
        if (groupId == TabGroupEntity.DEFAULT_GROUP_ID) return
        val wasActiveGroup = _uiState.value.activeGroupId == groupId
        val groupTabs = _uiState.value.tabs.filter { it.groupId == groupId }
        groupTabs.forEach { webViewManager.destroyTab(it.id) }
        viewModelScope.launch {
            sessionRepository.deleteGroupAndTabs(groupId)
            if (wasActiveGroup) {
                sessionRepository.setActiveGroup(TabGroupEntity.DEFAULT_GROUP_ID)
                val defaultTabs = _uiState.value.tabs.filter { it.groupId == TabGroupEntity.DEFAULT_GROUP_ID }
                if (defaultTabs.isEmpty()) {
                    val fresh = createTabEntity(sortOrder = 0, isActive = true, groupId = TabGroupEntity.DEFAULT_GROUP_ID)
                    sessionRepository.saveNewActiveTab(fresh)
                } else {
                    sessionRepository.setActiveTab(defaultTabs.first().id)
                }
            }
        }
        if (wasActiveGroup) {
            _uiState.update {
                it.copy(
                    activeGroupId = TabGroupEntity.DEFAULT_GROUP_ID,
                    isGroupsSheetOpen = false,
                )
            }
        }
    }

    fun openRecentlyClosedSheet() {
        _uiState.update { it.copy(isRecentlyClosedSheetOpen = true) }
    }

    fun closeRecentlyClosedSheet() {
        _uiState.update { it.copy(isRecentlyClosedSheetOpen = false) }
    }

    fun reopenRecentlyClosed(entry: RecentlyClosedTabEntity) {
        viewModelScope.launch {
            sessionRepository.removeRecentlyClosed(entry.id)
        }
        val targetGroup = if (_uiState.value.groups.any { it.id == entry.groupId }) {
            entry.groupId
        } else {
            _uiState.value.activeGroupId
        }
        createNewTab(
            openAddressEditor = false,
            initialUrl = entry.url,
            groupId = targetGroup,
        )
    }

    fun clearRecentlyClosed() {
        viewModelScope.launch {
            sessionRepository.clearRecentlyClosed()
        }
    }

    fun dismissLinkPreview() {
        _uiState.update { it.copy(linkPreview = null) }
    }

    fun openLinkPreview(target: LinkPreviewTarget) {
        _uiState.update { it.copy(linkPreview = null) }
        submitAddress(target.url)
    }

    fun openLinkPreviewInNewTab(target: LinkPreviewTarget) {
        _uiState.update { it.copy(linkPreview = null) }
        createNewTab(openAddressEditor = false, initialUrl = target.url)
    }

    fun copyLinkToClipboard(url: String) {
        runCatching {
            val clipboard = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("link", url))
        }
    }

    // --- Phase 3: Start Page, Bookmarks, Favorites, History, Reading List, Offline Pages ---

    fun openLibrarySheet(tab: LibraryTab = _uiState.value.activeLibraryTab) {
        _uiState.update {
            it.copy(
                isLibrarySheetOpen = true,
                activeLibraryTab = tab,
                isPageActionsOpen = false,
                isAddressEditing = false,
            )
        }
    }

    fun closeLibrarySheet() {
        _uiState.update { it.copy(isLibrarySheetOpen = false) }
    }

    fun selectLibraryTab(tab: LibraryTab) {
        _uiState.update { it.copy(activeLibraryTab = tab) }
    }

    fun openPageActions() {
        _uiState.update { it.copy(isPageActionsOpen = true, isAddressEditing = false) }
    }

    fun closePageActions() {
        _uiState.update { it.copy(isPageActionsOpen = false) }
    }

    fun openCustomizeStart() {
        _uiState.update { it.copy(isCustomizeStartOpen = true, isAddressEditing = false) }
    }

    fun closeCustomizeStart() {
        _uiState.update { it.copy(isCustomizeStartOpen = false) }
    }

    fun setStartWallpaper(wallpaper: StartWallpaper) {
        appearancePreferences.setWallpaper(wallpaper)
    }

    fun setCustomWallpaperFromUri(uri: Uri) {
        viewModelScope.launch {
            val ok = appearancePreferences.saveCustomWallpaper(uri)
            if (!ok) {
                showToast(appContext.getString(R.string.toast_wallpaper_failed))
            }
        }
    }

    fun setShowFavorites(show: Boolean) {
        appearancePreferences.setShowFavorites(show)
    }

    fun setShowFrequentlyVisited(show: Boolean) {
        appearancePreferences.setShowFrequentlyVisited(show)
    }

    fun openUrlFromLibrary(url: String) {
        _uiState.update {
            it.copy(
                isLibrarySheetOpen = false,
                isPageActionsOpen = false,
                isTabGridOpen = false,
            )
        }
        submitAddress(url)
    }

    fun toggleCurrentBookmark() {
        val tab = _uiState.value.activeTab ?: return
        if (tab.isBlank || UrlResolver.isOfflineFile(tab.url)) return
        viewModelScope.launch {
            val added = libraryRepository.toggleBookmark(
                tab.url,
                tab.title,
                isFavorite = false,
                profileId = _uiState.value.activeProfileId,
            )
            showToast(
                appContext.getString(
                    if (added) R.string.toast_bookmark_added else R.string.toast_bookmark_removed,
                ),
            )
        }
    }

    fun toggleCurrentFavorite() {
        val tab = _uiState.value.activeTab ?: return
        if (tab.isBlank || UrlResolver.isOfflineFile(tab.url)) return
        viewModelScope.launch {
            val existing = _uiState.value.bookmarksForActiveProfile.firstOrNull { it.url == tab.url }
            if (existing != null) {
                libraryRepository.setBookmarkFavorite(existing.id, !existing.isFavorite)
                showToast(
                    appContext.getString(
                        if (!existing.isFavorite) R.string.toast_bookmark_added else R.string.toast_bookmark_removed,
                    ),
                )
            } else {
                libraryRepository.saveBookmark(
                    tab.url,
                    tab.title,
                    isFavorite = true,
                    profileId = _uiState.value.activeProfileId,
                )
                showToast(appContext.getString(R.string.toast_bookmark_added))
            }
        }
    }

    fun addBookmark(url: String, title: String, isFavorite: Boolean) {
        viewModelScope.launch {
            if (libraryRepository.saveBookmark(url, title, isFavorite, profileId = _uiState.value.activeProfileId)) {
                showToast(appContext.getString(R.string.toast_bookmark_added))
            }
        }
    }

    fun toggleBookmarkFavorite(id: String, isFavorite: Boolean) {
        viewModelScope.launch {
            libraryRepository.setBookmarkFavorite(id, isFavorite)
        }
    }

    fun deleteBookmark(id: String) {
        viewModelScope.launch {
            libraryRepository.deleteBookmark(id)
        }
    }

    fun toggleCurrentReadingList() {
        val tab = _uiState.value.activeTab ?: return
        if (tab.isBlank || UrlResolver.isOfflineFile(tab.url)) return
        viewModelScope.launch {
            val added = libraryRepository.toggleReadingList(tab.url, tab.title)
            showToast(
                appContext.getString(
                    if (added) R.string.toast_reading_added else R.string.toast_reading_removed,
                ),
            )
        }
    }

    fun addLinkToReadingList(url: String) {
        viewModelScope.launch {
            if (libraryRepository.addToReadingList(url, UrlResolver.displayHost(url))) {
                showToast(appContext.getString(R.string.toast_reading_added))
            }
        }
    }

    fun toggleReadingListRead(id: String, isRead: Boolean) {
        viewModelScope.launch {
            libraryRepository.setReadingListRead(id, isRead)
        }
    }

    fun deleteReadingListItem(id: String) {
        viewModelScope.launch {
            libraryRepository.deleteReadingListItem(id)
        }
    }

    fun updateHistorySearch(query: String) {
        _uiState.update { it.copy(historySearchQuery = query) }
        restartHistoryObserver(query)
    }

    fun deleteHistoryEntry(id: String) {
        viewModelScope.launch {
            libraryRepository.deleteHistoryEntry(id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            libraryRepository.clearHistory()
        }
    }

    fun saveCurrentPageOffline() {
        val tab = _uiState.value.activeTab ?: return
        if (tab.isBlank || UrlResolver.isOfflineFile(tab.url)) return
        _uiState.update { it.copy(isPageActionsOpen = false) }
        viewModelScope.launch {
            val target = libraryRepository.createOfflineTarget(tab.url) ?: run {
                showToast(appContext.getString(R.string.toast_offline_failed))
                return@launch
            }
            val (id, file) = target
            webViewManager.saveWebArchive(tab.id, file.absolutePath) { savedPath ->
                if (!savedPath.isNullOrBlank()) {
                    viewModelScope.launch {
                        libraryRepository.commitOfflinePage(
                            id = id,
                            url = tab.url,
                            title = tab.title,
                            archivePath = savedPath,
                        )
                        showToast(appContext.getString(R.string.toast_offline_saved))
                    }
                } else {
                    showToast(appContext.getString(R.string.toast_offline_failed))
                }
            }
        }
    }

    fun openOfflinePage(page: OfflinePageEntity) {
        val file = File(page.archivePath)
        if (!file.exists()) {
            viewModelScope.launch {
                libraryRepository.deleteOfflinePage(page)
                showToast(appContext.getString(R.string.toast_offline_failed))
            }
            return
        }
        val activeId = _uiState.value.currentActiveTabId ?: return
        val fileUrl = "file://${file.absolutePath}"
        tabErrors.remove(activeId)
        _uiState.update {
            it.copy(
                isLibrarySheetOpen = false,
                isTabGridOpen = false,
                isAddressEditing = false,
                isBarCompact = false,
                pageError = null,
            )
        }
        updateTabMetaLocalAndDb(activeId, fileUrl, page.title)
        webViewManager.loadUrl(activeId, fileUrl, isPrivate = _uiState.value.isPrivateMode)
    }

    fun deleteOfflinePage(page: OfflinePageEntity) {
        viewModelScope.launch {
            libraryRepository.deleteOfflinePage(page)
        }
    }

    fun clearOfflinePages() {
        viewModelScope.launch {
            libraryRepository.clearOfflinePages()
        }
    }

    // --- Phase 4: Private Browsing, Lock, Content/Popup Blocker, Privacy Report, Site Permissions, Clear Data ---

    fun setPrivateMode(enabled: Boolean) {
        if (enabled == _uiState.value.isPrivateMode) return
        val settings = _uiState.value.privacySettings
        val shouldLock = enabled &&
            settings.privateLockEnabled &&
            !privateSessionUnlocked &&
            PrivateLockHelper.isDeviceLockAvailable(appContext)

        if (enabled) {
            val currentRegularId = _uiState.value.activeTabId
            if (currentRegularId != null) {
                captureThumbnailSyncAndSave(currentRegularId)
                persistScrollForTab(currentRegularId)
            }
            val existingPrivate = _uiState.value.privateTabs
            val targetTab = existingPrivate.firstOrNull { it.id == _uiState.value.activePrivateTabId }
                ?: existingPrivate.firstOrNull()
                ?: createTabEntity(sortOrder = 0, isActive = true, groupId = PRIVATE_GROUP_ID)
            val nextPrivateList = if (existingPrivate.isEmpty()) listOf(targetTab) else existingPrivate
            _uiState.update {
                it.copy(
                    isPrivateMode = true,
                    isPrivateLocked = shouldLock,
                    privateTabs = nextPrivateList,
                    activePrivateTabId = targetTab.id,
                    isPageActionsOpen = false,
                    isGroupsSheetOpen = false,
                    isLoading = tabLoading[targetTab.id] ?: false,
                    loadProgress = tabProgress[targetTab.id] ?: 0f,
                    pageError = tabErrors[targetTab.id],
                    canGoBack = tabCanGoBack[targetTab.id] ?: false,
                    canGoForward = tabCanGoForward[targetTab.id] ?: false,
                    isBarCompact = false,
                )
            }
        } else {
            val targetId = _uiState.value.activeTabId
            _uiState.update {
                it.copy(
                    isPrivateMode = false,
                    isPrivateLocked = false,
                    isPageActionsOpen = false,
                    isLoading = tabLoading[targetId] ?: false,
                    loadProgress = tabProgress[targetId] ?: 0f,
                    pageError = tabErrors[targetId],
                    canGoBack = tabCanGoBack[targetId] ?: false,
                    canGoForward = tabCanGoForward[targetId] ?: false,
                    isBarCompact = false,
                )
            }
        }
        webViewManager.updateRendererPriorities(_uiState.value.currentActiveTabId)
    }

    fun unlockPrivateMode() {
        privateSessionUnlocked = true
        _uiState.update { it.copy(isPrivateLocked = false) }
    }

    fun lockPrivateModeNow() {
        if (!_uiState.value.privacySettings.privateLockEnabled) return
        if (!PrivateLockHelper.isDeviceLockAvailable(appContext)) {
            showToast(appContext.getString(R.string.private_lock_unavailable))
            return
        }
        privateSessionUnlocked = false
        _uiState.update { it.copy(isPrivateLocked = true, isTabGridOpen = false) }
    }

    fun closeAllPrivateTabs() {
        val closing = _uiState.value.privateTabs
        closing.forEach { tab ->
            tabErrors.remove(tab.id)
            tabLoading.remove(tab.id)
            tabProgress.remove(tab.id)
            tabCanGoBack.remove(tab.id)
            tabCanGoForward.remove(tab.id)
        }
        webViewManager.destroyPrivateTabsAndClearTraces()
        privateSessionUnlocked = false
        val regularId = _uiState.value.activeTabId
        _uiState.update {
            it.copy(
                privateTabs = emptyList(),
                activePrivateTabId = null,
                privateSessionBlockedCount = 0,
                isPrivateMode = false,
                isPrivateLocked = false,
                isTabGridOpen = false,
                isLoading = tabLoading[regularId] ?: false,
                loadProgress = tabProgress[regularId] ?: 0f,
                pageError = tabErrors[regularId],
                canGoBack = tabCanGoBack[regularId] ?: false,
                canGoForward = tabCanGoForward[regularId] ?: false,
            )
        }
        showToast(appContext.getString(R.string.toast_private_cleared))
    }

    fun openPrivacyReport() {
        _uiState.update {
            it.copy(
                isPrivacyReportOpen = true,
                isPageActionsOpen = false,
                isAddressEditing = false,
            )
        }
    }

    fun closePrivacyReport() {
        _uiState.update { it.copy(isPrivacyReportOpen = false) }
    }

    fun openSitePermissions() {
        _uiState.update {
            it.copy(
                isSitePermissionsOpen = true,
                isPrivacyReportOpen = false,
                isPageActionsOpen = false,
            )
        }
    }

    fun closeSitePermissions() {
        _uiState.update { it.copy(isSitePermissionsOpen = false) }
    }

    fun openClearDataSheet() {
        _uiState.update {
            it.copy(
                isClearDataOpen = true,
                isPrivacyReportOpen = false,
                isPageActionsOpen = false,
            )
        }
    }

    fun closeClearDataSheet() {
        _uiState.update { it.copy(isClearDataOpen = false) }
    }

    fun setContentBlockerEnabled(enabled: Boolean) {
        privacyPreferences.setContentBlockerEnabled(enabled)
    }

    fun setPopupBlockerEnabled(enabled: Boolean) {
        privacyPreferences.setPopupBlockerEnabled(enabled)
    }

    fun setTrackingProtectionEnabled(enabled: Boolean) {
        privacyPreferences.setTrackingProtectionEnabled(enabled)
    }

    fun setBlockThirdPartyCookies(enabled: Boolean) {
        privacyPreferences.setBlockThirdPartyCookies(enabled)
    }

    fun setFraudWarningEnabled(enabled: Boolean) {
        privacyPreferences.setFraudWarningEnabled(enabled)
    }

    fun setPrivateLockEnabled(enabled: Boolean) {
        if (enabled && !PrivateLockHelper.isDeviceLockAvailable(appContext)) {
            showToast(appContext.getString(R.string.private_lock_unavailable))
            return
        }
        privacyPreferences.setPrivateLockEnabled(enabled)
        if (!enabled) {
            privateSessionUnlocked = false
        }
    }

    fun setSitePermissionRule(
        host: String,
        camera: Int? = null,
        microphone: Int? = null,
        location: Int? = null,
        popupsAllowed: Boolean? = null,
        contentBlockerAllowed: Boolean? = null,
    ) {
        viewModelScope.launch {
            privacyRepository.updateSitePermission(host) { existing ->
                existing.copy(
                    camera = camera ?: existing.camera,
                    microphone = microphone ?: existing.microphone,
                    location = location ?: existing.location,
                    popupsAllowed = popupsAllowed ?: existing.popupsAllowed,
                    contentBlockerAllowed = contentBlockerAllowed ?: existing.contentBlockerAllowed,
                )
            }
        }
    }

    fun removeSitePermission(host: String) {
        viewModelScope.launch {
            privacyRepository.removeSitePermission(host)
        }
    }

    private fun handleIncomingMediaPermission(isPrivate: Boolean, request: PermissionRequest) {
        val kinds = buildSet {
            request.resources.forEach { res ->
                when (res) {
                    PermissionRequest.RESOURCE_VIDEO_CAPTURE -> add(SitePermissionKind.CAMERA)
                    PermissionRequest.RESOURCE_AUDIO_CAPTURE -> add(SitePermissionKind.MICROPHONE)
                }
            }
        }
        if (kinds.isEmpty()) {
            request.deny()
            return
        }
        val host = PrivacyBlocker.extractNormalizedHost(request.origin?.toString().orEmpty())
            .ifBlank { _uiState.value.currentHost }
        viewModelScope.launch {
            val saved = privacyRepository.getSitePermission(host)
            val allBlocked = saved != null && kinds.all { kind ->
                when (kind) {
                    SitePermissionKind.CAMERA -> saved.camera == SitePermissionEntity.PERMISSION_BLOCK
                    SitePermissionKind.MICROPHONE -> saved.microphone == SitePermissionEntity.PERMISSION_BLOCK
                    SitePermissionKind.LOCATION -> saved.location == SitePermissionEntity.PERMISSION_BLOCK
                }
            }
            val allAllowed = !isPrivate && saved != null && kinds.all { kind ->
                when (kind) {
                    SitePermissionKind.CAMERA -> saved.camera == SitePermissionEntity.PERMISSION_ALLOW
                    SitePermissionKind.MICROPHONE -> saved.microphone == SitePermissionEntity.PERMISSION_ALLOW
                    SitePermissionKind.LOCATION -> saved.location == SitePermissionEntity.PERMISSION_ALLOW
                }
            }
            if (allBlocked) {
                request.deny()
                return@launch
            }
            if (allAllowed && hasAndroidPermissionsFor(kinds)) {
                grantMediaRequestForKinds(request, kinds)
                return@launch
            }
            enqueuePermissionPrompt(
                PendingSitePermissionRequest(
                    id = UUID.randomUUID().toString(),
                    host = host.ifBlank { "This website" },
                    kinds = kinds,
                    isPrivate = isPrivate,
                ),
                ActivePermissionHandle.Media(request),
            )
        }
    }

    private fun handleIncomingGeolocationPermission(
        isPrivate: Boolean,
        origin: String,
        callback: GeolocationPermissions.Callback,
    ) {
        val host = PrivacyBlocker.extractNormalizedHost(origin).ifBlank { origin }
        val kinds = setOf(SitePermissionKind.LOCATION)
        viewModelScope.launch {
            val saved = privacyRepository.getSitePermission(host)
            if (saved?.location == SitePermissionEntity.PERMISSION_BLOCK) {
                callback.invoke(origin, false, false)
                return@launch
            }
            if (!isPrivate && saved?.location == SitePermissionEntity.PERMISSION_ALLOW && hasAndroidPermissionsFor(kinds)) {
                callback.invoke(origin, true, false)
                return@launch
            }
            enqueuePermissionPrompt(
                PendingSitePermissionRequest(
                    id = UUID.randomUUID().toString(),
                    host = host,
                    kinds = kinds,
                    isPrivate = isPrivate,
                ),
                ActivePermissionHandle.Geo(origin, callback),
            )
        }
    }

    private fun enqueuePermissionPrompt(
        prompt: PendingSitePermissionRequest,
        handle: ActivePermissionHandle,
    ) {
        pendingPermissionHandles[prompt.id] = handle
        if (_uiState.value.pendingSitePermission == null) {
            _uiState.update { it.copy(pendingSitePermission = prompt) }
        } else {
            pendingPermissionQueue.addLast(prompt)
        }
    }

    fun resolvePendingPermission(
        allow: Boolean,
        rememberForSite: Boolean,
        androidPermissionsGranted: Boolean = true,
    ) {
        val prompt = _uiState.value.pendingSitePermission ?: return
        val handle = pendingPermissionHandles.remove(prompt.id)
        val effectiveAllow = allow && androidPermissionsGranted

        when (handle) {
            is ActivePermissionHandle.Media -> {
                if (effectiveAllow) {
                    grantMediaRequestForKinds(handle.request, prompt.kinds)
                } else {
                    runCatching { handle.request.deny() }
                }
            }
            is ActivePermissionHandle.Geo -> {
                runCatching { handle.callback.invoke(handle.origin, effectiveAllow, false) }
            }
            null -> Unit
        }

        if (rememberForSite && !prompt.isPrivate && prompt.host.isNotBlank()) {
            val value = if (allow) {
                SitePermissionEntity.PERMISSION_ALLOW
            } else {
                SitePermissionEntity.PERMISSION_BLOCK
            }
            viewModelScope.launch {
                privacyRepository.updateSitePermission(prompt.host) { existing ->
                    existing.copy(
                        camera = if (SitePermissionKind.CAMERA in prompt.kinds) value else existing.camera,
                        microphone = if (SitePermissionKind.MICROPHONE in prompt.kinds) value else existing.microphone,
                        location = if (SitePermissionKind.LOCATION in prompt.kinds) value else existing.location,
                    )
                }
            }
        }

        if (allow && !androidPermissionsGranted) {
            showToast(appContext.getString(R.string.toast_permission_denied))
        }

        val nextPrompt = if (pendingPermissionQueue.isEmpty()) null else pendingPermissionQueue.removeFirst()
        _uiState.update { it.copy(pendingSitePermission = nextPrompt) }
    }

    fun requiredAndroidPermissionsFor(kinds: Set<SitePermissionKind>): Array<String> =
        buildList {
            if (SitePermissionKind.CAMERA in kinds) add(Manifest.permission.CAMERA)
            if (SitePermissionKind.MICROPHONE in kinds) add(Manifest.permission.RECORD_AUDIO)
            if (SitePermissionKind.LOCATION in kinds) {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
        }.toTypedArray()

    private fun hasAndroidPermissionsFor(kinds: Set<SitePermissionKind>): Boolean {
        if (kinds.contains(SitePermissionKind.CAMERA) &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED
        ) return false
        if (kinds.contains(SitePermissionKind.MICROPHONE) &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
        ) return false
        if (kinds.contains(SitePermissionKind.LOCATION)) {
            val fine = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            val coarse = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (!fine && !coarse) return false
        }
        return true
    }

    private fun grantMediaRequestForKinds(request: PermissionRequest, kinds: Set<SitePermissionKind>) {
        val grantedResources = buildList {
            if (SitePermissionKind.CAMERA in kinds && PermissionRequest.RESOURCE_VIDEO_CAPTURE in request.resources) {
                add(PermissionRequest.RESOURCE_VIDEO_CAPTURE)
            }
            if (SitePermissionKind.MICROPHONE in kinds && PermissionRequest.RESOURCE_AUDIO_CAPTURE in request.resources) {
                add(PermissionRequest.RESOURCE_AUDIO_CAPTURE)
            }
        }.toTypedArray()
        runCatching {
            if (grantedResources.isNotEmpty()) {
                request.grant(grantedResources)
            } else {
                request.deny()
            }
        }
    }

    fun clearBrowsingData(
        history: Boolean,
        cookiesAndSiteData: Boolean,
        cacheAndFormData: Boolean,
        offlinePages: Boolean,
        privacyStats: Boolean,
        sitePermissions: Boolean = false,
    ) {
        if (!history && !cookiesAndSiteData && !cacheAndFormData && !offlinePages && !privacyStats && !sitePermissions) {
            return
        }
        _uiState.update { it.copy(isClearDataOpen = false) }
        viewModelScope.launch {
            if (history) {
                libraryRepository.clearHistory()
            }
            if (offlinePages) {
                libraryRepository.clearOfflinePages()
            }
            if (privacyStats) {
                privacyRepository.clearPrivacyReport()
                _uiState.update { it.copy(privateSessionBlockedCount = 0) }
            }
            if (sitePermissions) {
                privacyRepository.clearAllSitePermissions()
            }
        }
        if (cookiesAndSiteData || cacheAndFormData) {
            webViewManager.clearAllBrowserData(
                clearCookiesAndStorage = cookiesAndSiteData,
                clearCacheAndForms = cacheAndFormData,
            ) {
                showToast(appContext.getString(R.string.toast_data_cleared))
            }
        } else {
            showToast(appContext.getString(R.string.toast_data_cleared))
        }
    }

    fun dismissToast() {
        toastClearJob?.cancel()
        _uiState.update { it.copy(statusToast = null) }
    }

    private fun showToast(message: String) {
        toastClearJob?.cancel()
        _uiState.update { it.copy(statusToast = message) }
        toastClearJob = viewModelScope.launch {
            delay(2_600L)
            _uiState.update { it.copy(statusToast = null) }
        }
    }

    fun cycleThemeMode() {
        appearancePreferences.cycleThemeMode()
    }

    fun setThemeMode(mode: ThemeMode) {
        appearancePreferences.setThemeMode(mode)
    }

    fun dismissSlowPageBanner() {
        _uiState.update { it.copy(isSlowPage = false) }
    }

    fun onHostPause() {
        val activeId = _uiState.value.activeTabId
        if (!_uiState.value.isPrivateMode && activeId != null) {
            // Avoid view.draw() while the window surface is tearing down to reduce renderer crash risk.
            persistScrollForTab(activeId)
        }
        if (_uiState.value.privacySettings.privateLockEnabled && _uiState.value.privateTabs.isNotEmpty()) {
            privateSessionUnlocked = false
            if (_uiState.value.isPrivateMode) {
                _uiState.update { it.copy(isPrivateLocked = true) }
            }
        }
        saveAllTabStatesAsync()
        webViewManager.onPause()
    }

    fun onHostResume() {
        webViewManager.onResume()
        webViewManager.updateRendererPriorities(
            if (_uiState.value.isTabGridOpen) null else _uiState.value.currentActiveTabId,
        )
        _uiState.update { it.copy(isOnline = connectivityMonitor.checkCurrentConnectivity()) }
    }

    private fun saveTabBundleSync(tabId: String) {
        if (isPrivateTabId(tabId)) return
        val bundle = webViewManager.saveState(tabId) ?: return
        viewModelScope.launch {
            sessionRepository.saveWebState(tabId, bundle)
        }
    }

    private fun saveAllTabStatesAsync() {
        val snapshot = _uiState.value.tabs.toList()
        val bundles = snapshot.mapNotNull { tab ->
            val bundle = webViewManager.saveState(tab.id) ?: return@mapNotNull null
            Triple(tab, bundle, webViewManager.currentScrollY(tab.id))
        }
        viewModelScope.launch {
            bundles.forEach { (tab, bundle, scrollY) ->
                val saved = sessionRepository.saveWebState(tab.id, bundle)
                sessionRepository.updateScrollPosition(tab.id, scrollY)
                if (saved && !tab.hasHistoryState) {
                    sessionRepository.updatePageMeta(tab.id, tab.url, tab.title, hasHistoryState = true)
                }
            }
        }
    }

    private fun persistScrollForTab(tabId: String) {
        if (isPrivateTabId(tabId)) return
        val scrollY = webViewManager.currentScrollY(tabId)
        viewModelScope.launch {
            sessionRepository.updateScrollPosition(tabId, scrollY)
        }
    }

    private fun captureThumbnailSyncAndSave(tabId: String) {
        if (isPrivateTabId(tabId)) return
        webViewManager.captureThumbnailAsync(tabId) { bitmap ->
            if (bitmap == null) return@captureThumbnailAsync
            viewModelScope.launch {
                try {
                    if (sessionRepository.saveThumbnail(tabId, bitmap)) {
                        _uiState.update { it.copy(thumbnailsVersion = it.thumbnailsVersion + 1) }
                    }
                } finally {
                    if (!bitmap.isRecycled) bitmap.recycle()
                }
            }
        }
    }

    private suspend fun captureThumbnailAsync(tabId: String) {
        if (isPrivateTabId(tabId)) return
        // Let Chromium complete its initial frame before requesting a compositor copy.
        delay(350L)
        if (_uiState.value.currentActiveTabId != tabId || _uiState.value.pageError != null) return
        captureThumbnailSyncAndSave(tabId)
    }

    private fun updateTabMetaLocalAndDb(tabId: String, url: String, title: String?) {
        if (isPrivateTabId(tabId)) {
            updatePrivateTabLocal(tabId) { current ->
                val nextTitle = title?.takeIf { it.isNotBlank() } ?: current.title
                current.copy(url = url, title = nextTitle)
            }
            return
        }
        val current = _uiState.value.tabs.firstOrNull { it.id == tabId } ?: return
        val nextTitle = title?.takeIf { it.isNotBlank() } ?: current.title
        viewModelScope.launch {
            sessionRepository.updatePageMeta(
                tabId = tabId,
                url = url,
                title = nextTitle,
                hasHistoryState = current.hasHistoryState,
            )
        }
    }

    private fun isPrivateTabId(tabId: String): Boolean =
        _uiState.value.privateTabs.any { it.id == tabId }

    private fun findAnyTab(tabId: String): TabEntity? =
        _uiState.value.privateTabs.firstOrNull { it.id == tabId }
            ?: _uiState.value.tabs.firstOrNull { it.id == tabId }

    private fun updatePrivateTabLocal(tabId: String, transform: (TabEntity) -> TabEntity) {
        _uiState.update { state ->
            state.copy(
                privateTabs = state.privateTabs.map { if (it.id == tabId) transform(it) else it },
            )
        }
    }

    private fun restartSlowPageWatchdog(tabId: String) {
        slowPageJob?.cancel()
        slowPageJob = viewModelScope.launch {
            delay(SLOW_PAGE_THRESHOLD_MS)
            if (tabId == _uiState.value.currentActiveTabId && _uiState.value.isLoading) {
                _uiState.update { it.copy(isSlowPage = true) }
            }
        }
    }

    private fun showUndoBanner(undo: ClosedTabUndo) {
        undoClearJob?.cancel()
        _uiState.update { it.copy(recentlyClosed = undo) }
        undoClearJob = viewModelScope.launch {
            delay(UNDO_TIMEOUT_MS)
            dismissUndoBanner()
        }
    }

    private fun createTabEntity(
        sortOrder: Int,
        isActive: Boolean,
        groupId: String = TabGroupEntity.DEFAULT_GROUP_ID,
        url: String = "",
        title: String = "",
        profileId: String = _uiState.value.activeProfileId,
    ): TabEntity = TabEntity(
        id = UUID.randomUUID().toString(),
        url = url,
        title = title,
        isActive = isActive,
        sortOrder = sortOrder,
        scrollY = 0,
        updatedAt = System.currentTimeMillis(),
        hasHistoryState = false,
        groupId = groupId,
        isPinned = false,
        profileId = profileId,
    )

    // --- Phase 5: Reader, Speech, Find, Translate, Desktop, Zoom, Downloads, Shortcuts, Profiles, Autofill, Settings ---

    private fun observePhase5() {
        viewModelScope.launch {
            browserPreferences.settings.collect { settings ->
                webViewManager.updateGeneralDefaults(settings)
                _uiState.update {
                    it.copy(
                        generalSettings = settings,
                        activeProfileId = settings.activeProfileId,
                    )
                }
            }
        }
        viewModelScope.launch {
            speechHelper.state.collect { speech ->
                _uiState.update { it.copy(speechState = speech) }
                speech.error?.let { msg -> showToast(msg) }
            }
        }
        viewModelScope.launch {
            SegmentedDownloadService.progressFlow.collect { map ->
                val pairMap = map.mapValues { (_, p) -> p.downloadedBytes to p.totalBytes }
                _uiState.update {
                    it.copy(
                        downloadLiveProgress = map,
                        downloadProgressBytes = pairMap,
                    )
                }
            }
        }
        val repo = phase5Repository ?: return
        viewModelScope.launch {
            repo.ensureDefaultProfileExists()
        }
        viewModelScope.launch {
            repo.downloadsFlow.collect { items ->
                _uiState.update { it.copy(downloads = items) }
            }
        }
        viewModelScope.launch {
            repo.profilesFlow.collect { profiles ->
                _uiState.update { it.copy(profiles = profiles) }
            }
        }
        loginObserveJob?.cancel()
        loginObserveJob = viewModelScope.launch {
            repo.savedLoginsFlow.collect { list ->
                _uiState.update { it.copy(savedLogins = list) }
            }
        }
    }

    fun openReaderMode() {
        val activeTab = _uiState.value.activeTab ?: return
        if (activeTab.isBlank) return
        _uiState.update {
            it.copy(
                isPageActionsOpen = false,
                isReaderOpen = true,
                isReaderLoading = true,
                readerArticle = null,
            )
        }
        webViewManager.extractReaderArticle(activeTab.id) { article ->
            if (article == null) {
                _uiState.update { it.copy(isReaderOpen = false, isReaderLoading = false) }
                showToast(appContext.getString(R.string.toast_reader_unavailable))
            } else {
                _uiState.update { it.copy(isReaderLoading = false, readerArticle = article) }
            }
        }
    }

    fun closeReaderMode() {
        _uiState.update { it.copy(isReaderOpen = false, isReaderLoading = false) }
    }

    fun setReaderFont(font: ReaderFont) = browserPreferences.setReaderFont(font)

    fun setReaderTheme(theme: ReaderTheme) = browserPreferences.setReaderTheme(theme)

    fun adjustReaderFontScale(delta: Float) {
        val next = (_uiState.value.generalSettings.readerFontScale + delta).coerceIn(0.85f, 1.6f)
        browserPreferences.setReaderFontScale(next)
    }

    fun listenToCurrentPage() {
        val state = _uiState.value
        val activeTab = state.activeTab ?: return
        val rate = state.generalSettings.speechRate
        _uiState.update { it.copy(isPageActionsOpen = false) }

        val existingArticle = state.readerArticle
        if (state.isReaderOpen && existingArticle != null) {
            val text = existingArticle.fullSpeechText
            if (text.isBlank()) {
                showToast(appContext.getString(R.string.toast_listen_unavailable))
            } else {
                speechHelper.speak(existingArticle.title, text, rate)
            }
            return
        }

        if (activeTab.isBlank) return
        webViewManager.extractReaderArticle(activeTab.id) { article ->
            val speechText = article?.fullSpeechText.orEmpty()
            if (speechText.isBlank()) {
                showToast(appContext.getString(R.string.toast_listen_unavailable))
            } else {
                speechHelper.speak(article?.title ?: activeTab.title, speechText, rate)
            }
        }
    }

    fun toggleSpeechPlayPause() {
        if (_uiState.value.speechState.isPlaying) {
            speechHelper.pause()
        } else {
            speechHelper.resume()
        }
    }

    fun setSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.6f, 2.0f)
        browserPreferences.setSpeechRate(clamped)
        speechHelper.setRate(clamped)
    }

    fun stopSpeech() = speechHelper.stop()

    fun openFindInPage() {
        _uiState.update {
            it.copy(
                isPageActionsOpen = false,
                isFindInPageOpen = true,
                findQuery = "",
                findActiveMatch = 0,
                findTotalMatches = 0,
            )
        }
    }

    fun updateFindQuery(query: String) {
        _uiState.update { it.copy(findQuery = query) }
        val activeId = _uiState.value.currentActiveTabId ?: return
        webViewManager.findInPage(activeId, query)
    }

    fun findNextMatch(forward: Boolean) {
        val activeId = _uiState.value.currentActiveTabId ?: return
        webViewManager.findNext(activeId, forward)
    }

    fun closeFindInPage() {
        _uiState.value.currentActiveTabId?.let { webViewManager.clearFindInPage(it) }
        _uiState.update {
            it.copy(
                isFindInPageOpen = false,
                findQuery = "",
                findActiveMatch = 0,
                findTotalMatches = 0,
            )
        }
    }

    fun openTranslateSheet() {
        val activeTab = _uiState.value.activeTab ?: return
        if (activeTab.isBlank || UrlResolver.isOfflineFile(activeTab.url)) {
            showToast(appContext.getString(R.string.toast_translate_unavailable))
            return
        }
        _uiState.update { it.copy(isPageActionsOpen = false, isTranslateSheetOpen = true) }
    }

    fun closeTranslateSheet() {
        _uiState.update { it.copy(isTranslateSheetOpen = false) }
    }

    fun translateCurrentPage(languageCode: String) {
        val activeTab = _uiState.value.activeTab ?: return
        val translatedUrl = TranslateHelper.buildTranslateUrl(activeTab.url, languageCode)
        _uiState.update { it.copy(isTranslateSheetOpen = false, isReaderOpen = false) }
        if (translatedUrl == null) {
            showToast(appContext.getString(R.string.toast_translate_unavailable))
            return
        }
        submitAddress(translatedUrl)
    }

    fun toggleDesktopSiteForActiveTab() {
        val activeTab = _uiState.value.activeTab ?: return
        val next = !webViewManager.isDesktopMode(activeTab.id)
        webViewManager.setDesktopMode(activeTab.id, next)
        val host = PrivacyRepository.normalizeHost(activeTab.url)
        if (host.isNotBlank() && !_uiState.value.isPrivateMode) {
            viewModelScope.launch {
                privacyRepository.updateSitePermission(host) { it.copy(desktopSite = next) }
            }
        }
        _uiState.update {
            it.copy(
                isDesktopSiteActive = next,
                isPageActionsOpen = false,
                isPageMenuSheetOpen = false,
            )
        }
        showToast(
            appContext.getString(
                if (next) R.string.toast_desktop_site_on else R.string.toast_desktop_site_off,
            ),
        )
    }

    fun setDesktopSiteDefault(enabled: Boolean) {
        browserPreferences.setDesktopSiteByDefault(enabled)
    }

    fun setJavaScriptEnabled(enabled: Boolean) {
        browserPreferences.setJavaScriptEnabled(enabled)
    }

    fun setOpenExternalAppsEnabled(enabled: Boolean) {
        browserPreferences.setOpenExternalAppsEnabled(enabled)
    }

    fun setLiquidGlassIntensity(intensity: Float) {
        browserPreferences.setLiquidGlassIntensity(intensity)
    }

    fun setReduceTransparency(enabled: Boolean) {
        browserPreferences.setReduceTransparency(enabled)
    }

    fun setIncreaseContrast(enabled: Boolean) {
        browserPreferences.setIncreaseContrast(enabled)
    }

    fun setDefaultTextZoom(percent: Int) {
        val clamped = percent.coerceIn(BrowserPreferences.MIN_TEXT_ZOOM, BrowserPreferences.MAX_TEXT_ZOOM)
        browserPreferences.setDefaultTextZoom(clamped)
        _uiState.value.currentActiveTabId?.let { activeId ->
            webViewManager.setTextZoom(activeId, clamped)
        }
        _uiState.update { it.copy(activeTextZoomPercent = clamped) }
    }

    fun adjustTextZoom(deltaPercent: Int) {
        val activeId = _uiState.value.currentActiveTabId ?: return
        val current = webViewManager.textZoomPercent(activeId)
        val next = (current + deltaPercent).coerceIn(BrowserPreferences.MIN_TEXT_ZOOM, BrowserPreferences.MAX_TEXT_ZOOM)
        webViewManager.setTextZoom(activeId, next)
        _uiState.update { it.copy(activeTextZoomPercent = next) }
    }

    fun resetTextZoom() {
        val activeId = _uiState.value.currentActiveTabId ?: return
        webViewManager.setTextZoom(activeId, 100)
        _uiState.update { it.copy(activeTextZoomPercent = 100) }
    }

    fun setSearchEngine(engine: SearchEngine) {
        browserPreferences.setSearchEngine(engine)
        val activeProfile = _uiState.value.activeProfile ?: return
        viewModelScope.launch {
            phase5Repository?.updateProfile(
                id = activeProfile.id,
                name = activeProfile.name,
                colorKey = activeProfile.colorKey,
                searchEngine = engine,
            )
        }
    }

    fun pinCurrentPageToHomeScreen() {
        val activeTab = _uiState.value.activeTab ?: return
        _uiState.update { it.copy(isPageActionsOpen = false) }
        val pinned = HomeShortcutHelper.pinShortcutToHomeScreen(appContext, activeTab.url, activeTab.title)
        showToast(
            appContext.getString(
                if (pinned) R.string.toast_shortcut_requested else R.string.toast_shortcut_unsupported,
            ),
        )
    }

    fun openExternalLaunchUrl(url: String) {
        if (!HomeShortcutHelper.isSafeWebUrl(url)) return
        if (_uiState.value.isRestoring) {
            pendingExternalLaunchUrl = url
            return
        }
        createNewTab(openAddressEditor = false, initialUrl = url)
    }

    private fun handleDownloadRequest(
        isPrivate: Boolean,
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?,
        referer: String? = null,
    ) {
        val isHttp = url.startsWith("https://", ignoreCase = true) ||
            url.startsWith("http://", ignoreCase = true)
        if (!isHttp) {
            showToast(appContext.getString(R.string.toast_download_failed))
            return
        }
        val guessed = runCatching {
            android.webkit.URLUtil.guessFileName(url, contentDisposition, mimeType)
        }.getOrNull()
        val fileName = DownloadHelper.sanitizeFileName(guessed)
        val safeMime = DownloadHelper.resolveMimeType(fileName, mimeType)
        val downloadId = UUID.randomUUID().toString()
        showToast(appContext.getString(R.string.toast_download_started, fileName))

        if (!isPrivate) {
            viewModelScope.launch {
                val entity = DownloadEntity(
                    id = downloadId,
                    systemDownloadId = -1L,
                    url = url,
                    fileName = fileName,
                    mimeType = safeMime,
                    status = DownloadEntity.STATUS_RUNNING,
                )
                phase5Repository?.upsertDownload(entity)
                SegmentedDownloadService.startDownload(
                    context = appContext,
                    id = entity.id,
                    url = entity.url,
                    fileName = entity.fileName,
                    mimeType = entity.mimeType,
                    userAgent = userAgent,
                    referer = referer,
                    isPrivate = false,
                )
            }
        } else {
            SegmentedDownloadService.startDownload(
                context = appContext,
                id = downloadId,
                url = url,
                fileName = fileName,
                mimeType = safeMime,
                userAgent = userAgent,
                referer = referer,
                isPrivate = true,
            )
        }
    }

    private fun handleBlobOrDataDownload(
        isPrivate: Boolean,
        dataUrl: String,
        suggestedName: String,
        mimeType: String?,
    ) {
        val safeName = DownloadHelper.sanitizeFileName(suggestedName)
        val downloadId = UUID.randomUUID().toString()
        showToast(appContext.getString(R.string.toast_download_started, safeName))
        viewModelScope.launch {
            val result = SegmentedDownloadEngine.saveDataUrl(
                context = appContext,
                downloadId = downloadId,
                dataUrl = dataUrl,
                suggestedName = safeName,
            )
            result.onSuccess { (uri, size, resolvedMime) ->
                if (!isPrivate) {
                    phase5Repository?.upsertDownload(
                        DownloadEntity(
                            id = downloadId,
                            systemDownloadId = -1L,
                            url = "blob://saved",
                            fileName = safeName,
                            mimeType = mimeType?.takeIf { it.isNotBlank() } ?: resolvedMime,
                            sizeBytes = size,
                            status = DownloadEntity.STATUS_COMPLETED,
                            localUri = uri.toString(),
                        ),
                    )
                }
                showToast("$safeName saved")
            }.onFailure {
                showToast(appContext.getString(R.string.toast_download_failed))
            }
        }
    }

    fun pauseDownload(id: String) {
        SegmentedDownloadService.pauseDownload(appContext, id)
    }

    fun resumeDownload(item: DownloadEntity) {
        SegmentedDownloadService.resumeDownload(appContext, item)
    }

    fun cancelDownload(item: DownloadEntity) {
        SegmentedDownloadService.cancelDownload(appContext, item.id, item.fileName)
        viewModelScope.launch { phase5Repository?.deleteDownload(item.id) }
    }

    fun openDownloadsSheet() {
        _uiState.update {
            it.copy(
                isSettingsSheetOpen = false,
                isPageActionsOpen = false,
                isDownloadsSheetOpen = true,
            )
        }
        refreshDownloadStatuses()
    }

    fun closeDownloadsSheet() {
        _uiState.update { it.copy(isDownloadsSheetOpen = false) }
    }

    fun refreshDownloadStatuses() {
        val repo = phase5Repository ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val running = repo.getRunningDownloads()
            running.forEach { item ->
                if (item.systemDownloadId >= 0L) {
                    val snap = DownloadHelper.queryStatus(appContext, item.systemDownloadId)
                    if (snap != null && (snap.status != item.status || snap.totalBytes != item.sizeBytes || snap.localUri != item.localUri)) {
                        repo.updateDownloadStatus(item.id, snap.status, snap.totalBytes, snap.localUri)
                    }
                }
            }
        }
    }

    fun deleteDownloadRecord(id: String) {
        val existing = _uiState.value.downloads.firstOrNull { it.id == id }
        if (existing != null) {
            SegmentedDownloadEngine.deleteFiles(appContext, existing.id, existing.fileName)
        }
        SegmentedDownloadService.clearProgress(id)
        viewModelScope.launch { phase5Repository?.deleteDownload(id) }
    }

    fun clearDownloadRecords() {
        _uiState.value.downloads.forEach { item ->
            SegmentedDownloadEngine.deleteFiles(appContext, item.id, item.fileName)
            SegmentedDownloadService.clearProgress(item.id)
        }
        viewModelScope.launch { phase5Repository?.clearDownloads() }
    }

    fun openProfilesSheet() {
        _uiState.update {
            it.copy(
                isSettingsSheetOpen = false,
                isProfilesSheetOpen = true,
            )
        }
    }

    fun closeProfilesSheet() {
        _uiState.update { it.copy(isProfilesSheetOpen = false) }
    }

    fun createProfile(name: String, colorKey: String, engine: SearchEngine) {
        val repo = phase5Repository ?: return
        viewModelScope.launch {
            val profile = repo.createProfile(
                name = name,
                colorKey = colorKey,
                searchEngine = engine,
            ) ?: return@launch
            switchToProfileInternal(profile)
            showToast(appContext.getString(R.string.toast_profile_switched, profile.name))
        }
    }

    fun switchProfile(profileId: String) {
        val profile = _uiState.value.profiles.firstOrNull { it.id == profileId } ?: return
        viewModelScope.launch {
            switchToProfileInternal(profile)
            _uiState.update { it.copy(isProfilesSheetOpen = false) }
            showToast(appContext.getString(R.string.toast_profile_switched, profile.name))
        }
    }

    private suspend fun switchToProfileInternal(profile: BrowserProfileEntity) {
        _uiState.value.activeTabId?.let { saveTabBundleSync(it) }
        browserPreferences.setActiveProfileId(profile.id)
        browserPreferences.setSearchEngine(SearchEngine.fromId(profile.searchEngineId))

        val existingTabs = sessionRepository.getAllTabs().filter { it.profileId == profile.id }
        val existingGroups = _uiState.value.groups.filter { it.profileId == profile.id }
        val targetGroupId = existingGroups.firstOrNull()?.id ?: if (profile.id == BrowserProfileEntity.DEFAULT_PROFILE_ID) {
            TabGroupEntity.DEFAULT_GROUP_ID
        } else {
            val newGroup = TabGroupEntity(
                id = "grp_${profile.id}",
                name = profile.name,
                sortOrder = 0,
                isActive = true,
                profileId = profile.id,
            )
            sessionRepository.createGroup(newGroup)
            newGroup.id
        }
        val targetTabId = existingTabs.firstOrNull { it.isActive }?.id ?: existingTabs.firstOrNull()?.id ?: run {
            val blank = createTabEntity(
                sortOrder = 0,
                isActive = true,
                groupId = targetGroupId,
                profileId = profile.id,
            )
            sessionRepository.saveNewActiveTab(blank)
            blank.id
        }
        _uiState.update {
            it.copy(
                activeProfileId = profile.id,
                activeGroupId = targetGroupId,
                activeTabId = targetTabId,
                isPrivateMode = false,
                isTabGridOpen = false,
                isReaderOpen = false,
                isFindInPageOpen = false,
                activeTextZoomPercent = webViewManager.textZoomPercent(targetTabId),
                isDesktopSiteActive = webViewManager.isDesktopMode(targetTabId),
            )
        }
    }

    fun deleteProfile(profileId: String) {
        if (profileId == BrowserProfileEntity.DEFAULT_PROFILE_ID) return
        val repo = phase5Repository ?: return
        viewModelScope.launch {
            val tabsToDestroy = sessionRepository.getAllTabs().filter { it.profileId == profileId }
            tabsToDestroy.forEach { webViewManager.destroyTab(it.id) }
            val deleted = repo.deleteProfileCascade(profileId)
            if (deleted) {
                repo.ensureDefaultProfileExists()
                val fallback = _uiState.value.profiles.firstOrNull { it.isDefault }
                    ?: BrowserProfileEntity(
                        id = BrowserProfileEntity.DEFAULT_PROFILE_ID,
                        name = BrowserProfileEntity.DEFAULT_PROFILE_NAME,
                        isDefault = true,
                    )
                switchToProfileInternal(fallback)
            }
        }
    }

    fun openAutofillSheet() {
        _uiState.update {
            it.copy(
                isSettingsSheetOpen = false,
                isPageActionsOpen = false,
                isAutofillSheetOpen = true,
            )
        }
    }

    fun closeAutofillSheet() {
        _uiState.update { it.copy(isAutofillSheetOpen = false) }
    }

    fun saveAutofillLogin(host: String, username: String, password: String) {
        val repo = phase5Repository ?: return
        viewModelScope.launch {
            val saved = repo.saveLogin(
                profileId = _uiState.value.activeProfileId,
                rawHost = host,
                username = username,
                plaintextPassword = password,
            )
            showToast(
                appContext.getString(
                    if (saved) R.string.toast_login_saved else R.string.toast_login_save_failed,
                ),
            )
        }
    }

    fun deleteAutofillLogin(id: String) {
        viewModelScope.launch { phase5Repository?.deleteLogin(id) }
    }

    fun autofillLoginOnActivePage(login: SavedLoginEntity) {
        val activeTab = _uiState.value.activeTab ?: return
        if (!UrlResolver.isSecure(activeTab.url)) {
            showToast(appContext.getString(R.string.toast_autofill_requires_https))
            return
        }
        val activeHost = PrivacyRepository.normalizeHost(activeTab.url)
        if (activeHost != login.host && !activeHost.endsWith(".${login.host}")) {
            showToast(appContext.getString(R.string.toast_autofill_host_mismatch))
            return
        }
        viewModelScope.launch {
            val password = phase5Repository?.decryptPassword(login)
            if (password == null) {
                showToast(appContext.getString(R.string.toast_login_decrypt_failed))
                return@launch
            }
            webViewManager.fillCredentials(activeTab.id, login.username, password) { filled ->
                _uiState.update { it.copy(isAutofillSheetOpen = false) }
                showToast(
                    appContext.getString(
                        if (filled) R.string.toast_autofill_filled else R.string.toast_autofill_no_fields,
                    ),
                )
            }
        }
    }

    fun openSettingsSheet() {
        _uiState.update {
            it.copy(
                isPageActionsOpen = false,
                isTabGridOpen = false,
                isSettingsSheetOpen = true,
            )
        }
    }

    fun closeSettingsSheet() {
        _uiState.update { it.copy(isSettingsSheetOpen = false) }
    }

    // --- Noiruse iOS 26 Liquid Glass Menus & Features ---

    fun openMoreMenu() {
        _uiState.update {
            it.copy(
                isMoreMenuOpen = true,
                isQuickPageMenuOpen = false,
                isAddressEditing = false,
            )
        }
    }

    fun closeMoreMenu() {
        _uiState.update { it.copy(isMoreMenuOpen = false) }
    }

    fun openQuickPageMenu() {
        val host = PrivacyRepository.normalizeHost(_uiState.value.activeTab?.url.orEmpty())
        if (host.isNotBlank()) {
            refreshHiddenSelectorsForHost(host)
        }
        _uiState.update {
            it.copy(
                isQuickPageMenuOpen = true,
                isMoreMenuOpen = false,
                isAddressEditing = false,
            )
        }
    }

    fun closeQuickPageMenu() {
        _uiState.update { it.copy(isQuickPageMenuOpen = false) }
    }

    fun openPageMenuSheet() {
        _uiState.update {
            it.copy(
                isQuickPageMenuOpen = false,
                isMoreMenuOpen = false,
                isPageMenuSheetOpen = true,
            )
        }
    }

    fun closePageMenuSheet() {
        _uiState.update { it.copy(isPageMenuSheetOpen = false) }
    }

    fun openAddBookmarkToDialog() {
        if (_uiState.value.isOnStartPage) return
        _uiState.update {
            it.copy(
                isMoreMenuOpen = false,
                isPageMenuSheetOpen = false,
                isAddBookmarkToOpen = true,
            )
        }
    }

    fun closeAddBookmarkToDialog() {
        _uiState.update { it.copy(isAddBookmarkToOpen = false) }
    }

    fun saveBookmarkToFolder(folder: String, isFavorite: Boolean) {
        val tab = _uiState.value.activeTab ?: return
        _uiState.update { it.copy(isAddBookmarkToOpen = false) }
        if (tab.isBlank || UrlResolver.isOfflineFile(tab.url)) return
        viewModelScope.launch {
            if (folder == "Reading List") {
                libraryRepository.addToReadingList(tab.url, tab.title)
                showToast(appContext.getString(R.string.toast_reading_added))
            } else {
                libraryRepository.saveBookmark(
                    url = tab.url,
                    title = tab.title,
                    isFavorite = isFavorite,
                    profileId = _uiState.value.activeProfileId,
                    folder = folder,
                )
                showToast(appContext.getString(R.string.toast_bookmark_added))
            }
        }
    }

    fun hideToolbarManually() {
        _uiState.update {
            it.copy(
                isPageMenuSheetOpen = false,
                isQuickPageMenuOpen = false,
                isMoreMenuOpen = false,
                isToolbarManuallyHidden = true,
                isBarCompact = true,
            )
        }
        showToast(appContext.getString(R.string.toast_toolbar_hidden))
    }

    fun showToolbarManually() {
        _uiState.update { it.copy(isToolbarManuallyHidden = false, isBarCompact = false) }
    }

    fun openConnectionSecurity() {
        val activeTab = _uiState.value.activeTab ?: return
        val info = webViewManager.inspectConnectionSecurity(activeTab.id, activeTab.url)
        _uiState.update {
            it.copy(
                isPageMenuSheetOpen = false,
                isConnectionSecurityOpen = true,
                connectionSecurityInfo = info,
            )
        }
    }

    fun closeConnectionSecurity() {
        _uiState.update { it.copy(isConnectionSecurityOpen = false) }
    }

    fun openReportIssue() {
        _uiState.update {
            it.copy(
                isPageMenuSheetOpen = false,
                isReportIssueOpen = true,
            )
        }
    }

    fun closeReportIssue() {
        _uiState.update { it.copy(isReportIssueOpen = false) }
    }

    fun buildWebsiteIssueReport(note: String): String {
        val tab = _uiState.value.activeTab
        val url = tab?.url.orEmpty()
        val host = PrivacyRepository.normalizeHost(url)
        val blocked = _uiState.value.currentPageTrackersBlocked
        return buildString {
            appendLine("Noiruse — Website Issue Report")
            appendLine("URL: $url")
            appendLine("Host: $host")
            appendLine("Trackers blocked on page: $blocked")
            appendLine("Desktop mode: ${_uiState.value.isDesktopSiteActive}")
            if (note.isNotBlank()) {
                appendLine("Note: ${note.trim()}")
            }
        }
    }

    fun printCurrentPage(hostContext: Context) {
        val activeTab = _uiState.value.activeTab ?: return
        _uiState.update { it.copy(isPageMenuSheetOpen = false) }
        val ok = webViewManager.printTab(hostContext, activeTab.id, activeTab.title)
        if (!ok) {
            showToast(appContext.getString(R.string.toast_print_unavailable))
        }
    }

    fun toggleAutoReaderForHost(host: String, enabled: Boolean) {
        val clean = PrivacyRepository.normalizeHost(host)
        if (clean.isBlank()) return
        viewModelScope.launch {
            privacyRepository.updateSitePermission(clean) { it.copy(autoReader = enabled) }
        }
    }

    fun toggleDesktopSiteForHost(host: String, enabled: Boolean) {
        val activeTab = _uiState.value.activeTab
        val clean = PrivacyRepository.normalizeHost(host)
        if (clean.isBlank()) {
            toggleDesktopSiteForActiveTab()
            return
        }
        if (!_uiState.value.isPrivateMode) {
            viewModelScope.launch {
                privacyRepository.updateSitePermission(clean) { it.copy(desktopSite = enabled) }
            }
        }
        if (activeTab != null && PrivacyRepository.normalizeHost(activeTab.url) == clean) {
            webViewManager.setDesktopMode(activeTab.id, enabled)
            _uiState.update { it.copy(isDesktopSiteActive = enabled) }
            showToast(
                appContext.getString(
                    if (enabled) R.string.toast_desktop_site_on else R.string.toast_desktop_site_off,
                ),
            )
        }
    }

    // --- Hide Distracting Items ---

    fun startHideMode() {
        val activeTab = _uiState.value.activeTab ?: return
        if (activeTab.isBlank) return
        val host = PrivacyRepository.normalizeHost(activeTab.url)
        refreshHiddenSelectorsForHost(host)
        _uiState.update {
            it.copy(
                isQuickPageMenuOpen = false,
                isPageMenuSheetOpen = false,
                isHideModeActive = true,
            )
        }
        webViewManager.setHidePickerEnabled(activeTab.id, true)
    }

    fun stopHideMode() {
        _uiState.value.currentActiveTabId?.let { webViewManager.setHidePickerEnabled(it, false) }
        _uiState.update { it.copy(isHideModeActive = false) }
    }

    private fun recordHiddenElement(tabId: String, url: String, selector: String) {
        val host = PrivacyRepository.normalizeHost(url)
        if (host.isBlank() || selector.isBlank()) return
        val stack = hiddenUndoStack.getOrPut(host) { ArrayDeque() }
        stack.addLast(selector)
        viewModelScope.launch {
            if (!_uiState.value.isPrivateMode) {
                hiddenElementDao?.upsert(
                    HiddenElementEntity(
                        id = UUID.randomUUID().toString(),
                        host = host,
                        selector = selector,
                    ),
                )
            }
            val updated = _uiState.value.hiddenSelectorsForCurrentHost + selector
            _uiState.update { it.copy(hiddenSelectorsForCurrentHost = updated.distinct()) }
            webViewManager.applyHiddenSelectors(tabId, updated.distinct())
            showToast(appContext.getString(R.string.toast_element_hidden))
        }
    }

    fun undoLastHiddenElement() {
        val activeTab = _uiState.value.activeTab ?: return
        val host = PrivacyRepository.normalizeHost(activeTab.url)
        if (host.isBlank()) return
        val last = hiddenUndoStack[host]?.removeLastOrNull()
            ?: _uiState.value.hiddenSelectorsForCurrentHost.lastOrNull()
            ?: return
        viewModelScope.launch {
            hiddenElementDao?.deleteByHostAndSelector(host, last)
            val remaining = _uiState.value.hiddenSelectorsForCurrentHost.filterNot { it == last }
            _uiState.update { it.copy(hiddenSelectorsForCurrentHost = remaining) }
            webViewManager.applyHiddenSelectors(activeTab.id, remaining)
            showToast(appContext.getString(R.string.toast_hidden_restored))
        }
    }

    fun resetHiddenElementsForCurrentHost() {
        val activeTab = _uiState.value.activeTab ?: return
        val host = PrivacyRepository.normalizeHost(activeTab.url)
        if (host.isBlank()) return
        hiddenUndoStack[host]?.clear()
        viewModelScope.launch {
            hiddenElementDao?.clearForHost(host)
            _uiState.update { it.copy(hiddenSelectorsForCurrentHost = emptyList()) }
            webViewManager.applyHiddenSelectors(activeTab.id, emptyList())
            showToast(appContext.getString(R.string.toast_hidden_restored))
        }
    }

    private fun refreshHiddenSelectorsForHost(host: String) {
        viewModelScope.launch {
            val saved = hiddenElementDao?.getForHost(host)?.map { it.selector }.orEmpty()
            _uiState.update { it.copy(hiddenSelectorsForCurrentHost = saved) }
        }
    }

    private fun applySavedHiddenElementsForHost(tabId: String, host: String) {
        if (hiddenElementDao == null) return
        viewModelScope.launch {
            val saved = hiddenElementDao.getForHost(host).map { it.selector }
            if (tabId == _uiState.value.currentActiveTabId) {
                _uiState.update { it.copy(hiddenSelectorsForCurrentHost = saved) }
            }
            if (saved.isNotEmpty()) {
                webViewManager.applyHiddenSelectors(tabId, saved)
            }
        }
    }

    // --- On-Device ML Kit Translation (en <-> bn) with Google Translate Web Fallback ---

    fun translateWithMlKit(targetLangCode: String) {
        val activeTab = _uiState.value.activeTab ?: return
        if (activeTab.isBlank || UrlResolver.isOfflineFile(activeTab.url)) {
            showToast(appContext.getString(R.string.toast_translate_unavailable))
            return
        }
        _uiState.update {
            it.copy(
                isQuickPageMenuOpen = false,
                isTranslateSheetOpen = false,
                isTranslatingOnDevice = true,
                isReaderOpen = true,
                isReaderLoading = true,
            )
        }
        webViewManager.extractReaderArticle(activeTab.id) { article ->
            if (article == null || article.blocks.isEmpty()) {
                _uiState.update { it.copy(isTranslatingOnDevice = false, isReaderOpen = false, isReaderLoading = false) }
                showToast(appContext.getString(R.string.toast_translate_failed))
                translateCurrentPage(targetLangCode)
                return@extractReaderArticle
            }
            viewModelScope.launch {
                val texts = listOf(article.title) + article.blocks.map { it.text }
                val res = MlKitTranslateHelper.translateParagraphs(texts, targetLangCode)
                res.onSuccess { translated ->
                    val newTitle = translated.firstOrNull().orEmpty().ifBlank { article.title }
                    val newBlocks = article.blocks.mapIndexed { idx, block ->
                        block.copy(text = translated.getOrNull(idx + 1).orEmpty().ifBlank { block.text })
                    }
                    _uiState.update {
                        it.copy(
                            isTranslatingOnDevice = false,
                            isReaderLoading = false,
                            readerArticle = article.copy(title = newTitle, blocks = newBlocks),
                        )
                    }
                    showToast(appContext.getString(R.string.toast_translate_done))
                }.onFailure {
                    _uiState.update { it.copy(isTranslatingOnDevice = false, isReaderOpen = false, isReaderLoading = false) }
                    showToast(appContext.getString(R.string.toast_translate_failed))
                    translateCurrentPage(targetLangCode)
                }
            }
        }
    }

    // --- Chrome Custom Tab Fallback for Google Sign-In ---

    fun openCurrentInCustomTab(hostContext: Context) {
        val url = _uiState.value.activeTab?.url.orEmpty()
        val ok = CustomTabHelper.openInCustomTab(hostContext, url)
        if (!ok) {
            showToast(appContext.getString(R.string.toast_custom_tab_failed))
        }
    }

    fun dismissGoogleSignInBanner() {
        _uiState.update { it.copy(showGoogleSignInBanner = false) }
    }

    override fun onCleared() {
        slowPageJob?.cancel()
        undoClearJob?.cancel()
        toastClearJob?.cancel()
        historySearchJob?.cancel()
        loginObserveJob?.cancel()
        speechHelper.release()
        pendingPermissionHandles.values.forEach { handle ->
            when (handle) {
                is ActivePermissionHandle.Media -> runCatching { handle.request.deny() }
                is ActivePermissionHandle.Geo -> runCatching { handle.callback.invoke(handle.origin, false, false) }
            }
        }
        pendingPermissionHandles.clear()
        pendingPermissionQueue.clear()
        webViewManager.destroyAll()
        connectivityMonitor.release()
        super.onCleared()
    }

    class Factory(
        private val appContext: Context,
        private val sessionRepository: SessionRepository,
        private val libraryRepository: LibraryRepository,
        private val privacyRepository: PrivacyRepository,
        private val privacyPreferences: PrivacyPreferences,
        private val connectivityMonitor: ConnectivityMonitor,
        private val appearancePreferences: AppearancePreferences,
        private val phase5Repository: Phase5Repository? = null,
        private val browserPreferences: BrowserPreferences? = null,
        private val hiddenElementDao: HiddenElementDao? = null,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BrowserViewModel(
                appContext = appContext,
                sessionRepository = sessionRepository,
                libraryRepository = libraryRepository,
                privacyRepository = privacyRepository,
                privacyPreferences = privacyPreferences,
                connectivityMonitor = connectivityMonitor,
                appearancePreferences = appearancePreferences,
                phase5Repository = phase5Repository,
                browserPreferences = browserPreferences ?: BrowserPreferences(appContext),
                hiddenElementDao = hiddenElementDao,
            ) as T
        }
    }

    companion object {
        private const val SLOW_PAGE_THRESHOLD_MS = 7_000L
        private const val UNDO_TIMEOUT_MS = 4_500L
        const val PRIVATE_GROUP_ID = "__noiruse_private__"
    }
}
