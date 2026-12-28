package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RecentlyClosedDao {
    @Query("SELECT * FROM recently_closed_tabs ORDER BY closedAt DESC LIMIT :limit")
    fun observeRecentlyClosed(limit: Int = 25): Flow<List<RecentlyClosedTabEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: RecentlyClosedTabEntity)

    @Query("DELETE FROM recently_closed_tabs WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM recently_closed_tabs")
    suspend fun clearAll()

    @Query(
        "DELETE FROM recently_closed_tabs WHERE id NOT IN (SELECT id FROM recently_closed_tabs ORDER BY closedAt DESC LIMIT :keepCount)"
    )
    suspend fun trimOldEntries(keepCount: Int = 25)
}
