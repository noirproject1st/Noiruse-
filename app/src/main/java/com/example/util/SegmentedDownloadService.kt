package com.example.util

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.DownloadEntity
import com.example.data.NoiruseDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Foreground Service (`dataSync`) executing OkHttp segmented downloads reliably even when
 * Noiruse is minimized or the screen is off.
 * Supports Pause, Resume, Cancel from both the app and notification, plus automatic resume
 * when connectivity returns.
 */
class SegmentedDownloadService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var notificationManager: NotificationManager
    private lateinit var connectivityMonitor: ConnectivityMonitor

    private data class ActiveTask(
        val id: String,
        val url: String,
        val fileName: String,
        val mimeType: String,
        val userAgent: String?,
        val referer: String?,
        val isPrivate: Boolean,
    )

    private val tasks = ConcurrentHashMap<String, ActiveTask>()
    private val waitingForNetwork = ConcurrentHashMap<String, ActiveTask>()

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(NotificationManager::class.java)
        createChannel()
        connectivityMonitor = ConnectivityMonitor(applicationContext)
        serviceScope.launch {
            connectivityMonitor.isOnline.collect { online ->
                if (online && waitingForNetwork.isNotEmpty()) {
                    val toResume = waitingForNetwork.values.toList()
                    waitingForNetwork.clear()
                    toResume.forEach { task ->
                        launchTask(task)
                    }
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val id = intent.getStringExtra(EXTRA_ID) ?: return START_NOT_STICKY
                val url = intent.getStringExtra(EXTRA_URL) ?: return START_NOT_STICKY
                val fileName = intent.getStringExtra(EXTRA_FILE_NAME) ?: "download"
                val mimeType = intent.getStringExtra(EXTRA_MIME_TYPE).orEmpty()
                val userAgent = intent.getStringExtra(EXTRA_USER_AGENT)
                val referer = intent.getStringExtra(EXTRA_REFERER)
                val isPrivate = intent.getBooleanExtra(EXTRA_IS_PRIVATE, false)
                val task = ActiveTask(id, url, fileName, mimeType, userAgent, referer, isPrivate)
                promoteToForeground(id, fileName)
                launchTask(task)
            }

            ACTION_PAUSE -> {
                val id = intent.getStringExtra(EXTRA_ID) ?: return START_NOT_STICKY
                waitingForNetwork.remove(id)
                SegmentedDownloadEngine.pause(id)
            }

            ACTION_RESUME -> {
                val id = intent.getStringExtra(EXTRA_ID) ?: return START_NOT_STICKY
                val url = intent.getStringExtra(EXTRA_URL) ?: return START_NOT_STICKY
                val fileName = intent.getStringExtra(EXTRA_FILE_NAME) ?: "download"
                val mimeType = intent.getStringExtra(EXTRA_MIME_TYPE).orEmpty()
                val userAgent = intent.getStringExtra(EXTRA_USER_AGENT)
                val referer = intent.getStringExtra(EXTRA_REFERER)
                val isPrivate = intent.getBooleanExtra(EXTRA_IS_PRIVATE, false)
                val task = ActiveTask(id, url, fileName, mimeType, userAgent, referer, isPrivate)
                promoteToForeground(id, fileName)
                launchTask(task)
            }

            ACTION_CANCEL -> {
                val id = intent.getStringExtra(EXTRA_ID) ?: return START_NOT_STICKY
                val fileName = tasks[id]?.fileName
                    ?: waitingForNetwork[id]?.fileName
                    ?: intent.getStringExtra(EXTRA_FILE_NAME)
                    ?: "download"
                waitingForNetwork.remove(id)
                tasks.remove(id)
                SegmentedDownloadEngine.deleteFiles(applicationContext, id, fileName)
                updateProgress(
                    DownloadLiveProgress(
                        id = id,
                        fileName = fileName,
                        downloadedBytes = 0L,
                        totalBytes = 0L,
                        speedBytesPerSec = 0L,
                        etaSeconds = null,
                        segmentCount = 1,
                        supportsResume = false,
                        status = SegmentedDownloadEngine.STATUS_CANCELLED,
                    ),
                )
                serviceScope.launch {
                    runCatching {
                        NoiruseDatabase.getInstance(applicationContext).downloadDao().deleteById(id)
                    }
                }
                notificationManager.cancel(id.hashCode())
                stopIfIdle()
            }
        }
        return START_NOT_STICKY
    }

    private fun launchTask(task: ActiveTask) {
        tasks[task.id] = task
        waitingForNetwork.remove(task.id)
        val initial = DownloadLiveProgress(
            id = task.id,
            fileName = task.fileName,
            downloadedBytes = 0L,
            totalBytes = 0L,
            speedBytesPerSec = 0L,
            etaSeconds = null,
            segmentCount = 1,
            supportsResume = false,
            status = SegmentedDownloadEngine.STATUS_RUNNING,
        )
        updateProgress(initial)
        notificationManager.notify(task.id.hashCode(), buildProgressNotification(task, initial))

        serviceScope.launch {
            val db = NoiruseDatabase.getInstance(applicationContext).downloadDao()
            if (!task.isPrivate) {
                runCatching {
                    db.updateStatus(
                        id = task.id,
                        status = DownloadEntity.STATUS_RUNNING,
                        sizeBytes = 0L,
                        localUri = "",
                    )
                }
            }

            val result = SegmentedDownloadEngine.download(
                context = applicationContext,
                downloadId = task.id,
                url = task.url,
                fileName = task.fileName,
                userAgent = task.userAgent,
                referer = task.referer,
                onProgress = { progress ->
                    updateProgress(progress)
                    notificationManager.notify(task.id.hashCode(), buildProgressNotification(task, progress))
                },
            )

            tasks.remove(task.id)
            result.onSuccess { (uri, totalBytes) ->
                if (!task.isPrivate) {
                    runCatching {
                        db.updateStatus(
                            id = task.id,
                            status = DownloadEntity.STATUS_COMPLETED,
                            sizeBytes = totalBytes,
                            localUri = uri.toString(),
                        )
                    }
                }
                notificationManager.notify(
                    task.id.hashCode(),
                    buildCompletedNotification(task, uri, totalBytes),
                )
            }.onFailure { err ->
                when (err) {
                    is SegmentedDownloadEngine.PausedException -> {
                        val pausedState = DownloadLiveProgress(
                            id = task.id,
                            fileName = task.fileName,
                            downloadedBytes = err.downloadedBytes,
                            totalBytes = err.totalBytes,
                            speedBytesPerSec = 0L,
                            etaSeconds = null,
                            segmentCount = 1,
                            supportsResume = err.supportsResume,
                            status = SegmentedDownloadEngine.STATUS_PAUSED,
                        )
                        updateProgress(pausedState)
                        if (!task.isPrivate) {
                            runCatching {
                                db.updateStatus(
                                    id = task.id,
                                    status = DownloadEntity.STATUS_PAUSED,
                                    sizeBytes = err.totalBytes.coerceAtLeast(err.downloadedBytes),
                                    localUri = Uri.fromFile(
                                        SegmentedDownloadEngine.targetFile(applicationContext, task.id, task.fileName),
                                    ).toString(),
                                )
                            }
                        }
                        notificationManager.notify(
                            task.id.hashCode(),
                            buildPausedNotification(task, pausedState),
                        )
                    }

                    is SegmentedDownloadEngine.CancelledException -> {
                        notificationManager.cancel(task.id.hashCode())
                    }

                    else -> {
                        val offline = !connectivityMonitor.checkCurrentConnectivity()
                        if (offline) {
                            waitingForNetwork[task.id] = task
                            val waiting = initial.copy(status = SegmentedDownloadEngine.STATUS_WAITING_NETWORK)
                            updateProgress(waiting)
                            notificationManager.notify(
                                task.id.hashCode(),
                                buildPausedNotification(task, waiting, waitingForNet = true),
                            )
                        } else {
                            val failed = initial.copy(status = SegmentedDownloadEngine.STATUS_FAILED)
                            updateProgress(failed)
                            if (!task.isPrivate) {
                                runCatching {
                                    db.updateStatus(
                                        id = task.id,
                                        status = DownloadEntity.STATUS_FAILED,
                                        sizeBytes = 0L,
                                        localUri = "",
                                    )
                                }
                            }
                            notificationManager.notify(
                                task.id.hashCode(),
                                buildFailedNotification(task),
                            )
                        }
                    }
                }
            }
            stopIfIdle()
        }
    }

    private fun promoteToForeground(id: String, fileName: String) {
        val placeholder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(fileName)
            .setContentText(getString(R.string.download_status_running))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent())
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                startForeground(
                    id.hashCode(),
                    placeholder,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
                )
            }.onFailure {
                startForeground(id.hashCode(), placeholder)
            }
        } else {
            startForeground(id.hashCode(), placeholder)
        }
    }

    private fun buildProgressNotification(
        task: ActiveTask,
        progress: DownloadLiveProgress,
    ): Notification {
        val pct = progress.progressFraction?.let { (it * 100f).toInt() }
        val detail = SegmentedDownloadEngine.formatProgressDetail(progress)
            .ifBlank { getString(R.string.download_status_running) }
        val pauseIntent = actionPendingIntent(task, ACTION_PAUSE, task.id.hashCode() + 1)
        val cancelIntent = actionPendingIntent(task, ACTION_CANCEL, task.id.hashCode() + 2)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(task.fileName)
            .setContentText(detail)
            .setSubText(if (progress.segmentCount > 1) "${progress.segmentCount}×" else null)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent())
            .setProgress(100, pct ?: 0, pct == null)
            .addAction(0, getString(R.string.download_pause), pauseIntent)
            .addAction(0, getString(R.string.download_cancel), cancelIntent)
            .build()
    }

    private fun buildPausedNotification(
        task: ActiveTask,
        progress: DownloadLiveProgress,
        waitingForNet: Boolean = false,
    ): Notification {
        val resumeIntent = actionPendingIntent(task, ACTION_RESUME, task.id.hashCode() + 3)
        val cancelIntent = actionPendingIntent(task, ACTION_CANCEL, task.id.hashCode() + 4)
        val titleText = if (waitingForNet) {
            getString(R.string.download_status_waiting_network)
        } else {
            getString(R.string.download_status_paused)
        }
        val detail = SegmentedDownloadEngine.formatProgressDetail(progress).ifBlank { titleText }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(task.fileName)
            .setContentText(detail)
            .setOngoing(false)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent())
            .addAction(0, getString(R.string.download_resume), resumeIntent)
            .addAction(0, getString(R.string.download_cancel), cancelIntent)
            .build()
    }

    private fun buildCompletedNotification(
        task: ActiveTask,
        uri: Uri,
        totalBytes: Long,
    ): Notification {
        val openIntent = DownloadHelper.buildOpenFilePendingIntent(
            context = applicationContext,
            localUri = uri.toString(),
            fileName = task.fileName,
            mimeType = task.mimeType,
            requestCode = task.id.hashCode() + 5,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(task.fileName)
            .setContentText("${getString(R.string.download_status_completed)} · ${DownloadHelper.formatBytes(totalBytes)}")
            .setAutoCancel(true)
            .setContentIntent(openIntent ?: openAppIntent())
            .build()
    }

    private fun buildFailedNotification(task: ActiveTask): Notification {
        val retryIntent = actionPendingIntent(task, ACTION_RESUME, task.id.hashCode() + 6)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle(task.fileName)
            .setContentText(getString(R.string.download_status_failed))
            .setAutoCancel(true)
            .setContentIntent(openAppIntent())
            .addAction(0, getString(R.string.action_retry), retryIntent)
            .build()
    }

    private fun actionPendingIntent(task: ActiveTask, action: String, reqCode: Int): PendingIntent {
        val intent = Intent(this, SegmentedDownloadService::class.java).apply {
            this.action = action
            putExtra(EXTRA_ID, task.id)
            putExtra(EXTRA_URL, task.url)
            putExtra(EXTRA_FILE_NAME, task.fileName)
            putExtra(EXTRA_MIME_TYPE, task.mimeType)
            putExtra(EXTRA_USER_AGENT, task.userAgent)
            putExtra(EXTRA_REFERER, task.referer)
            putExtra(EXTRA_IS_PRIVATE, task.isPrivate)
        }
        return PendingIntent.getService(
            this,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun openAppIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            this,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun stopIfIdle() {
        if (tasks.isEmpty() && waitingForNetwork.isEmpty()) {
            stopForeground(STOP_FOREGROUND_DETACH)
            stopSelf()
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.download_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.download_channel_desc)
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        connectivityMonitor.release()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "noiruse_downloads_channel"
        private const val ACTION_START = "com.example.action.DOWNLOAD_START"
        private const val ACTION_PAUSE = "com.example.action.DOWNLOAD_PAUSE"
        private const val ACTION_RESUME = "com.example.action.DOWNLOAD_RESUME"
        private const val ACTION_CANCEL = "com.example.action.DOWNLOAD_CANCEL"

        private const val EXTRA_ID = "id"
        private const val EXTRA_URL = "url"
        private const val EXTRA_FILE_NAME = "file_name"
        private const val EXTRA_MIME_TYPE = "mime_type"
        private const val EXTRA_USER_AGENT = "user_agent"
        private const val EXTRA_REFERER = "referer"
        private const val EXTRA_IS_PRIVATE = "is_private"

        private val _progressFlow = MutableStateFlow<Map<String, DownloadLiveProgress>>(emptyMap())
        val progressFlow: StateFlow<Map<String, DownloadLiveProgress>> = _progressFlow.asStateFlow()

        private fun updateProgress(item: DownloadLiveProgress) {
            val next = _progressFlow.value.toMutableMap()
            next[item.id] = item
            _progressFlow.value = next
        }

        fun clearProgress(id: String) {
            val next = _progressFlow.value.toMutableMap()
            next.remove(id)
            _progressFlow.value = next
        }

        fun startDownload(
            context: Context,
            id: String,
            url: String,
            fileName: String,
            mimeType: String,
            userAgent: String?,
            referer: String?,
            isPrivate: Boolean,
        ) {
            val intent = Intent(context, SegmentedDownloadService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_ID, id)
                putExtra(EXTRA_URL, url)
                putExtra(EXTRA_FILE_NAME, fileName)
                putExtra(EXTRA_MIME_TYPE, mimeType)
                putExtra(EXTRA_USER_AGENT, userAgent)
                putExtra(EXTRA_REFERER, referer)
                putExtra(EXTRA_IS_PRIVATE, isPrivate)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching { context.startForegroundService(intent) }
                    .onFailure { context.startService(intent) }
            } else {
                context.startService(intent)
            }
        }

        fun pauseDownload(context: Context, id: String) {
            val intent = Intent(context, SegmentedDownloadService::class.java).apply {
                action = ACTION_PAUSE
                putExtra(EXTRA_ID, id)
            }
            runCatching { context.startService(intent) }
            SegmentedDownloadEngine.pause(id)
        }

        fun resumeDownload(context: Context, item: DownloadEntity, userAgent: String? = null, referer: String? = null) {
            val intent = Intent(context, SegmentedDownloadService::class.java).apply {
                action = ACTION_RESUME
                putExtra(EXTRA_ID, item.id)
                putExtra(EXTRA_URL, item.url)
                putExtra(EXTRA_FILE_NAME, item.fileName)
                putExtra(EXTRA_MIME_TYPE, item.mimeType)
                putExtra(EXTRA_USER_AGENT, userAgent)
                putExtra(EXTRA_REFERER, referer)
                putExtra(EXTRA_IS_PRIVATE, false)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching { context.startForegroundService(intent) }
                    .onFailure { context.startService(intent) }
            } else {
                context.startService(intent)
            }
        }

        fun cancelDownload(context: Context, id: String, fileName: String) {
            val intent = Intent(context, SegmentedDownloadService::class.java).apply {
                action = ACTION_CANCEL
                putExtra(EXTRA_ID, id)
                putExtra(EXTRA_FILE_NAME, fileName)
            }
            runCatching { context.startService(intent) }
            SegmentedDownloadEngine.cancel(id)
            clearProgress(id)
        }
    }
}
