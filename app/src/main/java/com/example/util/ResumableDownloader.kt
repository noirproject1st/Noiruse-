package com.example.util

import android.content.Context
import android.net.Uri
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

data class ResumableProgress(
    val downloadedBytes: Long,
    val totalBytes: Long,
    val supportsResume: Boolean,
)

/**
 * Lightweight HTTP Range-capable downloader supporting genuine pause & resume.
 * Stores partial bytes in app-specific Downloads folder so no broad storage permissions are needed.
 */
object ResumableDownloader {
    private val cancelFlags = ConcurrentHashMap<String, AtomicBoolean>()

    fun pause(downloadId: String) {
        cancelFlags[downloadId]?.set(true)
    }

    fun partFile(context: Context, downloadId: String, fileName: String): File {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "${downloadId}_${DownloadHelper.sanitizeFileName(fileName)}")
    }

    fun deleteFile(context: Context, downloadId: String, fileName: String) {
        pause(downloadId)
        runCatching { partFile(context, downloadId, fileName).delete() }
    }

    suspend fun download(
        context: Context,
        downloadId: String,
        url: String,
        fileName: String,
        userAgent: String? = null,
        onProgress: (ResumableProgress) -> Unit,
    ): Result<Pair<Uri, Long>> = withContext(Dispatchers.IO) {
        val flag = AtomicBoolean(false)
        cancelFlags[downloadId] = flag
        val target = partFile(context, downloadId, fileName)
        var existingBytes = if (target.exists()) target.length() else 0L
        var supportsResume = false

        var connection: HttpURLConnection? = null
        try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 20_000
                instanceFollowRedirects = true
                if (!userAgent.isNullOrBlank()) setRequestProperty("User-Agent", userAgent)
                if (existingBytes > 0L) {
                    setRequestProperty("Range", "bytes=$existingBytes-")
                }
            }
            connection.connect()
            val code = connection.responseCode
            val acceptRanges = connection.getHeaderField("Accept-Ranges").orEmpty()
            supportsResume = acceptRanges.contains("bytes", ignoreCase = true) || code == HttpURLConnection.HTTP_PARTIAL

            if (code == HttpURLConnection.HTTP_OK && existingBytes > 0L) {
                // Server ignored Range header; restart cleanly.
                existingBytes = 0L
                target.delete()
            } else if (code != HttpURLConnection.HTTP_OK && code != HttpURLConnection.HTTP_PARTIAL) {
                return@withContext Result.failure(IllegalStateException("HTTP $code"))
            }

            val contentLen = connection.contentLengthLong.takeIf { it > 0L } ?: 0L
            val totalBytes = when {
                code == HttpURLConnection.HTTP_PARTIAL && contentLen > 0L -> existingBytes + contentLen
                else -> contentLen
            }

            var downloaded = existingBytes
            RandomAccessFile(target, "rw").use { raf ->
                raf.seek(existingBytes)
                connection.inputStream.use { input ->
                    val buffer = ByteArray(16 * 1024)
                    var lastEmit = 0L
                    while (!flag.get()) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        raf.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmit >= 250L) {
                            lastEmit = now
                            onProgress(ResumableProgress(downloaded, totalBytes, supportsResume))
                        }
                    }
                }
            }

            if (flag.get()) {
                onProgress(ResumableProgress(downloaded, totalBytes, supportsResume))
                return@withContext Result.failure(PausedException(downloaded, totalBytes, supportsResume))
            }

            onProgress(ResumableProgress(downloaded, downloaded.coerceAtLeast(totalBytes), supportsResume))
            Result.success(Uri.fromFile(target) to downloaded)
        } catch (err: Exception) {
            Result.failure(err)
        } finally {
            cancelFlags.remove(downloadId)
            runCatching { connection?.disconnect() }
        }
    }

    class PausedException(
        val downloadedBytes: Long,
        val totalBytes: Long,
        val supportsResume: Boolean,
    ) : Exception("Paused")
}
