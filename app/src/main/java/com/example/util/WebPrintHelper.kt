package com.example.util

import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView

object WebPrintHelper {
    fun printWebView(context: Context, webView: WebView?, documentTitle: String): Boolean {
        val view = webView ?: return false
        val manager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return false
        val jobName = documentTitle.trim().ifBlank { "Noir Browser Page" }.take(64)
        return runCatching {
            val adapter = view.createPrintDocumentAdapter(jobName)
            manager.print(jobName, adapter, PrintAttributes.Builder().build())
            true
        }.getOrDefault(false)
    }
}
