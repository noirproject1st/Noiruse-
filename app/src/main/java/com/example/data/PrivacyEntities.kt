package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Real event recorded when Noiruse blocks an ad or tracker request during regular browsing.
 * Private-mode blocks are counted strictly in memory and never written here.
 */
@Entity(
    tableName = "blocked_tracker_events",
    indices = [
        Index(value = ["blockedAt"]),
        Index(value = ["trackerHost"]),
        Index(value = ["pageHost"]),
    ],
)
data class BlockedTrackerEventEntity(
    @PrimaryKey val id: String,
    val pageHost: String,
    val trackerHost: String,
    val category: String,
    val blockedAt: Long,
)

/**
 * Per-origin site permission state.
 * Permission values:
 * - [PERMISSION_ASK] (0): prompt user when requested
 * - [PERMISSION_ALLOW] (1): allow
 * - [PERMISSION_BLOCK] (2): deny
 */
@Entity(tableName = "site_permissions")
data class SitePermissionEntity(
    @PrimaryKey val host: String,
    val camera: Int = PERMISSION_ASK,
    val microphone: Int = PERMISSION_ASK,
    val location: Int = PERMISSION_ASK,
    val popupsAllowed: Boolean = false,
    val contentBlockerAllowed: Boolean = false,
    val desktopSite: Boolean = false,
    val autoReader: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val hasCustomRule: Boolean
        get() = camera != PERMISSION_ASK ||
            microphone != PERMISSION_ASK ||
            location != PERMISSION_ASK ||
            popupsAllowed ||
            contentBlockerAllowed ||
            desktopSite ||
            autoReader

    companion object {
        const val PERMISSION_ASK = 0
        const val PERMISSION_ALLOW = 1
        const val PERMISSION_BLOCK = 2
    }
}

data class TrackerHostCount(
    val trackerHost: String,
    val category: String,
    val count: Int,
)

data class ProtectedSiteCount(
    val pageHost: String,
    val count: Int,
    val lastBlockedAt: Long,
)
