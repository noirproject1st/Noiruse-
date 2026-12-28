package com.example.util

import android.content.Context
import android.content.Intent
import com.example.R

object ShareHelper {
    fun sharePage(context: Context, url: String, title: String?) {
        if (url.isBlank() || url == "about:blank") return
        val shareText = if (!title.isNullOrBlank() && title != url) {
            "$title\n$url"
        } else {
            url
        }
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title?.takeIf { it.isNotBlank() } ?: url)
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        val chooser = Intent.createChooser(
            sendIntent,
            context.getString(R.string.share_chooser_title),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }
}
