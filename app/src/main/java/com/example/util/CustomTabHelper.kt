package com.example.util

import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent

object CustomTabHelper {
    private val GOOGLE_AUTH_HOSTS = setOf(
        "accounts.google.com",
        "accounts.youtube.com",
        "myaccount.google.com",
    )

    fun isGoogleSignInUrl(url: String): Boolean {
        if (!url.startsWith("https://", ignoreCase = true) &&
            !url.startsWith("http://", ignoreCase = true)
        ) {
            return false
        }
        val host = runCatching { Uri.parse(url).host?.lowercase().orEmpty() }.getOrDefault("")
        if (host in GOOGLE_AUTH_HOSTS) return true
        return host.endsWith(".google.com") &&
            (url.contains("/signin", ignoreCase = true) || url.contains("/o/oauth2", ignoreCase = true))
    }

    /**
     * Opens [url] in a Chrome Custom Tab without spoofing WebView user agent.
     * Sessions inside Custom Tabs remain isolated from Android WebView tabs.
     */
    fun openInCustomTab(context: Context, url: String): Boolean {
        if (!url.startsWith("https://", ignoreCase = true) &&
            !url.startsWith("http://", ignoreCase = true)
        ) {
            return false
        }
        return runCatching {
            val intent = CustomTabsIntent.Builder()
                .setShowTitle(true)
                .setShareState(CustomTabsIntent.SHARE_STATE_ON)
                .build()
            intent.launchUrl(context, Uri.parse(url))
            true
        }.getOrDefault(false)
    }
}
