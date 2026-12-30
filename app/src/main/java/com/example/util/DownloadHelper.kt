package com.example.util

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.webkit.URLUtil
import com.example.data.DownloadEntity
import java.util.Locale

data class EnqueuedDownload(
    val systemDownloadId: Long,
    val fileName: String,
    val mimeType: String,
)

data class SystemDownloadStatus(
    val status: String,
    val totalBytes: Long,
    val localUri: String,
)

object DownloadHelper {
    private val UNSAFE_CHARS_REGEX = Regex("[^a-zA-Z0-9._ -]")

    /**
     * Sanitizes server-provided filenames to block path traversal and illegal characters.
     */
    fun sanitizeFileName(rawName: String?): String {
        val candidate = rawName.orEmpty()
            .replace('\\', '/')
            .substringAfterLast('/')
            .trim()
        if (candidate.isEmpty() || candidate == "." || candidate == "..") {
            return "download"
        }
        val cleaned = candidate
            .replace("..", "_")
            .replace(UNSAFE_CHARS_REGEX, "_")
            .trim('.', ' ', '_')
            .take(120)
        return cleaned.ifEmpty { "download" }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.1f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    fun enqueueDownload(
        context: Context,
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?,
    ): EnqueuedDownload? {
        val isHttp = url.startsWith("https://", ignoreCase = true) ||
            url.startsWith("http://", ignoreCase = true)
        if (!isHttp) return null
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return null
        val guessed = runCatching { URLUtil.guessFileName(url, contentDisposition, mimeType) }.getOrNull()
        val safeName = sanitizeFileName(guessed)
        val safeMime = mimeType?.trim().orEmpty()

        return runCatching {
            val request = DownloadManager.Request(Uri.parse(url)).apply {
                setTitle(safeName)
                if (safeMime.isNotEmpty()) setMimeType(safeMime)
                if (!userAgent.isNullOrBlank()) addRequestHeader("User-Agent", userAgent)
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, safeName)
            }
            val id = manager.enqueue(request)
            EnqueuedDownload(
                systemDownloadId = id,
                fileName = safeName,
                mimeType = safeMime,
            )
        }.getOrNull()
    }

    fun queryStatus(context: Context, systemDownloadId: Long): SystemDownloadStatus? {
        if (systemDownloadId < 0L) return null
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return null
        val query = DownloadManager.Query().setFilterById(systemDownloadId)
        return runCatching {
            manager.query(query)?.use { cursor ->
                if (!cursor.moveToFirst()) return null
                val statusCol = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                val sizeCol = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                val uriCol = cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)
                val sysStatus = if (statusCol >= 0) cursor.getInt(statusCol) else DownloadManager.STATUS_RUNNING
                val totalBytes = if (sizeCol >= 0) cursor.getLong(sizeCol).coerceAtLeast(0L) else 0L
                val localUri = if (uriCol >= 0) cursor.getString(uriCol).orEmpty() else ""
                val mapped = when (sysStatus) {
                    DownloadManager.STATUS_SUCCESSFUL -> DownloadEntity.STATUS_COMPLETED
                    DownloadManager.STATUS_FAILED -> DownloadEntity.STATUS_FAILED
                    else -> DownloadEntity.STATUS_RUNNING
                }
                SystemDownloadStatus(status = mapped, totalBytes = totalBytes, localUri = localUri)
            }
        }.getOrNull()
    }

    fun openDownloadedFile(context: Context, item: DownloadEntity): Boolean {
        val intent = buildOpenFileIntent(
            context = context,
            localUri = item.localUri,
            fileName = item.fileName,
            mimeType = item.mimeType,
        )
        if (intent != null) {
            return runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
        val contentUri = if (manager != null && item.systemDownloadId >= 0L) {
            runCatching { manager.getUriForDownloadedFile(item.systemDownloadId) }.getOrNull()
        } else {
            null
        } ?: return openDownloadsApp(context)

        return runCatching {
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, resolveMimeType(item.fileName, item.mimeType))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(viewIntent)
            true
        }.getOrDefault(false)
    }

    fun resolveMimeType(fileName: String, rawMime: String?): String {
        val trimmed = rawMime?.trim().orEmpty()
        if (fileName.endsWith(".apk", ignoreCase = true)) {
            return "application/vnd.android.package-archive"
        }
        if (trimmed.isNotBlank() && trimmed != "*/*") return trimmed
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        val guessed = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
        return guessed?.takeIf { it.isNotBlank() } ?: "*/*"
    }

    fun buildOpenFileIntent(
        context: Context,
        localUri: String?,
        fileName: String,
        mimeType: String?,
    ): Intent? {
        if (localUri.isNullOrBlank()) return null
        val parsed = runCatching { Uri.parse(localUri) }.getOrNull() ?: return null
        val shareUri = if (parsed.scheme.equals("file", ignoreCase = true)) {
            val filePath = parsed.path ?: return null
            val file = java.io.File(filePath)
            if (!file.exists()) return null
            runCatching {
                androidx.core.content.FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file,
                )
            }.getOrNull() ?: return null
        } else {
            parsed
        }
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(shareUri, resolveMimeType(fileName, mimeType))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildOpenFilePendingIntent(
        context: Context,
        localUri: String?,
        fileName: String,
        mimeType: String?,
        requestCode: Int,
    ): android.app.PendingIntent? {
        val intent = buildOpenFileIntent(context, localUri, fileName, mimeType) ?: return null
        return android.app.PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun openDownloadsApp(context: Context): Boolean {
        return runCatching {
            val intent = Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
