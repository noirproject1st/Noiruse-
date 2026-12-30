package com.example.util

import android.net.http.SslCertificate
import android.webkit.WebView
import java.text.DateFormat

data class ConnectionSecurityInfo(
    val host: String,
    val protocol: String,
    val isSecure: Boolean,
    val issuedTo: String?,
    val issuedBy: String?,
    val validUntil: String?,
)

object ConnectionSecurityHelper {
    fun inspect(webView: WebView?, url: String): ConnectionSecurityInfo {
        val host = UrlResolver.displayHost(url).ifBlank { "localhost" }
        val isHttps = url.startsWith("https://", ignoreCase = true)
        val protocol = when {
            isHttps -> "HTTPS (TLS)"
            url.startsWith("http://", ignoreCase = true) -> "HTTP (Unencrypted)"
            url.startsWith("file://", ignoreCase = true) -> "Local Archive"
            else -> "Internal"
        }
        val cert: SslCertificate? = runCatching { webView?.certificate }.getOrNull()
        val issuedTo = cert?.issuedTo?.cName?.takeIf { it.isNotBlank() }
        val issuedBy = cert?.issuedBy?.cName?.takeIf { it.isNotBlank() }
            ?: cert?.issuedBy?.oName?.takeIf { it.isNotBlank() }
        val validUntil = cert?.validNotAfterDate?.let { date ->
            runCatching { DateFormat.getDateInstance(DateFormat.MEDIUM).format(date) }.getOrNull()
        }
        return ConnectionSecurityInfo(
            host = host,
            protocol = protocol,
            isSecure = isHttps,
            issuedTo = issuedTo,
            issuedBy = issuedBy,
            validUntil = validUntil,
        )
    }
}
