package com.example.util

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.util.Base64
import android.webkit.CookieManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.RandomAccessFile
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

data class DownloadLiveProgress(
    val id: String,
    val fileName: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long,
    val etaSeconds: Long?,
    val segmentCount: Int,
    val supportsResume: Boolean,
    val status: String,
) {
    /** Null when total size is unknown so UI never displays a fake percentage. */
    val progressFraction: Float?
        get() = if (totalBytes > 0L) {
            (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            null
        }
}

/**
 * High-speed OkHttp segmented HTTP Range downloader:
 * - Parallel 4-8 Range connections chosen automatically by file size (1 connection if Range unsupported).
 * - Large 64KB buffer written directly off the main thread via [RandomAccessFile].
 * - Forwards WebView cookies ([CookieManager]), User-Agent, and Referer for login-protected files.
 * - Throttles UI & notification progress callbacks to ~500ms (2x/sec).
 * - Verifies final file length against server Content-Length when known.
 */
object SegmentedDownloadEngine {
    const val STATUS_RUNNING = "running"
    const val STATUS_PAUSED = "paused"
    const val STATUS_WAITING_NETWORK = "waiting_network"
    const val STATUS_COMPLETED = "completed"
    const val STATUS_FAILED = "failed"
    const val STATUS_CANCELLED = "cancelled"

    private const val BUFFER_SIZE = 64 * 1024
    private const val PROGRESS_INTERVAL_MS = 500L
    private const val ONE_MB = 1024L * 1024L

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private val pauseFlags = ConcurrentHashMap<String, AtomicBoolean>()
    private val cancelFlags = ConcurrentHashMap<String, AtomicBoolean>()

    fun pause(downloadId: String) {
        pauseFlags[downloadId]?.set(true)
    }

    fun cancel(downloadId: String) {
        cancelFlags[downloadId]?.set(true)
        pauseFlags[downloadId]?.set(true)
    }

    fun targetFile(context: Context, downloadId: String, fileName: String): File {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(context.filesDir, "Download")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "${downloadId}_${DownloadHelper.sanitizeFileName(fileName)}")
    }

    private fun metaFile(target: File): File = File(target.parentFile, "${target.name}.parts")

    fun deleteFiles(context: Context, downloadId: String, fileName: String) {
        cancel(downloadId)
        val f = targetFile(context, downloadId, fileName)
        runCatching { f.delete() }
        runCatching { metaFile(f).delete() }
    }

    /**
     * Pure planner choosing 1 (unknown/small/no Range), 4 (1-10 MB), 6 (10-50 MB), or 8 (>50 MB)
     * byte ranges covering [0, totalBytes - 1] cleanly with no gaps or overlaps.
     */
    fun planSegments(totalBytes: Long, acceptsRanges: Boolean): List<LongRange> {
        if (!acceptsRanges || totalBytes < ONE_MB) {
            return if (totalBytes > 0L) listOf(0L until totalBytes) else listOf(0L..0L)
        }
        val parts = when {
            totalBytes >= 50L * ONE_MB -> 8
            totalBytes >= 10L * ONE_MB -> 6
            else -> 4
        }
        val chunkSize = totalBytes / parts
        return (0 until parts).map { idx ->
            val start = idx * chunkSize
            val end = if (idx == parts - 1) totalBytes - 1 else (start + chunkSize - 1)
            start..end
        }
    }

    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return ""
        val kb = 1024.0
        val mb = kb * 1024.0
        return when {
            bytesPerSec >= mb -> String.format(Locale.US, "%.1f MB/s", bytesPerSec / mb)
            bytesPerSec >= kb -> String.format(Locale.US, "%.0f KB/s", bytesPerSec / kb)
            else -> "$bytesPerSec B/s"
        }
    }

    fun formatEta(etaSeconds: Long?): String {
        val s = etaSeconds ?: return ""
        if (s <= 0L) return ""
        val h = s / 3600L
        val m = (s % 3600L) / 60L
        val sec = s % 60L
        return when {
            h > 0L -> String.format(Locale.US, "%dh %dm", h, m)
            m > 0L -> String.format(Locale.US, "%dm %ds", m, sec)
            else -> "${sec}s"
        }
    }

    fun formatProgressDetail(progress: DownloadLiveProgress): String {
        val parts = mutableListOf<String>()
        val pct = progress.progressFraction?.let { "${(it * 100f).toInt()}%" }
        if (pct != null && progress.status == STATUS_RUNNING) {
            parts.add(pct)
        }
        val downloadedStr = DownloadHelper.formatBytes(progress.downloadedBytes)
        if (progress.totalBytes > 0L) {
            parts.add("$downloadedStr / ${DownloadHelper.formatBytes(progress.totalBytes)}")
        } else if (progress.downloadedBytes > 0L) {
            parts.add(downloadedStr)
        }
        if (progress.status == STATUS_RUNNING) {
            val speed = formatSpeed(progress.speedBytesPerSec)
            if (speed.isNotEmpty()) parts.add(speed)
            val eta = formatEta(progress.etaSeconds)
            if (eta.isNotEmpty()) parts.add("$eta left")
        }
        return parts.joinToString(" · ")
    }

    private fun buildRequest(
        url: String,
        userAgent: String?,
        referer: String?,
        cookieHeader: String?,
        rangeHeader: String? = null,
    ): Request {
        return Request.Builder()
            .url(url)
            .apply {
                if (!userAgent.isNullOrBlank()) header("User-Agent", userAgent)
                if (!referer.isNullOrBlank()) header("Referer", referer)
                if (!cookieHeader.isNullOrBlank()) header("Cookie", cookieHeader)
                if (!rangeHeader.isNullOrBlank()) header("Range", rangeHeader)
            }
            .build()
    }

    private fun probeServer(
        url: String,
        userAgent: String?,
        referer: String?,
        cookieHeader: String?,
    ): Triple<Long, Boolean, String?> {
        // Try HEAD first
        runCatching {
            val headReq = Request.Builder()
                .url(url)
                .head()
                .apply {
                    if (!userAgent.isNullOrBlank()) header("User-Agent", userAgent)
                    if (!referer.isNullOrBlank()) header("Referer", referer)
                    if (!cookieHeader.isNullOrBlank()) header("Cookie", cookieHeader)
                }
                .build()
            client.newCall(headReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val len = resp.header("Content-Length")?.toLongOrNull()?.takeIf { it > 0L } ?: 0L
                    val accepts = resp.header("Accept-Ranges")?.contains("bytes", ignoreCase = true) == true
                    val mime = resp.header("Content-Type")?.substringBefore(';')?.trim()
                    if (len > 0L) return Triple(len, accepts, mime)
                }
            }
        }
        // Fallback single-byte Range probe for servers blocking HEAD
        runCatching {
            val rangeReq = buildRequest(url, userAgent, referer, cookieHeader, rangeHeader = "bytes=0-0")
            client.newCall(rangeReq).execute().use { resp ->
                val mime = resp.header("Content-Type")?.substringBefore(';')?.trim()
                if (resp.code == 206) {
                    val cr = resp.header("Content-Range").orEmpty()
                    val total = cr.substringAfter('/').toLongOrNull()?.takeIf { it > 0L } ?: 0L
                    return Triple(total, total > 0L, mime)
                }
                val len = resp.header("Content-Length")?.toLongOrNull()?.takeIf { it > 0L } ?: 0L
                val accepts = resp.header("Accept-Ranges")?.contains("bytes", ignoreCase = true) == true
                return Triple(len, accepts, mime)
            }
        }
        return Triple(0L, false, null)
    }

    private fun readPartOffsets(meta: File): LongArray? {
        if (!meta.exists()) return null
        return runCatching {
            val text = meta.readText().trim()
            if (text.isEmpty()) return null
            text.split(',').map { it.trim().toLong() }.toLongArray()
        }.getOrNull()
    }

    private fun savePartOffsets(meta: File, offsets: LongArray) {
        runCatching {
            meta.writeText(offsets.joinToString(","))
        }
    }

    suspend fun download(
        context: Context,
        downloadId: String,
        url: String,
        fileName: String,
        userAgent: String? = null,
        referer: String? = null,
        onProgress: (DownloadLiveProgress) -> Unit,
    ): Result<Pair<Uri, Long>> = withContext(Dispatchers.IO) {
        val paused = AtomicBoolean(false)
        val cancelled = AtomicBoolean(false)
        pauseFlags[downloadId] = paused
        cancelFlags[downloadId] = cancelled

        val target = targetFile(context, downloadId, fileName)
        val meta = metaFile(target)
        val cookies = runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull()

        try {
            val (totalBytes, acceptsRanges, _) = probeServer(url, userAgent, referer, cookies)
            val segments = planSegments(totalBytes, acceptsRanges)
            val isSegmented = segments.size > 1 && totalBytes > 0L

            if (!isSegmented) {
                val existing = if (acceptsRanges && target.exists()) target.length() else 0L
                val req = buildRequest(
                    url = url,
                    userAgent = userAgent,
                    referer = referer,
                    cookieHeader = cookies,
                    rangeHeader = if (existing > 0L) "bytes=$existing-" else null,
                )
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful && resp.code != 206) {
                        return@withContext Result.failure(IllegalStateException("HTTP ${resp.code}"))
                    }
                    val actualStart = if (resp.code == 206) existing else 0L
                    if (resp.code == 200 && target.exists()) target.delete()
                    val body = resp.body ?: return@withContext Result.failure(IllegalStateException("Empty body"))
                    val bodyLen = body.contentLength().takeIf { it > 0L } ?: 0L
                    val expectedTotal = when {
                        totalBytes > 0L -> totalBytes
                        resp.code == 206 && bodyLen > 0L -> actualStart + bodyLen
                        bodyLen > 0L -> bodyLen
                        else -> 0L
                    }

                    var downloaded = actualStart
                    val startMs = System.currentTimeMillis()
                    var lastEmitMs = 0L
                    var lastBytes = downloaded

                    RandomAccessFile(target, "rw").use { raf ->
                        raf.seek(actualStart)
                        body.byteStream().use { input ->
                            val buf = ByteArray(BUFFER_SIZE)
                            while (!paused.get()) {
                                val read = input.read(buf)
                                if (read == -1) break
                                raf.write(buf, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastEmitMs >= PROGRESS_INTERVAL_MS) {
                                    val elapsed = ((now - lastEmitMs).coerceAtLeast(1L)).toDouble() / 1000.0
                                    val speed = if (lastEmitMs == 0L) {
                                        val totalElapsed = ((now - startMs).coerceAtLeast(1L)).toDouble() / 1000.0
                                        ((downloaded - actualStart) / totalElapsed).toLong()
                                    } else {
                                        ((downloaded - lastBytes) / elapsed).toLong()
                                    }
                                    val eta = if (expectedTotal > 0L && speed > 0L) {
                                        ((expectedTotal - downloaded).coerceAtLeast(0L)) / speed
                                    } else {
                                        null
                                    }
                                    lastEmitMs = now
                                    lastBytes = downloaded
                                    onProgress(
                                        DownloadLiveProgress(
                                            id = downloadId,
                                            fileName = fileName,
                                            downloadedBytes = downloaded,
                                            totalBytes = expectedTotal,
                                            speedBytesPerSec = speed.coerceAtLeast(0L),
                                            etaSeconds = eta,
                                            segmentCount = 1,
                                            supportsResume = acceptsRanges,
                                            status = STATUS_RUNNING,
                                        ),
                                    )
                                }
                            }
                        }
                    }

                    if (cancelled.get()) {
                        runCatching { target.delete() }
                        return@withContext Result.failure(CancelledException())
                    }
                    if (paused.get()) {
                        return@withContext Result.failure(
                            PausedException(downloaded, expectedTotal, acceptsRanges),
                        )
                    }
                    if (expectedTotal > 0L && target.length() != expectedTotal) {
                        return@withContext Result.failure(
                            SizeMismatchException(expectedTotal, target.length()),
                        )
                    }
                    onProgress(
                        DownloadLiveProgress(
                            id = downloadId,
                            fileName = fileName,
                            downloadedBytes = target.length(),
                            totalBytes = target.length(),
                            speedBytesPerSec = 0L,
                            etaSeconds = 0L,
                            segmentCount = 1,
                            supportsResume = acceptsRanges,
                            status = STATUS_COMPLETED,
                        ),
                    )
                    return@withContext Result.success(Uri.fromFile(target) to target.length())
                }
            }

            // Parallel segmented download (4-8 parts)
            val savedOffsets = readPartOffsets(meta)
            val offsets = if (savedOffsets != null && savedOffsets.size == segments.size) {
                savedOffsets
            } else {
                LongArray(segments.size) { 0L }
            }
            if (!target.exists() || target.length() != totalBytes) {
                RandomAccessFile(target, "rw").use { it.setLength(totalBytes) }
                if (savedOffsets == null || savedOffsets.size != segments.size) {
                    savePartOffsets(meta, offsets)
                }
            }

            val initialDone = offsets.sum()
            val totalDone = AtomicLong(initialDone)
            val startMs = System.currentTimeMillis()
            val lastEmitMs = AtomicLong(startMs)
            val lastEmitBytes = AtomicLong(initialDone)
            val progressLock = Any()

            fun emitIfDue(force: Boolean = false) {
                val now = System.currentTimeMillis()
                val prev = lastEmitMs.get()
                if (!force && now - prev < PROGRESS_INTERVAL_MS) return
                synchronized(progressLock) {
                    val current = totalDone.get()
                    val elapsedMs = (now - lastEmitMs.get()).coerceAtLeast(1L)
                    if (!force && elapsedMs < PROGRESS_INTERVAL_MS) return
                    val deltaBytes = (current - lastEmitBytes.get()).coerceAtLeast(0L)
                    val speed = ((deltaBytes.toDouble() / elapsedMs.toDouble()) * 1000.0).toLong()
                    val eta = if (speed > 0L) ((totalBytes - current).coerceAtLeast(0L)) / speed else null
                    lastEmitMs.set(now)
                    lastEmitBytes.set(current)
                    savePartOffsets(meta, offsets.clone())
                    onProgress(
                        DownloadLiveProgress(
                            id = downloadId,
                            fileName = fileName,
                            downloadedBytes = current,
                            totalBytes = totalBytes,
                            speedBytesPerSec = speed,
                            etaSeconds = eta,
                            segmentCount = segments.size,
                            supportsResume = true,
                            status = STATUS_RUNNING,
                        ),
                    )
                }
            }

            emitIfDue(force = true)

            coroutineScope {
                segments.mapIndexed { idx, range ->
                    async(Dispatchers.IO) {
                        val segmentLen = range.last - range.first + 1L
                        val alreadyDone = offsets[idx].coerceIn(0L, segmentLen)
                        if (alreadyDone >= segmentLen) return@async

                        val startPos = range.first + alreadyDone
                        val endPos = range.last
                        val req = buildRequest(
                            url = url,
                            userAgent = userAgent,
                            referer = referer,
                            cookieHeader = cookies,
                            rangeHeader = "bytes=$startPos-$endPos",
                        )
                        client.newCall(req).execute().use { resp ->
                            if (resp.code != 206 && resp.code != 200) {
                                throw IllegalStateException("HTTP ${resp.code} on segment $idx")
                            }
                            val body = resp.body ?: throw IllegalStateException("Empty body on segment $idx")
                            RandomAccessFile(target, "rw").use { raf ->
                                raf.seek(startPos)
                                body.byteStream().use { input ->
                                    val buf = ByteArray(BUFFER_SIZE)
                                    while (!paused.get()) {
                                        val read = input.read(buf)
                                        if (read == -1) break
                                        raf.write(buf, 0, read)
                                        offsets[idx] += read.toLong()
                                        totalDone.addAndGet(read.toLong())
                                        emitIfDue()
                                    }
                                }
                            }
                        }
                    }
                }.awaitAll()
            }

            if (cancelled.get()) {
                runCatching { target.delete() }
                runCatching { meta.delete() }
                return@withContext Result.failure(CancelledException())
            }
            if (paused.get()) {
                savePartOffsets(meta, offsets)
                return@withContext Result.failure(PausedException(totalDone.get(), totalBytes, true))
            }

            // Final integrity check
            val actualSize = target.length()
            if (actualSize != totalBytes) {
                return@withContext Result.failure(SizeMismatchException(totalBytes, actualSize))
            }
            runCatching { meta.delete() }
            onProgress(
                DownloadLiveProgress(
                    id = downloadId,
                    fileName = fileName,
                    downloadedBytes = actualSize,
                    totalBytes = actualSize,
                    speedBytesPerSec = 0L,
                    etaSeconds = 0L,
                    segmentCount = segments.size,
                    supportsResume = true,
                    status = STATUS_COMPLETED,
                ),
            )
            Result.success(Uri.fromFile(target) to actualSize)
        } catch (err: Exception) {
            if (cancelled.get()) {
                runCatching { target.delete() }
                runCatching { meta.delete() }
                Result.failure(CancelledException())
            } else if (paused.get()) {
                Result.failure(PausedException(target.length(), 0L, true))
            } else {
                Result.failure(err)
            }
        } finally {
            pauseFlags.remove(downloadId)
            cancelFlags.remove(downloadId)
        }
    }

    /**
     * Decodes a `data:` URI (including bridged `blob:` downloads) directly to app-specific Downloads.
     */
    suspend fun saveDataUrl(
        context: Context,
        downloadId: String,
        dataUrl: String,
        suggestedName: String,
    ): Result<Triple<Uri, Long, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val commaIdx = dataUrl.indexOf(',')
            require(commaIdx > 5) { "Invalid data URL" }
            val header = dataUrl.substring(5, commaIdx)
            val isBase64 = header.contains(";base64", ignoreCase = true)
            val mime = header.substringBefore(';').ifBlank { "application/octet-stream" }
            val payload = dataUrl.substring(commaIdx + 1)
            val bytes = if (isBase64) {
                Base64.decode(payload, Base64.DEFAULT)
            } else {
                Uri.decode(payload).toByteArray(Charsets.UTF_8)
            }
            val file = targetFile(context, downloadId, suggestedName)
            file.writeBytes(bytes)
            Triple(Uri.fromFile(file), file.length(), mime)
        }
    }

    class PausedException(
        val downloadedBytes: Long,
        val totalBytes: Long,
        val supportsResume: Boolean,
    ) : Exception("Paused")

    class CancelledException : Exception("Cancelled")

    class SizeMismatchException(
        val expected: Long,
        val actual: Long,
    ) : Exception("Expected $expected bytes, got $actual bytes")
}
