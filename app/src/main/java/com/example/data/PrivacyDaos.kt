package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PrivacyDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: BlockedTrackerEventEntity)

    @Query("SELECT COUNT(*) FROM blocked_tracker_events")
    fun observeTotalBlocked(): Flow<Int>

    @Query("SELECT COUNT(*) FROM blocked_tracker_events WHERE blockedAt >= :sinceMillis")
    fun observeBlockedSince(sinceMillis: Long): Flow<Int>

    @Query(
        """
        SELECT trackerHost, category, COUNT(*) AS count
        FROM blocked_tracker_events
        GROUP BY trackerHost
        ORDER BY count DESC, trackerHost ASC
        LIMIT :limit
        """,
    )
    fun observeTopBlockedTrackers(limit: Int = 12): Flow<List<TrackerHostCount>>

    @Query(
        """
        SELECT pageHost, COUNT(*) AS count, MAX(blockedAt) AS lastBlockedAt
        FROM blocked_tracker_events
        GROUP BY pageHost
        ORDER BY lastBlockedAt DESC
        LIMIT :limit
        """,
    )
    fun observeRecentProtectedSites(limit: Int = 12): Flow<List<ProtectedSiteCount>>

    @Query("DELETE FROM blocked_tracker_events")
    suspend fun clearAll()
}

@Dao
interface SitePermissionDao {
    @Query("SELECT * FROM site_permissions ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<SitePermissionEntity>>

    @Query("SELECT * FROM site_permissions WHERE host = :host LIMIT 1")
    suspend fun getByHost(host: String): SitePermissionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(permission: SitePermissionEntity)

    @Query("DELETE FROM site_permissions WHERE host = :host")
    suspend fun deleteByHost(host: String)

    @Query("DELETE FROM site_permissions")
    suspend fun clearAll()
}
