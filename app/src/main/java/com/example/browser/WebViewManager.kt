package com.example.browser

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.MutableContextWrapper
import android.graphics.Bitmap
import android.graphics.Rect
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.util.Log
import android.util.LruCache
import android.view.PixelCopy
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.SafeBrowsingResponse
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.example.data.BrowserGeneralSettings
import com.example.data.BrowserPreferences
import com.example.data.PrivacySettings
import com.example.util.ConnectionSecurityHelper
import com.example.util.ConnectionSecurityInfo
import com.example.util.WebPrintHelper
import java.io.ByteArrayInputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Callback bridge from [WebViewManager] to [BrowserViewModel].
 * Every callback is guaranteed to be delivered on the Android main thread
 * and only for tabs that are still active in the pool.
 */
interface WebViewCallbacks {
    fun onPageStarted(tabId: String, url: String)
    fun onPageFinished(
        tabId: String,
        url: String,
        title: String,
        canGoBack: Boolean,
        canGoForward: Boolean,
    )
    fun onProgressChanged(tabId: String, progress: Int)
    fun onTitleChanged(tabId: String, title: String)
    fun onHistoryUpdated(tabId: String, url: String?, canGoBack: Boolean, canGoForward: Boolean)
    fun onScrollChanged(tabId: String, scrollY: Int, deltaY: Int)
    fun onPageError(tabId: String, error: WebErrorState)
    fun onWebViewRecreatedOrDestroyed(tabId: String)
    fun onLongPressPreview(tabId: String, target: LinkPreviewTarget)
    fun onTrackerBlocked(tabId: String, isPrivate: Boolean, pageHost: String, trackerHost: String, category: String) {}
    fun onPopupBlocked(tabId: String, url: String) {}
    fun onOpenPopupTab(isPrivate: Boolean, url: String) {}
    fun onPermissionRequest(tabId: String, isPrivate: Boolean, request: PermissionRequest) {
        request.deny()
    }
    fun onGeolocationPermissionRequest(
        tabId: String,
        isPrivate: Boolean,
        origin: String,
        callback: GeolocationPermissions.Callback,
    ) {
        callback.invoke(origin, false, false)
    }
    fun onDownloadRequested(
        tabId: String,
        isPrivate: Boolean,
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?,
        referer: String? = null,
    ) {}
    fun onBlobOrDataDownload(
        tabId: String,
        isPrivate: Boolean,
        dataUrl: String,
        suggestedName: String,
        mimeType: String?,
    ) {}
    fun onFindResult(
        tabId: String,
        activeMatchOrdinal: Int,
        numberOfMatches: Int,
        isDoneCounting: Boolean,
    ) {}
    fun onPageColorSampled(tabId: String, colorArgb: Int?) {}
    fun onPageColorsSampled(tabId: String, topArgb: Int?, bottomArgb: Int?) {
        onPageColorSampled(tabId, topArgb ?: bottomArgb)
    }
    fun onElementHidden(tabId: String, url: String, selector: String) {}
    fun onShowFullscreenVideo(view: View, callback: WebChromeClient.CustomViewCallback) {
        callback.onCustomViewHidden()
    }
    fun onHideFullscreenVideo() {}
}

/**
 * Clean, main-thread-safe pooled [WebView] manager built for mid-range Android devices.
 *
 * Design guarantees:
 * - **Safe context lifecycle**: Creates WebViews using a [MutableContextWrapper] backed by the
 *   Application context by default and upgraded to the active Activity context while attached,
 *   preventing both Activity leaks and Application-context dialog/dropdown crashes.
 * - **Strict main-thread safety**: All WebView creation, navigation, state saving, thumbnailing,
 *   attachment, and teardown run exclusively on the main looper.
 * - **Single-parent ownership**: [attachToContainer] detaches a WebView from any previous parent
 *   and clears the destination container before adding, eliminating double-parent crashes.
 * - **Safe client overrides**: Every [WebViewClient] and [WebChromeClient] parameter uses
 *   nullable types matching Android's Java API contract so Chromium callbacks never throw
 *   Kotlin non-null assertion exceptions.
 * - **Safe teardown & eviction**: Eviction removes the entry from the LRU map before saving and
 *   destroying it; stale callbacks from destroyed tabs are ignored; pending scroll restores and
 *   clients are cleared before `destroy()`.
 */
class WebViewManager(
    appContext: Context,
    private val callbacks: WebViewCallbacks,
) {
    private val applicationContext: Context = appContext.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val contextWrapper = MutableContextWrapper(applicationContext)

    // Access-ordered LRU pool: least-recently-used tab sits at the head.
    private val pool = LinkedHashMap<String, ManagedWebView>(8, 0.75f, true)
    private val lastScrollY = mutableMapOf<String, Int>()
    private val scrollAccumulator = mutableMapOf<String, Int>()
    private val pendingScrollRestore = mutableMapOf<String, Int>()
    private val currentTabUrls = ConcurrentHashMap<String, String>()
    private val privateTabIds: MutableSet<String> = ConcurrentHashMap.newKeySet()

    @Volatile
    private var privacySettings: PrivacySettings = PrivacySettings()

    @Volatile
    private var generalSettings: BrowserGeneralSettings = BrowserGeneralSettings()

    private val tabDesktopModes = mutableMapOf<String, Boolean>()
    private val tabTextZoom = mutableMapOf<String, Int>()
    private val defaultUserAgents = mutableMapOf<String, String>()

    @Volatile
    private var contentAllowlistedHosts: Set<String> = emptySet()

    @Volatile
    private var popupAllowedHosts: Set<String> = emptySet()

    @Volatile
    private var webViewBackgroundColorArgb: Int = DARK_WEBVIEW_BG

    /**
     * Compact in-memory history snapshot cache (max 10 MB) for Safari-style swipe-back/forward
     * peeking cards. Never written to disk and purged immediately on tab destroy or private exit.
     */
    data class HistoryPreviewTarget(
        val url: String,
        val title: String,
        val snapshot: Bitmap?,
    )

    private val historySnapshotCache = object : LruCache<String, Bitmap>(10 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount.coerceAtLeast(1)
    }

    private fun historySnapshotKey(tabId: String, url: String): String = "$tabId|$url"

    private fun clearHistorySnapshotsForTab(tabId: String) {
        val prefix = "$tabId|"
        historySnapshotCache.snapshot().keys
            .filter { it.startsWith(prefix) }
            .forEach { historySnapshotCache.remove(it) }
    }

    private var activeFullscreenCallback: WebChromeClient.CustomViewCallback? = null
    private val lastBarFlipTimestampMs = mutableMapOf<String, Long>()
    private val lastEmittedCompactState = mutableMapOf<String, Boolean>()

    private var onEvictListener: ((tabId: String, bundle: Bundle) -> Unit)? = null
    private val tabGroupProfiles = mutableMapOf<String, String>()
    private val multiProfileSupported: Boolean by lazy {
        runCatching { WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE) }.getOrDefault(false)
    }

    init {
        PrivacyBlocker.loadFromAssets(applicationContext)
    }

    fun isMultiProfileSupported(): Boolean = multiProfileSupported

    private class ManagedWebView(
        val tabId: String,
        val view: WebView,
        val isPrivate: Boolean = false,
        var isDestroyed: Boolean = false,
    )

    // --- Context lifecycle (prevents Activity leaks while keeping dialogs/IME working) ---

    fun attachHostContext(hostContext: Context) {
        runOnMain {
            contextWrapper.baseContext = hostContext
        }
    }

    fun detachHostContext() {
        runOnMain {
            contextWrapper.baseContext = applicationContext
        }
    }

    fun setOnEvictListener(listener: (tabId: String, bundle: Bundle) -> Unit) {
        onEvictListener = listener
    }

    fun updatePrivacySettings(settings: PrivacySettings) {
        privacySettings = settings
        runOnMain {
            val cookies = runCatching { CookieManager.getInstance() }.getOrNull()
            pool.values.forEach { entry ->
                if (!entry.isDestroyed) {
                    val allow3p = !entry.isPrivate && !settings.blockThirdPartyCookies
                    runCatching { cookies?.setAcceptThirdPartyCookies(entry.view, allow3p) }
                    runCatching {
                        entry.view.settings.setSupportMultipleWindows(true)
                        entry.view.settings.javaScriptCanOpenWindowsAutomatically = false
                    }
                }
            }
        }
    }

    fun updateSiteRuleHosts(
        contentAllowlisted: Set<String>,
        popupAllowed: Set<String>,
    ) {
        contentAllowlistedHosts = contentAllowlisted
        popupAllowedHosts = popupAllowed
    }

    fun updateGeneralDefaults(settings: BrowserGeneralSettings) {
        val prevZoom = generalSettings.defaultTextZoomPercent
        val prevJs = generalSettings.javaScriptEnabled
        generalSettings = settings
        runOnMain {
            pool.values.forEach { entry ->
                if (!entry.isDestroyed) {
                    if (prevJs != settings.javaScriptEnabled) {
                        runCatching { entry.view.settings.javaScriptEnabled = settings.javaScriptEnabled }
                    }
                    if (prevZoom != settings.defaultTextZoomPercent && !tabTextZoom.containsKey(entry.tabId)) {
                        runCatching { entry.view.settings.textZoom = settings.defaultTextZoomPercent }
                    }
                }
            }
        }
    }

    fun updateThemeBackgroundColor(isDark: Boolean) {
        val next = if (isDark) DARK_WEBVIEW_BG else LIGHT_WEBVIEW_BG
        if (webViewBackgroundColorArgb == next) return
        webViewBackgroundColorArgb = next
        runOnMain {
            pool.values.forEach { entry ->
                if (!entry.isDestroyed) {
                    runCatching { entry.view.setBackgroundColor(next) }
                }
            }
        }
    }

    fun hideFullscreenVideo() {
        runOnMain {
            val cb = activeFullscreenCallback
            activeFullscreenCallback = null
            if (cb != null) {
                runCatching { cb.onCustomViewHidden() }
            }
            callbacks.onHideFullscreenVideo()
        }
    }

    fun isDesktopMode(tabId: String): Boolean =
        tabDesktopModes[tabId] ?: generalSettings.desktopSiteByDefault

    fun setDesktopMode(tabId: String, enabled: Boolean) {
        tabDesktopModes[tabId] = enabled
        runOnMain {
            val view = getExisting(tabId) ?: return@runOnMain
            applyUserAgent(tabId, view, enabled)
            view.settings.useWideViewPort = true
            view.settings.loadWithOverviewMode = true
            view.settings.layoutAlgorithm = WebSettings.LayoutAlgorithm.TEXT_AUTOSIZING
            if (!enabled) {
                runCatching { view.setInitialScale(0) }
            }
            runCatching {
                view.evaluateJavascript(PageToolsScripts.buildDesktopViewportJs(enabled), null)
            }
            val currentUrl = currentTabUrls[tabId].orEmpty().ifBlank { view.url.orEmpty() }
            if (!enabled && currentUrl.isNotBlank() && currentUrl != ABOUT_BLANK) {
                val mobileUrl = com.example.util.UrlResolver.toMobileUrlIfDesktopVariant(currentUrl)
                if (mobileUrl != currentUrl) {
                    currentTabUrls[tabId] = mobileUrl
                    view.stopLoading()
                    view.loadUrl(mobileUrl)
                    return@runOnMain
                }
            }
            view.reload()
        }
    }

    fun textZoomPercent(tabId: String): Int =
        tabTextZoom[tabId] ?: generalSettings.defaultTextZoomPercent

    fun setTextZoom(tabId: String, percent: Int) {
        val clamped = percent.coerceIn(BrowserPreferences.MIN_TEXT_ZOOM, BrowserPreferences.MAX_TEXT_ZOOM)
        tabTextZoom[tabId] = clamped
        runOnMain {
            getExisting(tabId)?.settings?.textZoom = clamped
        }
    }

    fun findInPage(tabId: String, query: String) {
        runOnMain {
            val view = getExisting(tabId) ?: return@runOnMain
            if (query.isBlank()) {
                view.clearMatches()
                callbacks.onFindResult(tabId, 0, 0, true)
            } else {
                view.findAllAsync(query)
            }
        }
    }

    fun findNext(tabId: String, forward: Boolean) {
        runOnMain {
            getExisting(tabId)?.findNext(forward)
        }
    }

    fun clearFindInPage(tabId: String) {
        runOnMain {
            getExisting(tabId)?.clearMatches()
        }
    }

    fun extractReaderArticle(tabId: String, onResult: (ReaderArticle?) -> Unit) {
        runOnMain {
            val view = getExisting(tabId)
            if (view == null) {
                onResult(null)
                return@runOnMain
            }
            val script = PageToolsScripts.loadReadabilityJs(applicationContext)
            runCatching {
                view.evaluateJavascript(script) { raw ->
                    onResult(PageToolsScripts.parseReaderResult(raw))
                }
            }.onFailure {
                onResult(null)
            }
        }
    }

    fun samplePageColor(tabId: String) {
        runOnMain {
            val view = getExisting(tabId) ?: return@runOnMain
            runCatching {
                view.evaluateJavascript(PageToolsScripts.SAMPLE_PAGE_COLORS_JS) { raw ->
                    val colors = PageToolsScripts.parseSampledPageColors(raw)
                    callbacks.onPageColorsSampled(tabId, colors.topArgb, colors.bottomArgb)
                }
            }
        }
    }

    fun applyHiddenSelectors(tabId: String, selectors: List<String>) {
        runOnMain {
            val view = getExisting(tabId) ?: return@runOnMain
            runCatching {
                view.evaluateJavascript(PageToolsScripts.buildApplyHiddenSelectorsJs(selectors), null)
            }
        }
    }

    fun setHidePickerEnabled(tabId: String, enabled: Boolean) {
        runOnMain {
            val view = getExisting(tabId) ?: return@runOnMain
            runCatching {
                view.evaluateJavascript(PageToolsScripts.buildHidePickerJs(enabled), null)
            }
        }
    }

    fun inspectConnectionSecurity(tabId: String, url: String): ConnectionSecurityInfo =
        ConnectionSecurityHelper.inspect(pool[tabId]?.takeIf { !it.isDestroyed }?.view, url)

    fun printTab(context: Context, tabId: String, title: String): Boolean {
        val view = pool[tabId]?.takeIf { !it.isDestroyed }?.view ?: return false
        return WebPrintHelper.printWebView(context, view, title)
    }

    fun fillCredentials(tabId: String, username: String, password: String, onResult: (Boolean) -> Unit) {
        runOnMain {
            val view = getExisting(tabId)
            if (view == null) {
                onResult(false)
                return@runOnMain
            }
            val script = PageToolsScripts.buildAutofillJs(username, password)
            runCatching {
                view.evaluateJavascript(script) { raw ->
                    onResult(raw?.trim()?.equals("true", ignoreCase = true) == true)
                }
            }.onFailure {
                onResult(false)
            }
        }
    }

    private fun applyUserAgent(tabId: String, view: WebView, desktop: Boolean) {
        val cached = defaultUserAgents[tabId]
        val original = if (!cached.isNullOrBlank() && cached != DESKTOP_USER_AGENT) {
            cached
        } else {
            val fallback = runCatching { WebSettings.getDefaultUserAgent(applicationContext) }
                .getOrNull()
                ?.takeIf { it.isNotBlank() && it != DESKTOP_USER_AGENT }
                ?: runCatching { view.settings.userAgentString.orEmpty() }.getOrDefault("")
                    .takeIf { it.isNotBlank() && it != DESKTOP_USER_AGENT }
                    .orEmpty()
            if (fallback.isNotBlank()) defaultUserAgents[tabId] = fallback
            fallback
        }
        runCatching {
            view.settings.userAgentString = if (desktop) DESKTOP_USER_AGENT else original
        }
    }

    // --- Lookup & Creation ---

    fun getExisting(tabId: String): WebView? {
        assertMainThread("getExisting")
        val entry = pool[tabId] ?: return null
        return if (entry.isDestroyed) {
            pool.remove(tabId)
            null
        } else {
            entry.view
        }
    }

    fun getOrCreate(
        tabId: String,
        restoreBundle: Bundle? = null,
        initialUrl: String? = null,
        initialScrollY: Int = 0,
        isPrivate: Boolean = false,
        groupId: String? = null,
    ): WebView {
        assertMainThread("getOrCreate")

        getExisting(tabId)?.let { existing ->
            return existing
        }

        evictLeastRecentlyUsed(excludingTabId = tabId)

        if (isPrivate) {
            privateTabIds.add(tabId)
        } else {
            privateTabIds.remove(tabId)
        }
        if (!groupId.isNullOrBlank()) {
            tabGroupProfiles[tabId] = groupId
        }

        val webView = createConfiguredWebView(tabId, isPrivate, groupId)
        val entry = ManagedWebView(tabId = tabId, view = webView, isPrivate = isPrivate)
        pool[tabId] = entry

        if (initialScrollY > 0 && !isPrivate) {
            pendingScrollRestore[tabId] = initialScrollY
        }

        val restored = if (!isPrivate && restoreBundle != null && !restoreBundle.isEmpty) {
            runCatching {
                webView.restoreState(restoreBundle) != null
            }.onFailure { err ->
                Log.w(TAG, "Failed to restore state for tab $tabId; falling back to URL", err)
            }.getOrDefault(false)
        } else {
            false
        }

        if (!restored && !initialUrl.isNullOrBlank() && initialUrl != ABOUT_BLANK) {
            currentTabUrls[tabId] = initialUrl
            webView.settings.allowFileAccess = isAppOfflineArchiveUrl(initialUrl)
            webView.loadUrl(initialUrl)
        }

        return webView
    }

    /**
     * Guarantees single-parent ownership when mounting [webView] inside a Compose [FrameLayout].
     */
    fun attachToContainer(container: FrameLayout, webView: WebView) {
        assertMainThread("attachToContainer")
        if (pool.values.any { it.view === webView && it.isDestroyed }) {
            container.removeAllViews()
            return
        }
        if (webView.parent === container && container.childCount == 1) {
            return
        }
        // Detach from any previous parent first to prevent IllegalStateException.
        (webView.parent as? ViewGroup)?.let { previousParent ->
            if (previousParent !== container) {
                previousParent.removeView(webView)
            }
        }
        // Clear any stale child inside the destination container.
        if (container.childCount > 0) {
            container.removeAllViews()
        }
        container.addView(
            webView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
    }

    // --- Navigation & Controls ---

    fun loadUrl(tabId: String, url: String, isPrivate: Boolean = privateTabIds.contains(tabId)) {
        runOnMain {
            if (url.isBlank() || url == ABOUT_BLANK) return@runOnMain
            pendingScrollRestore.remove(tabId)
            scrollAccumulator[tabId] = 0
            currentTabUrls[tabId] = url
            val webView = getOrCreate(tabId, isPrivate = isPrivate)
            val allowOffline = isAppOfflineArchiveUrl(url)
            webView.settings.allowFileAccess = allowOffline
            webView.stopLoading()
            webView.loadUrl(url)
        }
    }

    fun saveWebArchive(
        tabId: String,
        targetPath: String,
        onComplete: (String?) -> Unit,
    ) {
        runOnMain {
            val view = getExisting(tabId)
            if (view == null) {
                onComplete(null)
                return@runOnMain
            }
            runCatching {
                view.saveWebArchive(targetPath, false) { result ->
                    mainHandler.post { onComplete(result) }
                }
            }.onFailure { err ->
                Log.w(TAG, "Failed to save WebArchive for tab $tabId", err)
                onComplete(null)
            }
        }
    }

    private fun isAppOfflineArchiveUrl(url: String): Boolean {
        if (!url.startsWith("file://", ignoreCase = true)) return false
        return runCatching {
            val path = Uri.parse(url).path ?: return false
            val offlineDir = java.io.File(applicationContext.filesDir, "offline_pages")
            val dirPrefix = offlineDir.canonicalPath + java.io.File.separator
            java.io.File(path).canonicalPath.startsWith(dirPrefix)
        }.getOrDefault(false)
    }

    fun goBack(tabId: String): Boolean {
        assertMainThread("goBack")
        val view = getExisting(tabId) ?: return false
        return if (view.canGoBack()) {
            pendingScrollRestore.remove(tabId)
            view.goBack()
            callbacks.onHistoryUpdated(tabId, view.url, view.canGoBack(), view.canGoForward())
            true
        } else {
            false
        }
    }

    fun goForward(tabId: String): Boolean {
        assertMainThread("goForward")
        val view = getExisting(tabId) ?: return false
        return if (view.canGoForward()) {
            pendingScrollRestore.remove(tabId)
            view.goForward()
            callbacks.onHistoryUpdated(tabId, view.url, view.canGoBack(), view.canGoForward())
            true
        } else {
            false
        }
    }

    fun getBackPreview(tabId: String): HistoryPreviewTarget? {
        val view = getExisting(tabId) ?: return null
        return runCatching {
            val list = view.copyBackForwardList()
            val idx = list.currentIndex - 1
            if (idx < 0 || idx >= list.size) return@runCatching null
            val item = list.getItemAtIndex(idx) ?: return@runCatching null
            val url = item.url.orEmpty()
            if (url.isBlank() || url == ABOUT_BLANK) return@runCatching null
            val bmp = historySnapshotCache.get(historySnapshotKey(tabId, url))
                ?.takeIf { !it.isRecycled }
            HistoryPreviewTarget(
                url = url,
                title = item.title.orEmpty(),
                snapshot = bmp,
            )
        }.getOrNull()
    }

    fun getForwardPreview(tabId: String): HistoryPreviewTarget? {
        val view = getExisting(tabId) ?: return null
        return runCatching {
            val list = view.copyBackForwardList()
            val idx = list.currentIndex + 1
            if (idx < 0 || idx >= list.size) return@runCatching null
            val item = list.getItemAtIndex(idx) ?: return@runCatching null
            val url = item.url.orEmpty()
            if (url.isBlank() || url == ABOUT_BLANK) return@runCatching null
            val bmp = historySnapshotCache.get(historySnapshotKey(tabId, url))
                ?.takeIf { !it.isRecycled }
            HistoryPreviewTarget(
                url = url,
                title = item.title.orEmpty(),
                snapshot = bmp,
            )
        }.getOrNull()
    }

    fun captureHistorySnapshot(tabId: String) {
        runOnMain {
            val view = getExisting(tabId) ?: return@runOnMain
            val url = view.url.orEmpty()
            if (url.isBlank() || url == ABOUT_BLANK) return@runOnMain
            captureThumbnailAsync(tabId, targetWidthPx = 360) { bitmap ->
                if (bitmap != null && !bitmap.isRecycled && pool.containsKey(tabId)) {
                    historySnapshotCache.put(historySnapshotKey(tabId, url), bitmap)
                }
            }
        }
    }

    fun reload(tabId: String, fallbackUrl: String? = null) {
        runOnMain {
            val existing = getExisting(tabId)
            if (existing != null) {
                val current = existing.url
                if (current.isNullOrBlank() || current == ABOUT_BLANK) {
                    if (!fallbackUrl.isNullOrBlank() && fallbackUrl != ABOUT_BLANK) {
                        existing.settings.allowFileAccess = isAppOfflineArchiveUrl(fallbackUrl)
                        existing.loadUrl(fallbackUrl)
                    }
                } else {
                    existing.reload()
                }
            } else if (!fallbackUrl.isNullOrBlank() && fallbackUrl != ABOUT_BLANK) {
                val wv = getOrCreate(tabId = tabId, initialUrl = fallbackUrl)
                wv.settings.allowFileAccess = isAppOfflineArchiveUrl(fallbackUrl)
                callbacks.onWebViewRecreatedOrDestroyed(tabId)
            }
        }
    }

    fun stopLoading(tabId: String) {
        runOnMain {
            getExisting(tabId)?.stopLoading()
        }
    }

    fun currentScrollY(tabId: String): Int {
        assertMainThread("currentScrollY")
        return getExisting(tabId)?.scrollY ?: lastScrollY[tabId] ?: 0
    }

    fun isAtTop(tabId: String): Boolean {
        val view = pool[tabId]?.takeIf { !it.isDestroyed }?.view ?: return true
        return view.scrollY <= 0 && !view.canScrollVertically(-1)
    }

    // --- Persistence & Previews ---

    fun saveState(tabId: String): Bundle? {
        assertMainThread("saveState")
        val entry = pool[tabId] ?: return null
        if (entry.isDestroyed) return null
        return saveStateFromView(entry.view)
    }

    /**
     * Captures a compact preview using [PixelCopy] on API 26+ directly from the window
     * compositor surface, avoiding `WebView.draw(softwareCanvas)` which can destabilize
     * or crash Chromium's renderer process on software-rendered devices and emulators.
     */
    fun captureThumbnailAsync(
        tabId: String,
        targetWidthPx: Int = 280,
        onComplete: (Bitmap?) -> Unit,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            onComplete(null)
            return
        }
        runOnMain {
            val view = getExisting(tabId)
            val window = findActivityWindow(contextWrapper.baseContext)
            if (view == null || window == null || !view.isAttachedToWindow) {
                onComplete(null)
                return@runOnMain
            }
            val w = view.width
            val h = view.height
            val decor = window.decorView
            if (w <= 0 || h <= 0 || decor.width <= 0 || decor.height <= 0) {
                onComplete(null)
                return@runOnMain
            }
            val location = IntArray(2)
            view.getLocationInWindow(location)
            val left = location[0].coerceIn(0, decor.width)
            val top = location[1].coerceIn(0, decor.height)
            val right = (location[0] + w).coerceIn(left, decor.width)
            val bottom = (location[1] + h).coerceIn(top, decor.height)
            val srcW = right - left
            val srcH = bottom - top
            if (srcW <= 0 || srcH <= 0) {
                onComplete(null)
                return@runOnMain
            }
            val aspect = (srcH.toFloat() / srcW.toFloat()).coerceIn(0.6f, 1.8f)
            val thumbW = targetWidthPx.coerceIn(120, srcW)
            val thumbH = (thumbW * aspect).roundToInt().coerceAtLeast(160)
            val bitmap = try {
                Bitmap.createBitmap(thumbW, thumbH, Bitmap.Config.ARGB_8888)
            } catch (oom: OutOfMemoryError) {
                Log.w(TAG, "Out of memory allocating thumbnail for tab $tabId", oom)
                onComplete(null)
                return@runOnMain
            }
            try {
                PixelCopy.request(
                    window,
                    Rect(left, top, right, bottom),
                    bitmap,
                    { result ->
                        if (result == PixelCopy.SUCCESS) {
                            onComplete(bitmap)
                        } else {
                            if (!bitmap.isRecycled) bitmap.recycle()
                            onComplete(null)
                        }
                    },
                    mainHandler,
                )
            } catch (err: Exception) {
                Log.w(TAG, "PixelCopy failed for tab $tabId", err)
                if (!bitmap.isRecycled) bitmap.recycle()
                onComplete(null)
            }
        }
    }

    private tailrec fun findActivityWindow(context: Context?): android.view.Window? = when (context) {
        is Activity -> context.window
        is ContextWrapper -> findActivityWindow(context.baseContext)
        else -> null
    }

    /**
     * Marks [activeTabId] as foreground priority and lowers inactive tabs so constrained
     * devices and emulators are far less likely to kill the active tab's renderer process.
     */
    fun updateRendererPriorities(activeTabId: String?) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runOnMain {
            pool.values.forEach { entry ->
                if (!entry.isDestroyed) {
                    val isActive = entry.tabId == activeTabId
                    runCatching {
                        entry.view.setRendererPriorityPolicy(
                            if (isActive) {
                                WebView.RENDERER_PRIORITY_BOUND
                            } else {
                                WebView.RENDERER_PRIORITY_WAIVED
                            },
                            !isActive,
                        )
                    }
                }
            }
        }
    }

    // --- Lifecycle & Teardown ---

    fun onPause() {
        runOnMain {
            pool.values.toList().forEach { entry ->
                if (!entry.isDestroyed) {
                    runCatching { entry.view.onPause() }
                }
            }
        }
    }

    fun onResume() {
        runOnMain {
            pool.values.toList().forEach { entry ->
                if (!entry.isDestroyed) {
                    runCatching { entry.view.onResume() }
                }
            }
        }
    }

    fun clearAllBrowserData(
        clearCookiesAndStorage: Boolean,
        clearCacheAndForms: Boolean,
        onComplete: () -> Unit = {},
    ) {
        runOnMain {
            val views = pool.values.filter { !it.isDestroyed }.map { it.view }
            if (clearCacheAndForms) {
                ClearDataHelper.clearCacheAndFormData(applicationContext, views)
            }
            if (clearCookiesAndStorage) {
                ClearDataHelper.clearCookiesAndSiteData {
                    mainHandler.post(onComplete)
                }
            } else {
                onComplete()
            }
        }
    }

    fun destroyPrivateTabsAndClearTraces() {
        runOnMain {
            val privateEntries = pool.values.filter { it.isPrivate }.toList()
            val livePrivateViews = privateEntries.filter { !it.isDestroyed }.map { it.view }
            ClearDataHelper.clearSessionTracesForPrivateExit(applicationContext, livePrivateViews)
            privateEntries.forEach { entry ->
                pool.remove(entry.tabId)
                lastScrollY.remove(entry.tabId)
                scrollAccumulator.remove(entry.tabId)
                pendingScrollRestore.remove(entry.tabId)
                currentTabUrls.remove(entry.tabId)
                privateTabIds.remove(entry.tabId)
                tabDesktopModes.remove(entry.tabId)
                tabTextZoom.remove(entry.tabId)
                defaultUserAgents.remove(entry.tabId)
                clearHistorySnapshotsForTab(entry.tabId)
                if (!entry.isDestroyed) {
                    destroyEntry(entry, deferDestroy = false)
                }
            }
        }
    }

    fun destroyTab(tabId: String) {
        runOnMain {
            val entry = pool.remove(tabId)
            lastScrollY.remove(tabId)
            scrollAccumulator.remove(tabId)
            pendingScrollRestore.remove(tabId)
            currentTabUrls.remove(tabId)
            tabDesktopModes.remove(tabId)
            tabTextZoom.remove(tabId)
            defaultUserAgents.remove(tabId)
            clearHistorySnapshotsForTab(tabId)
            val wasPrivate = privateTabIds.remove(tabId) || (entry?.isPrivate == true)
            if (entry != null && !entry.isDestroyed) {
                if (wasPrivate) {
                    ClearDataHelper.clearSessionTracesForPrivateExit(applicationContext, listOf(entry.view))
                }
                destroyEntry(entry, deferDestroy = false)
                callbacks.onWebViewRecreatedOrDestroyed(tabId)
            }
        }
    }

    fun destroyAll() {
        runOnMain {
            val snapshot = pool.values.toList()
            pool.clear()
            lastScrollY.clear()
            scrollAccumulator.clear()
            pendingScrollRestore.clear()
            currentTabUrls.clear()
            privateTabIds.clear()
            tabDesktopModes.clear()
            tabTextZoom.clear()
            defaultUserAgents.clear()
            historySnapshotCache.evictAll()
            snapshot.forEach { entry ->
                if (!entry.isDestroyed) {
                    if (entry.isPrivate) {
                        ClearDataHelper.clearSessionTracesForPrivateExit(applicationContext, listOf(entry.view))
                    }
                    destroyEntry(entry, deferDestroy = false)
                }
            }
        }
    }

    // --- Internals ---

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    private fun createConfiguredWebView(tabId: String, isPrivate: Boolean, groupId: String? = null): WebView {
        val webView = WebView(contextWrapper)
        webView.setBackgroundColor(webViewBackgroundColorArgb)
        if (multiProfileSupported && !groupId.isNullOrBlank() && !isPrivate) {
            val safeProfileName = "grp_${groupId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(36)}"
            runCatching {
                ProfileStore.getInstance().getOrCreateProfile(safeProfileName)
                WebViewCompat.setProfile(webView, safeProfileName)
            }.onFailure { err ->
                Log.w(TAG, "Multi-profile assignment failed for $safeProfileName", err)
            }
        }
        webView.addJavascriptInterface(
            object {
                @JavascriptInterface
                fun onElementHidden(selector: String?) {
                    val clean = selector?.trim().orEmpty()
                    if (clean.isEmpty()) return
                    val currentUrl = currentTabUrls[tabId].orEmpty()
                    mainHandler.post {
                        if (isLive(tabId, webView)) {
                            callbacks.onElementHidden(tabId, currentUrl, clean)
                        }
                    }
                }

                @JavascriptInterface
                fun onBlobDataReady(dataUrl: String?, suggestedName: String?, mimeType: String?) {
                    val safeData = dataUrl?.trim().orEmpty()
                    if (safeData.isEmpty()) return
                    val safeName = suggestedName?.trim().orEmpty().ifBlank { "download" }
                    mainHandler.post {
                        if (isLive(tabId, webView)) {
                            callbacks.onBlobOrDataDownload(tabId, isPrivate, safeData, safeName, mimeType)
                        }
                    }
                }
            },
            "NoirBrowserBridge",
        )
        webView.layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT,
        )
        webView.isFocusable = true
        webView.isFocusableInTouchMode = true
        webView.isVerticalScrollBarEnabled = true
        webView.isHorizontalScrollBarEnabled = false
        webView.overScrollMode = WebView.OVER_SCROLL_IF_CONTENT_SCROLLS

        val settingsSnapshot = privacySettings
        val generalSnapshot = generalSettings
        webView.settings.apply {
            javaScriptEnabled = generalSnapshot.javaScriptEnabled
            domStorageEnabled = true
            @Suppress("DEPRECATION")
            databaseEnabled = false
            loadWithOverviewMode = true
            useWideViewPort = true
            layoutAlgorithm = WebSettings.LayoutAlgorithm.TEXT_AUTOSIZING
            builtInZoomControls = true
            displayZoomControls = false
            setSupportZoom(true)
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            cacheMode = if (isPrivate) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
            @Suppress("DEPRECATION")
            saveFormData = !isPrivate
            mediaPlaybackRequiresUserGesture = true
            @Suppress("DEPRECATION")
            setGeolocationEnabled(true)
            allowFileAccess = false
            allowContentAccess = false
            textZoom = tabTextZoom[tabId] ?: generalSnapshot.defaultTextZoomPercent
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                safeBrowsingEnabled = true
                offscreenPreRaster = false
            }
        }
        runCatching { webView.setInitialScale(0) }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            webView.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_YES
            runCatching {
                webView.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, false)
            }
        }

        val detectedUa = runCatching { webView.settings.userAgentString.orEmpty() }.getOrDefault("")
            .takeIf { it.isNotBlank() && it != DESKTOP_USER_AGENT }
            ?: runCatching { WebSettings.getDefaultUserAgent(applicationContext) }.getOrDefault("")
        defaultUserAgents[tabId] = detectedUa
        val initialDesktop = tabDesktopModes[tabId] ?: generalSnapshot.desktopSiteByDefault
        if (initialDesktop) {
            applyUserAgent(tabId, webView, desktop = true)
        }

        runCatching {
            val cookies = CookieManager.getInstance()
            cookies.setAcceptCookie(true)
            cookies.setAcceptThirdPartyCookies(
                webView,
                !isPrivate && !settingsSnapshot.blockThirdPartyCookies,
            )
        }.onFailure { err ->
            Log.w(TAG, "CookieManager unavailable for tab $tabId", err)
        }

        val density = applicationContext.resources.displayMetrics.density.coerceAtLeast(1f)
        val jitterSlopPx = (4f * density).roundToInt()
        val topExpandPx = (16f * density).roundToInt()
        val compactMinScrollPx = (96f * density).roundToInt()
        val compactDownThresholdPx = (72f * density).roundToInt()
        val expandUpThresholdPx = (48f * density).roundToInt()

        webView.setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
            if (!isLive(tabId, webView)) return@setOnScrollChangeListener
            val dy = scrollY - oldScrollY
            lastScrollY[tabId] = scrollY
            if (abs(dy) > jitterSlopPx) {
                pendingScrollRestore.remove(tabId)
            }

            if (scrollY <= topExpandPx) {
                scrollAccumulator[tabId] = 0
                if (lastEmittedCompactState[tabId] != false) {
                    lastEmittedCompactState[tabId] = false
                    lastBarFlipTimestampMs[tabId] = android.os.SystemClock.uptimeMillis()
                }
                callbacks.onScrollChanged(tabId, scrollY, -1000)
                return@setOnScrollChangeListener
            }

            if (abs(dy) < jitterSlopPx) return@setOnScrollChangeListener

            val nowMs = android.os.SystemClock.uptimeMillis()
            val lastFlip = lastBarFlipTimestampMs[tabId] ?: 0L
            if (nowMs - lastFlip < BAR_FLIP_COOLDOWN_MS) {
                scrollAccumulator[tabId] = 0
                return@setOnScrollChangeListener
            }

            val prevAcc = scrollAccumulator[tabId] ?: 0
            val sameDirection = (dy > 0 && prevAcc >= 0) || (dy < 0 && prevAcc <= 0)
            val nextAcc = if (sameDirection) prevAcc + dy else dy
            scrollAccumulator[tabId] = nextAcc

            val isCurrentlyCompact = lastEmittedCompactState[tabId] ?: false
            if (!isCurrentlyCompact && nextAcc >= compactDownThresholdPx && scrollY >= compactMinScrollPx) {
                scrollAccumulator[tabId] = 0
                lastEmittedCompactState[tabId] = true
                lastBarFlipTimestampMs[tabId] = nowMs
                callbacks.onScrollChanged(tabId, scrollY, nextAcc)
            } else if (isCurrentlyCompact && nextAcc <= -expandUpThresholdPx) {
                scrollAccumulator[tabId] = 0
                lastEmittedCompactState[tabId] = false
                lastBarFlipTimestampMs[tabId] = nowMs
                callbacks.onScrollChanged(tabId, scrollY, nextAcc)
            }
        }

        webView.webViewClient = createWebViewClient(tabId, isPrivate)
        webView.webChromeClient = createWebChromeClient(tabId, isPrivate)
        webView.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            if (!isLive(tabId, webView)) return@setDownloadListener
            val safeUrl = url?.trim().orEmpty()
            if (safeUrl.isBlank()) return@setDownloadListener
            val referer = currentTabUrls[tabId]
            val guessed = runCatching {
                android.webkit.URLUtil.guessFileName(safeUrl, contentDisposition, mimeType)
            }.getOrNull().orEmpty().ifBlank { "download" }
            if (safeUrl.startsWith("blob:", ignoreCase = true)) {
                val safeBlobJs = org.json.JSONObject.quote(safeUrl)
                val safeNameJs = org.json.JSONObject.quote(guessed)
                val safeMimeJs = org.json.JSONObject.quote(mimeType.orEmpty())
                runCatching {
                    webView.evaluateJavascript(
                        """
                        (function() {
                          fetch($safeBlobJs).then(function(r) { return r.blob(); }).then(function(b) {
                            var reader = new FileReader();
                            reader.onloadend = function() {
                              if (window.NoirBrowserBridge && window.NoirBrowserBridge.onBlobDataReady) {
                                window.NoirBrowserBridge.onBlobDataReady(reader.result, $safeNameJs, b.type || $safeMimeJs);
                              }
                            };
                            reader.readAsDataURL(b);
                          }).catch(function(){});
                        })();
                        """.trimIndent(),
                        null,
                    )
                }
                return@setDownloadListener
            }
            if (safeUrl.startsWith("data:", ignoreCase = true)) {
                mainHandler.post {
                    callbacks.onBlobOrDataDownload(tabId, isPrivate, safeUrl, guessed, mimeType)
                }
                return@setDownloadListener
            }
            mainHandler.post {
                callbacks.onDownloadRequested(
                    tabId = tabId,
                    isPrivate = isPrivate,
                    url = safeUrl,
                    userAgent = userAgent,
                    contentDisposition = contentDisposition,
                    mimeType = mimeType,
                    referer = referer,
                )
            }
        }
        webView.setFindListener { activeMatchOrdinal, numberOfMatches, isDoneCounting ->
            if (!isLive(tabId, webView)) return@setFindListener
            mainHandler.post {
                callbacks.onFindResult(
                    tabId = tabId,
                    activeMatchOrdinal = activeMatchOrdinal,
                    numberOfMatches = numberOfMatches,
                    isDoneCounting = isDoneCounting,
                )
            }
        }
        webView.setOnLongClickListener { view ->
            handleWebViewLongPress(tabId, view as? WebView ?: return@setOnLongClickListener false)
        }
        return webView
    }

    private fun handleWebViewLongPress(tabId: String, view: WebView): Boolean {
        if (!isLive(tabId, view)) return false
        val hit = runCatching { view.hitTestResult }.getOrNull() ?: return false
        val extra = hit.extra?.trim().orEmpty()
        return when (hit.type) {
            WebView.HitTestResult.SRC_ANCHOR_TYPE -> {
                if (isPreviewableUrl(extra)) {
                    callbacks.onLongPressPreview(tabId, LinkPreviewTarget(url = extra))
                    true
                } else {
                    false
                }
            }

            WebView.HitTestResult.IMAGE_TYPE -> {
                if (isPreviewableUrl(extra)) {
                    callbacks.onLongPressPreview(
                        tabId,
                        LinkPreviewTarget(url = extra, imageUrl = extra, isImageOnly = true),
                    )
                    true
                } else {
                    false
                }
            }

            WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> {
                val imageUrl = extra.takeIf { isPreviewableUrl(it) }
                val hrefHandler = Handler(Looper.getMainLooper()) { msg ->
                    val href = msg.data?.getString("url")?.trim().orEmpty()
                    val src = msg.data?.getString("src")?.trim().orEmpty()
                    val bestImg = when {
                        isPreviewableUrl(src) -> src
                        imageUrl != null -> imageUrl
                        else -> null
                    }
                    val resolvedUrl = when {
                        isPreviewableUrl(href) -> href
                        bestImg != null -> bestImg
                        else -> ""
                    }
                    if (resolvedUrl.isNotEmpty() && isLive(tabId, view)) {
                        callbacks.onLongPressPreview(
                            tabId,
                            LinkPreviewTarget(
                                url = resolvedUrl,
                                imageUrl = bestImg,
                                isImageOnly = !isPreviewableUrl(href) && bestImg != null,
                            ),
                        )
                    }
                    true
                }
                val message = hrefHandler.obtainMessage()
                view.requestFocusNodeHref(message)
                true
            }

            else -> false
        }
    }

    private fun isPreviewableUrl(url: String): Boolean =
        url.startsWith("https://", ignoreCase = true) ||
            url.startsWith("http://", ignoreCase = true)

    private fun createWebViewClient(tabId: String, isPrivate: Boolean): WebViewClient = object : WebViewClient() {

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            if (view == null || !isLive(tabId, view)) return
            val safeUrl = url.orEmpty()
            if (safeUrl.isBlank() || safeUrl == ABOUT_BLANK) return
            currentTabUrls[tabId] = safeUrl

            if (privacySettings.fraudWarningEnabled) {
                val warning = FraudDetector.inspectUrl(safeUrl)
                if (warning != null) {
                    view.stopLoading()
                    callbacks.onPageError(
                        tabId,
                        WebErrorState.FraudulentSite(
                            failingUrl = warning.url,
                            reason = warning.reason,
                        ),
                    )
                    return
                }
            }

            callbacks.onPageStarted(tabId, safeUrl)
            callbacks.onHistoryUpdated(tabId, safeUrl, view.canGoBack(), view.canGoForward())
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            if (view == null || !isLive(tabId, view)) return
            val safeUrl = url.orEmpty()
            if (safeUrl.isBlank() || safeUrl == ABOUT_BLANK) return
            currentTabUrls[tabId] = safeUrl

            pendingScrollRestore.remove(tabId)?.let { targetY ->
                if (targetY > 0) {
                    view.post {
                        if (isLive(tabId, view)) {
                            view.scrollTo(0, targetY)
                        }
                    }
                }
            }

            if (isDesktopMode(tabId)) {
                runCatching {
                    view.evaluateJavascript(PageToolsScripts.buildDesktopViewportJs(true), null)
                }
            }
            runCatching {
                view.evaluateJavascript(PageToolsScripts.FOCUS_SCROLL_HELPER_JS, null)
            }
            samplePageColor(tabId)
            // Re-sample shortly after finish for SPAs (e.g. AI Studio, YouTube, Facebook)
            mainHandler.postDelayed({
                if (isLive(tabId, view)) {
                    samplePageColor(tabId)
                    captureHistorySnapshot(tabId)
                }
            }, 600L)
            mainHandler.postDelayed({
                if (isLive(tabId, view)) samplePageColor(tabId)
            }, 1800L)
            callbacks.onPageFinished(
                tabId = tabId,
                url = safeUrl,
                title = view.title.orEmpty(),
                canGoBack = view.canGoBack(),
                canGoForward = view.canGoForward(),
            )
        }

        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
            if (view == null || !isLive(tabId, view)) return
            val safeUrl = url?.takeIf { it.isNotBlank() && it != ABOUT_BLANK }
            if (safeUrl != null) {
                currentTabUrls[tabId] = safeUrl
            }
            callbacks.onHistoryUpdated(tabId, safeUrl, view.canGoBack(), view.canGoForward())
        }

        override fun shouldInterceptRequest(
            view: WebView?,
            request: WebResourceRequest?,
        ): WebResourceResponse? {
            if (request == null || request.isForMainFrame) return null
            val settings = privacySettings
            if (!settings.contentBlockerEnabled && !settings.trackingProtectionEnabled && !isPrivate) {
                return null
            }
            val requestUrl = request.url?.toString().orEmpty()
            val pageUrl = currentTabUrls[tabId]
            val match = PrivacyBlocker.checkRequest(
                requestUrl = requestUrl,
                pageUrl = pageUrl,
                blockAds = settings.contentBlockerEnabled || isPrivate,
                blockTrackers = settings.trackingProtectionEnabled || isPrivate,
                allowlistedHosts = if (isPrivate) emptySet() else contentAllowlistedHosts,
            ) ?: return null

            val pageHost = PrivacyBlocker.extractNormalizedHost(pageUrl.orEmpty()).ifBlank { "page" }
            mainHandler.post {
                if (pool.containsKey(tabId)) {
                    callbacks.onTrackerBlocked(
                        tabId = tabId,
                        isPrivate = isPrivate,
                        pageHost = pageHost,
                        trackerHost = match.host,
                        category = match.category,
                    )
                }
            }
            return WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))
        }

        override fun shouldOverrideUrlLoading(
            view: WebView?,
            request: WebResourceRequest?,
        ): Boolean {
            if (view == null || request == null || !isLive(tabId, view)) return false
            val uri = request.url ?: return false
            val scheme = uri.scheme?.lowercase().orEmpty()
            if (scheme == "http" || scheme == "https" || scheme == "about" || scheme == "data" || scheme == "blob") {
                if (request.isForMainFrame && privacySettings.fraudWarningEnabled) {
                    val warning = FraudDetector.inspectUrl(uri.toString())
                    if (warning != null) {
                        callbacks.onPageError(
                            tabId,
                            WebErrorState.FraudulentSite(
                                failingUrl = warning.url,
                                reason = warning.reason,
                            ),
                        )
                        return true
                    }
                }
                return false
            }
            return handleExternalScheme(uri)
        }

        override fun onReceivedError(
            view: WebView?,
            request: WebResourceRequest?,
            error: WebResourceError?,
        ) {
            if (view == null || request == null || error == null || !isLive(tabId, view)) return
            if (!request.isForMainFrame) return

            val failingUrl = request.url?.toString().orEmpty()
            val code = error.errorCode
            val desc = error.description?.toString().orEmpty()

            // Ignore empty/aborted errors triggered by rapid redirects or user cancellation.
            if (code == ERROR_UNKNOWN && desc.isBlank()) return

            val isOfflineCode = code == ERROR_HOST_LOOKUP ||
                code == ERROR_CONNECT ||
                code == ERROR_IO
            val state = if (isOfflineCode) {
                WebErrorState.Offline(failingUrl)
            } else {
                WebErrorState.LoadFailed(
                    failingUrl = failingUrl,
                    errorCode = code,
                    description = desc,
                )
            }
            callbacks.onPageError(tabId, state)
        }

        override fun onReceivedSslError(
            view: WebView?,
            handler: SslErrorHandler?,
            error: SslError?,
        ) {
            // Strictly cancel invalid SSL certificates — never bypass silently.
            handler?.cancel()
            if (view == null || !isLive(tabId, view)) return
            val failingUrl = error?.url ?: view.url.orEmpty()
            callbacks.onPageError(tabId, WebErrorState.SslError(failingUrl))
        }

        override fun onSafeBrowsingHit(
            view: WebView?,
            request: WebResourceRequest?,
            threatType: Int,
            callback: SafeBrowsingResponse?,
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                // Cancel navigation instead of silently bypassing Safe Browsing.
                callback?.backToSafety(false)
            }
            if (view == null || !isLive(tabId, view)) return
            val failingUrl = request?.url?.toString() ?: view.url.orEmpty()
            val reason = when (threatType) {
                SAFE_BROWSING_THREAT_PHISHING ->
                    "Google Safe Browsing flagged this website as a suspected phishing page."
                SAFE_BROWSING_THREAT_MALWARE ->
                    "Google Safe Browsing flagged this website for suspected malware."
                SAFE_BROWSING_THREAT_UNWANTED_SOFTWARE ->
                    "Google Safe Browsing flagged this website for unwanted software."
                else ->
                    "This website was flagged as potentially dangerous or fraudulent."
            }
            callbacks.onPageError(
                tabId,
                WebErrorState.FraudulentSite(
                    failingUrl = failingUrl,
                    reason = reason,
                ),
            )
        }

        override fun onRenderProcessGone(
            view: WebView?,
            detail: RenderProcessGoneDetail?,
        ): Boolean {
            val lastUrl = view?.url.orEmpty()
            val crashed = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && (detail?.didCrash() == true)
            val entry = pool.remove(tabId)
            lastScrollY.remove(tabId)
            scrollAccumulator.remove(tabId)
            pendingScrollRestore.remove(tabId)
            currentTabUrls.remove(tabId)

            // Defer destroy() out of the WebViewClient callback stack to prevent re-entrancy crashes.
            if (entry != null && !entry.isDestroyed) {
                destroyEntry(entry, deferDestroy = true)
            } else if (view != null) {
                mainHandler.post { detachAndDestroyRaw(view) }
            }

            callbacks.onWebViewRecreatedOrDestroyed(tabId)
            callbacks.onPageError(
                tabId,
                WebErrorState.LoadFailed(
                    failingUrl = lastUrl,
                    errorCode = if (crashed) ERROR_RENDERER_CRASHED else ERROR_RENDERER_KILLED,
                    description = "The page renderer stopped unexpectedly.",
                ),
            )
            return true
        }
    }

    private fun createWebChromeClient(tabId: String, isPrivate: Boolean): WebChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            if (view == null || !isLive(tabId, view)) return
            callbacks.onProgressChanged(tabId, newProgress.coerceIn(0, 100))
        }

        override fun onReceivedTitle(view: WebView?, title: String?) {
            if (view == null || !isLive(tabId, view)) return
            val clean = title?.trim().orEmpty()
            if (clean.isNotEmpty() && clean != ABOUT_BLANK) {
                callbacks.onTitleChanged(tabId, clean)
            }
        }

        override fun onCreateWindow(
            view: WebView?,
            isDialog: Boolean,
            isUserGesture: Boolean,
            resultMsg: Message?,
        ): Boolean {
            if (view == null || !isLive(tabId, view)) return false
            val pageHost = PrivacyBlocker.extractNormalizedHost(currentTabUrls[tabId].orEmpty())
            val blockPopups = privacySettings.popupBlockerEnabled &&
                (pageHost.isBlank() || pageHost !in popupAllowedHosts)

            if (blockPopups || !isUserGesture) {
                callbacks.onPopupBlocked(tabId, currentTabUrls[tabId].orEmpty())
                return false
            }

            val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
            val proxyView = WebView(contextWrapper)
            val cleanupRunnable = Runnable { detachAndDestroyRaw(proxyView) }
            mainHandler.postDelayed(cleanupRunnable, 10_000L)
            proxyView.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    popupView: WebView?,
                    request: WebResourceRequest?,
                ): Boolean {
                    mainHandler.removeCallbacks(cleanupRunnable)
                    val targetUrl = request?.url?.toString().orEmpty()
                    if (targetUrl.startsWith("http://", true) || targetUrl.startsWith("https://", true)) {
                        callbacks.onOpenPopupTab(isPrivate, targetUrl)
                    }
                    mainHandler.post { detachAndDestroyRaw(proxyView) }
                    return true
                }
            }
            transport.webView = proxyView
            resultMsg.sendToTarget()
            return true
        }

        override fun onPermissionRequest(request: PermissionRequest?) {
            if (request == null) return
            mainHandler.post {
                callbacks.onPermissionRequest(tabId, isPrivate, request)
            }
        }

        override fun onGeolocationPermissionsShowPrompt(
            origin: String?,
            callback: GeolocationPermissions.Callback?,
        ) {
            if (origin.isNullOrBlank() || callback == null) {
                callback?.invoke(origin, false, false)
                return
            }
            mainHandler.post {
                callbacks.onGeolocationPermissionRequest(tabId, isPrivate, origin, callback)
            }
        }

        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
            if (view == null || callback == null) return
            if (activeFullscreenCallback != null) {
                runCatching { callback.onCustomViewHidden() }
                return
            }
            activeFullscreenCallback = callback
            mainHandler.post {
                callbacks.onShowFullscreenVideo(view, callback)
            }
        }

        override fun onHideCustomView() {
            activeFullscreenCallback = null
            mainHandler.post {
                callbacks.onHideFullscreenVideo()
            }
        }
    }

    private fun handleExternalScheme(uri: Uri): Boolean {
        if (!generalSettings.openExternalAppsEnabled) {
            return true
        }
        return try {
            val intent = if (uri.scheme.equals("intent", ignoreCase = true)) {
                Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    component = null
                    selector = null
                }
            } else {
                Intent(Intent.ACTION_VIEW, uri)
            }
            val launchContext = contextWrapper.baseContext ?: applicationContext
            if (launchContext === applicationContext) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            launchContext.startActivity(intent)
            true
        } catch (err: Exception) {
            Log.w(TAG, "Unable to handle external URI scheme: ${uri.scheme}", err)
            true
        }
    }

    private fun evictLeastRecentlyUsed(excludingTabId: String) {
        val candidatesToEvict = mutableListOf<ManagedWebView>()
        val iterator = pool.entries.iterator()
        while (pool.size - candidatesToEvict.size >= MAX_ACTIVE_WEBVIEWS && iterator.hasNext()) {
            val (key, entry) = iterator.next()
            if (key == excludingTabId) continue
            iterator.remove()
            lastScrollY.remove(key)
            scrollAccumulator.remove(key)
            pendingScrollRestore.remove(key)
            candidatesToEvict.add(entry)
        }
        candidatesToEvict.forEach { entry ->
            if (!entry.isDestroyed) {
                if (!entry.isPrivate) {
                    saveStateFromView(entry.view)?.let { bundle ->
                        onEvictListener?.invoke(entry.tabId, bundle)
                    }
                }
                destroyEntry(entry, deferDestroy = false)
            }
        }
    }

    private fun saveStateFromView(view: WebView): Bundle? {
        val url = view.url
        if (url.isNullOrBlank() || url == ABOUT_BLANK) return null
        val bundle = Bundle()
        return runCatching {
            val result = view.saveState(bundle)
            if (result != null && !bundle.isEmpty) bundle else null
        }.onFailure { err ->
            Log.w(TAG, "Failed to save WebView state", err)
        }.getOrNull()
    }

    private fun destroyEntry(entry: ManagedWebView, deferDestroy: Boolean) {
        if (entry.isDestroyed) return
        entry.isDestroyed = true
        val view = entry.view
        // Immediately sever callbacks & parent reference so stale events cannot fire.
        runCatching {
            view.setOnScrollChangeListener(null)
            view.handler?.removeCallbacksAndMessages(null)
            view.webViewClient = WebViewClient()
            view.webChromeClient = null
            view.stopLoading()
            view.onPause()
            (view.parent as? ViewGroup)?.removeView(view)
        }
        if (deferDestroy) {
            mainHandler.post { detachAndDestroyRaw(view) }
        } else {
            detachAndDestroyRaw(view)
        }
    }

    private fun detachAndDestroyRaw(view: WebView) {
        runCatching {
            (view.parent as? ViewGroup)?.removeView(view)
            view.removeAllViews()
            view.destroy()
        }.onFailure { err ->
            Log.w(TAG, "WebView destroy error ignored", err)
        }
    }

    private fun isLive(tabId: String, view: WebView): Boolean {
        val entry = pool[tabId] ?: return false
        return !entry.isDestroyed && entry.view === view
    }

    private fun assertMainThread(method: String) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            throw IllegalStateException("WebViewManager.$method must be called on the main thread")
        }
    }

    private inline fun runOnMain(crossinline block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post { block() }
        }
    }

    companion object {
        private const val TAG = "WebViewManager"
        private const val ABOUT_BLANK = "about:blank"
        // Kept lean (3 live renderers) for mid-range phones & memory-constrained emulators.
        const val MAX_ACTIVE_WEBVIEWS = 3
        private const val BAR_FLIP_COOLDOWN_MS = 260L
        const val DARK_WEBVIEW_BG = 0xFF0B0E14.toInt()
        const val LIGHT_WEBVIEW_BG = 0xFFF3F6FB.toInt()
        const val ERROR_RENDERER_CRASHED = -1001
        const val ERROR_RENDERER_KILLED = -1002
        const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    }
}
