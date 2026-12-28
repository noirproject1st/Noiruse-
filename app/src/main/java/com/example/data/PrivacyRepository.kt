package com.example.data

import kotlinx.coroutines.flow.Flow
import java.util.UUID

class PrivacyRepository(
    private val privacyDao: PrivacyDao,
    private val sitePermissionDao: SitePermissionDao,
) {
    val totalBlockedFlow: Flow<Int> = privacyDao.observeTotalBlocked()
    val topBlockedTrackersFlow: Flow<List<TrackerHostCount>> = privacyDao.observeTopBlockedTrackers(15)
    val recentProtectedSitesFlow: Flow<List<ProtectedSiteCount>> = privacyDao.observeRecentProtectedSites(15)
    val sitePermissionsFlow: Flow<List<SitePermissionEntity>> = sitePermissionDao.observeAll()

    fun blockedSinceFlow(sinceMillis: Long): Flow<Int> = privacyDao.observeBlockedSince(sinceMillis)

    suspend fun recordBlockedTracker(
        pageHost: String,
        trackerHost: String,
        category: String,
        timestamp: Long = System.currentTimeMillis(),
    ) {
        val cleanPage = normalizeHost(pageHost).ifBlank { "unknown" }
        val cleanTracker = normalizeHost(trackerHost)
        if (cleanTracker.isBlank()) return
        privacyDao.insertEvent(
            BlockedTrackerEventEntity(
                id = UUID.randomUUID().toString(),
                pageHost = cleanPage,
                trackerHost = cleanTracker,
                category = category,
                blockedAt = timestamp,
            ),
        )
    }

    suspend fun clearPrivacyReport() {
        privacyDao.clearAll()
    }

    suspend fun getSitePermission(host: String): SitePermissionEntity? {
        val clean = normalizeHost(host)
        if (clean.isBlank()) return null
        return sitePermissionDao.getByHost(clean)
    }

    suspend fun updateSitePermission(
        host: String,
        transform: (SitePermissionEntity) -> SitePermissionEntity,
    ): SitePermissionEntity? {
        val clean = normalizeHost(host)
        if (clean.isBlank()) return null
        val current = sitePermissionDao.getByHost(clean) ?: SitePermissionEntity(host = clean)
        val updated = transform(current).copy(
            host = clean,
            updatedAt = System.currentTimeMillis(),
        )
        if (!updated.hasCustomRule) {
            sitePermissionDao.deleteByHost(clean)
        } else {
            sitePermissionDao.upsert(updated)
        }
        return updated
    }

    suspend fun removeSitePermission(host: String) {
        val clean = normalizeHost(host)
        if (clean.isBlank()) return
        sitePermissionDao.deleteByHost(clean)
    }

    suspend fun clearAllSitePermissions() {
        sitePermissionDao.clearAll()
    }

    companion object {
        fun normalizeHost(raw: String): String {
            var value = raw.trim().lowercase()
            if (value.isEmpty()) return ""
            val schemeIdx = value.indexOf("://")
            if (schemeIdx >= 0) {
                value = value.substring(schemeIdx + 3)
            }
            val delimiterIdx = value.indexOfAny(charArrayOf('/', '?', '#'))
            if (delimiterIdx >= 0) {
                value = value.substring(0, delimiterIdx)
            }
            val atIdx = value.lastIndexOf('@')
            if (atIdx >= 0) {
                value = value.substring(atIdx + 1)
            }
            // Strip port for non-bracketed hosts or bracketed IPv6 literals
            value = if (value.startsWith("[")) {
                val closeIdx = value.indexOf(']')
                if (closeIdx > 0) value.substring(1, closeIdx) else value
            } else {
                val colonIdx = value.indexOf(':')
                if (colonIdx >= 0) value.substring(0, colonIdx) else value
            }
            return value.removePrefix("www.").trimEnd('.')
        }
    }
}
