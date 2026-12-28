package com.example.browser

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewDatabase

/**
 * Executes real Android WebView data cleanup operations.
 *
 * Note on Android WebView architecture: standard WebView instances within one process share
 * a single [CookieManager] and [WebStorage] store. Clearing cookies or site storage affects
 * all tabs in the app, which we surface transparently to the user in the Clear Data sheet.
 */
object ClearDataHelper {
    fun clearCookiesAndSiteData(onComplete: (() -> Unit)? = null) {
        runCatching {
            val cookieManager = CookieManager.getInstance()
            cookieManager.removeAllCookies {
                cookieManager.flush()
                runCatching { WebStorage.getInstance().deleteAllData() }
                onComplete?.invoke()
            }
        }.onFailure {
            runCatching { WebStorage.getInstance().deleteAllData() }
            onComplete?.invoke()
        }
    }

    fun clearCacheAndFormData(context: Context, webViews: List<WebView>) {
        webViews.forEach { view ->
            runCatching {
                view.clearCache(true)
                view.clearFormData()
            }
        }
        runCatching {
            @Suppress("DEPRECATION")
            WebViewDatabase.getInstance(context).clearFormData()
        }
        runCatching {
            @Suppress("DEPRECATION")
            WebViewDatabase.getInstance(context).clearHttpAuthUsernamePassword()
        }
    }

    fun clearSessionTracesForPrivateExit(context: Context, privateViews: List<WebView>) {
        privateViews.forEach { view ->
            runCatching {
                view.clearHistory()
                view.clearFormData()
                view.clearCache(true)
            }
        }
        runCatching {
            @Suppress("DEPRECATION")
            WebViewDatabase.getInstance(context).clearFormData()
        }
    }
}
