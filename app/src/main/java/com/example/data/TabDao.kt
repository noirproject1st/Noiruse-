package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TabDao {
    @Query("SELECT * FROM tabs ORDER BY isPinned DESC, sortOrder ASC, updatedAt ASC")
    fun observeTabs(): Flow<List<TabEntity>>

    @Query("SELECT * FROM tabs ORDER BY isPinned DESC, sortOrder ASC, updatedAt ASC")
    suspend fun getAllTabs(): List<TabEntity>

    @Query("SELECT * FROM tabs WHERE id = :id LIMIT 1")
    suspend fun getTabById(id: String): TabEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTab(tab: TabEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTabs(tabs: List<TabEntity>)

    @Query("DELETE FROM tabs WHERE id = :id")
    suspend fun deleteTabById(id: String)

    @Query("DELETE FROM tabs")
    suspend fun deleteAllTabs()

    @Query("DELETE FROM tabs WHERE groupId = :groupId AND isPinned = 0")
    suspend fun deleteUnpinnedInGroup(groupId: String)

    @Query("DELETE FROM tabs WHERE groupId = :groupId")
    suspend fun deleteTabsInGroup(groupId: String)

    @Query("DELETE FROM tabs WHERE profileId = :profileId")
    suspend fun deleteTabsForProfile(profileId: String)

    @Query("DELETE FROM tabs WHERE profileId = :profileId")
    suspend fun deleteTabsForProfile(profileId: String)

    @Query("UPDATE tabs SET isActive = CASE WHEN id = :activeId THEN 1 ELSE 0 END")
    suspend fun markActiveTab(activeId: String)

    @Query("UPDATE tabs SET scrollY = :scrollY, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateScroll(id: String, scrollY: Int, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE tabs SET isPinned = :isPinned, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updatePinned(id: String, isPinned: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE tabs SET groupId = :groupId, isPinned = 0, updatedAt = :updatedAt WHERE id = :id")
    suspend fun moveTabToGroup(id: String, groupId: String, updatedAt: Long = System.currentTimeMillis())

    @Query(
        "UPDATE tabs SET url = :url, title = :title, updatedAt = :updatedAt, hasHistoryState = :hasHistoryState WHERE id = :id"
    )
    suspend fun updatePageMeta(
        id: String,
        url: String,
        title: String,
        hasHistoryState: Boolean,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Transaction
    suspend fun replaceActiveAndInsert(tab: TabEntity) {
        markActiveTab("")
        upsertTab(tab.copy(isActive = true))
    }
}
