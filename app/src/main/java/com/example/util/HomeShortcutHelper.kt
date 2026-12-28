package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import kotlin.math.abs

object HomeShortcutHelper {
    private const val EXTRA_LAUNCH_URL = "noiruse_shortcut_url"

    fun pinShortcutToHomeScreen(context: Context, url: String, title: String): Boolean {
        val safeUrl = url.trim().takeIf { isSafeWebUrl(it) } ?: return false
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) return false
        val host = UrlResolver.displayHost(safeUrl)
        val label = title.trim().ifBlank { host }.take(24)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse(safeUrl)
            putExtra(EXTRA_LAUNCH_URL, safeUrl)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val shortcut = ShortcutInfoCompat.Builder(context, "site_${abs(safeUrl.hashCode())}")
            .setShortLabel(label)
            .setLongLabel(label)
            .setIcon(IconCompat.createWithBitmap(buildMonogramBitmap(host)))
            .setIntent(launchIntent)
            .build()
        return runCatching {
            ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
        }.getOrDefault(false)
    }

    /**
     * Extracts a validated http/https URL from a launch or Home Screen shortcut Intent.
     */
    fun extractSafeLaunchUrl(intent: Intent?): String? {
        if (intent == null) return null
        val fromExtra = intent.getStringExtra(EXTRA_LAUNCH_URL)?.trim()
        if (!fromExtra.isNullOrBlank() && isSafeWebUrl(fromExtra)) {
            return fromExtra
        }
        if (intent.action == Intent.ACTION_VIEW) {
            val data = intent.data?.toString()?.trim()
            if (!data.isNullOrBlank() && isSafeWebUrl(data)) {
                return data
            }
        }
        return null
    }

    fun isSafeWebUrl(url: String): Boolean =
        url.startsWith("https://", ignoreCase = true) ||
            url.startsWith("http://", ignoreCase = true)

    private fun buildMonogramBitmap(seed: String): Bitmap {
        val size = 192
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val palette = intArrayOf(
            Color.parseColor("#0A84FF"),
            Color.parseColor("#30D158"),
            Color.parseColor("#FF9F0A"),
            Color.parseColor("#BF5AF2"),
            Color.parseColor("#FF375F"),
            Color.parseColor("#5AC8FA"),
        )
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette[abs(seed.hashCode()) % palette.size]
        }
        canvas.drawRoundRect(RectF(8f, 8f, size - 8f, size - 8f), 44f, 44f, bgPaint)

        val letter = seed.firstOrNull()?.uppercaseChar()?.toString() ?: "N"
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = 96f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val textY = size / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(letter, size / 2f, textY, textPaint)
        return bitmap
    }
}
