package com.example.util

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import com.example.data.SearchEngine
import java.net.URLEncoder

object UrlResolver {
    private const val DEFAULT_SEARCH_PREFIX = "https://www.google.com/search?q="
    private val SCHEME_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://.*")
    private val DOMAIN_REGEX = Regex("^([a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,}(:[0-9]{1,5})?(/.*)?$")
    private val IPV4_REGEX = Regex("^([0-9]{1,3}\\.){3}[0-9]{1,3}(:[0-9]{1,5})?(/.*)?$")
    private val LOCALHOST_REGEX = Regex("^localhost(:[0-9]{1,5})?(/.*)?$", RegexOption.IGNORE_CASE)

    fun looksLikeUrl(rawInput: String): Boolean {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty() || trimmed.contains(' ')) return false
        return SCHEME_REGEX.matches(trimmed) ||
            DOMAIN_REGEX.matches(trimmed) ||
            IPV4_REGEX.matches(trimmed) ||
            LOCALHOST_REGEX.matches(trimmed)
    }

    fun resolve(rawInput: String, searchEngine: SearchEngine = SearchEngine.GOOGLE): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.equals("about:blank", ignoreCase = true)) return "about:blank"

        if (SCHEME_REGEX.matches(trimmed)) {
            return trimmed
        }

        if (looksLikeUrl(trimmed)) {
            val isLocal = LOCALHOST_REGEX.matches(trimmed) || IPV4_REGEX.matches(trimmed)
            val scheme = if (isLocal) "http://" else "https://"
            return scheme + trimmed
        }

        val encoded = try {
            URLEncoder.encode(trimmed, "UTF-8")
        } catch (_: Exception) {
            Uri.encode(trimmed)
        }
        val prefix = searchEngine.searchUrlPrefix.ifBlank { DEFAULT_SEARCH_PREFIX }
        return prefix + encoded
    }

    fun displayHost(url: String): String {
        if (url.isBlank() || url == "about:blank") return ""
        if (isOfflineFile(url)) return "Offline Copy"
        return try {
            val uri = Uri.parse(url)
            val host = uri.host ?: return url
            host.removePrefix("www.")
        } catch (_: Exception) {
            url
        }
    }

    fun isSecure(url: String): Boolean = url.startsWith("https://", ignoreCase = true)

    fun isInsecureHttp(url: String): Boolean = url.startsWith("http://", ignoreCase = true)

    fun isOfflineFile(url: String): Boolean = url.startsWith("file://", ignoreCase = true)

    fun extractClipboardText(context: Context): String? {
        return try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clip = clipboard?.primaryClip ?: return null
            if (clip.itemCount == 0) return null
            val text = clip.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
            if (text.isNullOrEmpty() || text.length > 2048) null else text
        } catch (_: Exception) {
            null
        }
    }
}
