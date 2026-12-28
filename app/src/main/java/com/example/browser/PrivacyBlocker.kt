package com.example.browser

import android.net.Uri
import com.example.data.PrivacyRepository

data class BlockMatch(
    val host: String,
    val category: String,
)

data class FraudWarning(
    val url: String,
    val reason: String,
)

/**
 * Lightweight, zero-dependency content & tracker blocker plus local heuristic fraud detector.
 * Runs synchronously inside [android.webkit.WebViewClient.shouldInterceptRequest] with O(1)
 * suffix lookups so scrolling and page loads remain smooth on mid-range phones.
 */
object PrivacyBlocker {
    const val CATEGORY_TRACKER = "Tracker"
    const val CATEGORY_AD = "Ad"

    private val AD_DOMAINS: Set<String> = hashSetOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "pagead2.googlesyndication.com",
        "adnxs.com",
        "ads-twitter.com",
        "advertising.com",
        "amazon-adsystem.com",
        "casalemedia.com",
        "criteo.com",
        "criteo.net",
        "demdex.net",
        "exelator.com",
        "indexww.com",
        "media.net",
        "moatads.com",
        "openx.net",
        "outbrain.com",
        "pubmatic.com",
        "rubiconproject.com",
        "serving-sys.com",
        "sharethrough.com",
        "smartadserver.com",
        "spotxchange.com",
        "taboola.com",
        "tapad.com",
        "teads.tv",
        "unityads.unity3d.com",
        "vungle.com",
        "applovin.com",
        "inmobi.com",
        "popads.net",
        "popcash.net",
        "propellerads.com",
    )

    private val TRACKER_DOMAINS: Set<String> = hashSetOf(
        "google-analytics.com",
        "googletagmanager.com",
        "analytics.google.com",
        "stats.g.doubleclick.net",
        "connect.facebook.net",
        "pixel.facebook.com",
        "graph.facebook.com",
        "tr.facebook.com",
        "analytics.tiktok.com",
        "ads.linkedin.com",
        "px.ads.linkedin.com",
        "snap.licdn.com",
        "sc-static.net",
        "scorecardresearch.com",
        "quantserve.com",
        "quantcount.com",
        "hotjar.com",
        "static.hotjar.com",
        "mixpanel.com",
        "amplitude.com",
        "segment.io",
        "segment.com",
        "branch.io",
        "appsflyer.com",
        "adjust.com",
        "clarity.ms",
        "fullstory.com",
        "heapanalytics.com",
        "mouseflow.com",
        "crazyegg.com",
        "newrelic.com",
        "bam.nr-data.net",
        "chartbeat.com",
        "parsely.com",
        "omtrdc.net",
        "2o7.net",
        "krxd.net",
        "bluekai.com",
        "rlcdn.com",
        "agkn.com",
        "mathtag.com",
        "adsymptotic.com",
        "pinterest.com",
        "ct.pinterest.com",
        "bat.bing.com",
    )

    private val AD_PATH_TOKENS = listOf(
        "/pagead/",
        "/adsbygoogle",
        "/adserver/",
        "/doubleclick/",
        "/banners/ad",
        "/prebid",
    )

    private val TRACKER_PATH_TOKENS = listOf(
        "/pixel.gif",
        "/analytics.js",
        "/gtag/js",
        "/fbevents.js",
        "/collect?v=",
        "/telemetry/",
    )

    /**
     * Checks whether [requestUrl] should be blocked when loaded from [pageUrl].
     * Never blocks first-party requests or pages on [allowlistedHosts].
     */
    fun checkRequest(
        requestUrl: String,
        pageUrl: String?,
        blockAds: Boolean,
        blockTrackers: Boolean,
        allowlistedHosts: Set<String> = emptySet(),
    ): BlockMatch? {
        if (!blockAds && !blockTrackers) return null
        if (!requestUrl.startsWith("http://", ignoreCase = true) &&
            !requestUrl.startsWith("https://", ignoreCase = true)
        ) {
            return null
        }

        val pageHost = extractNormalizedHost(pageUrl.orEmpty())
        if (pageHost.isNotBlank() && pageHost in allowlistedHosts) {
            return null
        }

        val reqUri = runCatching { Uri.parse(requestUrl) }.getOrNull() ?: return null
        val reqHost = PrivacyRepository.normalizeHost(reqUri.host.orEmpty())
        if (reqHost.isBlank()) return null

        // Always allow first-party same-site resources
        if (pageHost.isNotBlank() && isSameSite(pageHost, reqHost)) {
            return null
        }

        val pathAndQuery = (reqUri.encodedPath.orEmpty() + "?" + reqUri.encodedQuery.orEmpty()).lowercase()

        if (blockAds) {
            if (matchesDomainSet(reqHost, AD_DOMAINS)) {
                return BlockMatch(host = reqHost, category = CATEGORY_AD)
            }
            if (AD_PATH_TOKENS.any { pathAndQuery.contains(it) }) {
                return BlockMatch(host = reqHost, category = CATEGORY_AD)
            }
        }

        if (blockTrackers) {
            // Avoid blocking core pinterest.com navigation/assets if not ct.pinterest.com pixel
            if (reqHost == "pinterest.com") {
                if (pathAndQuery.contains("pixel") || pathAndQuery.contains("/v3/")) {
                    return BlockMatch(host = reqHost, category = CATEGORY_TRACKER)
                }
            } else if (matchesDomainSet(reqHost, TRACKER_DOMAINS)) {
                return BlockMatch(host = reqHost, category = CATEGORY_TRACKER)
            }
            if (TRACKER_PATH_TOKENS.any { pathAndQuery.contains(it) }) {
                return BlockMatch(host = reqHost, category = CATEGORY_TRACKER)
            }
        }

        return null
    }

    fun extractNormalizedHost(url: String): String {
        if (url.isBlank() || url.startsWith("file://", ignoreCase = true) || url == "about:blank") {
            return ""
        }
        return runCatching {
            PrivacyRepository.normalizeHost(Uri.parse(url).host.orEmpty())
        }.getOrDefault("")
    }

    fun isSameSite(hostA: String, hostB: String): Boolean {
        val a = PrivacyRepository.normalizeHost(hostA)
        val b = PrivacyRepository.normalizeHost(hostB)
        if (a.isBlank() || b.isBlank()) return false
        if (a == b) return true
        return baseDomain(a) == baseDomain(b)
    }

    private fun baseDomain(host: String): String {
        val parts = host.split('.')
        if (parts.size <= 2) return host
        val secondLast = parts[parts.size - 2]
        val last = parts.last()
        val isCompoundTld = last.length == 2 && secondLast.length <= 3 && parts.size >= 3
        return if (isCompoundTld) {
            parts.takeLast(3).joinToString(".")
        } else {
            parts.takeLast(2).joinToString(".")
        }
    }

    private fun matchesDomainSet(host: String, domainSet: Set<String>): Boolean {
        var candidate = host
        while (candidate.contains('.')) {
            if (candidate in domainSet) return true
            candidate = candidate.substringAfter('.')
        }
        return false
    }
}

/**
 * Local heuristic checks complementing Android WebView Safe Browsing (`onSafeBrowsingHit`).
 * Flags clear phishing indicators like punycode homographs, embedded `@` userinfo tricks,
 * and plain-IP login/verification URLs.
 */
object FraudDetector {
    private val IPV4_HOST = Regex("^([0-9]{1,3}\\.){3}[0-9]{1,3}$")
    private val SUSPICIOUS_PATH_KEYWORDS = listOf(
        "login",
        "signin",
        "sign-in",
        "verify",
        "verification",
        "account-locked",
        "update-payment",
        "reset-password",
        "wallet-connect",
    )

    fun inspectUrl(url: String): FraudWarning? {
        if (!url.startsWith("http://", ignoreCase = true) &&
            !url.startsWith("https://", ignoreCase = true)
        ) {
            return null
        }

        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
        val host = uri.host?.lowercase().orEmpty()
        if (host.isBlank()) return null

        // Localhost / LAN development addresses should never trigger warnings
        if (host == "localhost" || host == "127.0.0.1" || host == "10.0.2.2" ||
            host.startsWith("192.168.") || host.startsWith("10.")
        ) {
            return null
        }

        // 1. Userinfo `@` obfuscation (e.g. https://apple.com@evil.example/login)
        val userInfo = uri.userInfo
        if (!userInfo.isNullOrBlank()) {
            return FraudWarning(
                url = url,
                reason = "This address hides the real website behind an \"@\" symbol, a common phishing technique.",
            )
        }

        // 2. Punycode homograph warning (e.g. xn--pple-43d.com)
        if (host.split('.').any { it.startsWith("xn--") }) {
            return FraudWarning(
                url = url,
                reason = "This domain uses look-alike international characters that may imitate a trusted website.",
            )
        }

        // 3. Raw public IP address with credential/payment keywords
        val path = (uri.encodedPath.orEmpty() + "?" + uri.encodedQuery.orEmpty()).lowercase()
        if (IPV4_HOST.matches(host) && SUSPICIOUS_PATH_KEYWORDS.any { path.contains(it) }) {
            return FraudWarning(
                url = url,
                reason = "This raw IP address asks for sign-in or account verification details.",
            )
        }

        return null
    }
}
