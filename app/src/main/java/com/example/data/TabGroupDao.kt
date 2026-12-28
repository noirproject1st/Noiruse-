package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TabGroupDao {
    @Query("SELECT * FROM tab_groups ORDER BY sortOrder ASC, createdAt ASC")
    fun observeGroups(): Flow<List<TabGroupEntity>>

    @Query("SELECT * FROM tab_groups ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getAllGroups(): List<TabGroupEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGroup(group: TabGroupEntity)

    @Query("UPDATE tab_groups SET name = :name WHERE id = :id")
    suspend fun renameGroup(id: String, name: String)

    @Query("UPDATE tab_groups SET isActive = CASE WHEN id = :activeId THEN 1 ELSE 0 END")
    suspend fun markActiveGroup(activeId: String)

    @Query("DELETE FROM tab_groups WHERE id = :id")
    suspend fun deleteGroupById(id: String)

    @Query("DELETE FROM tab_groups WHERE profileId = :profileId")
    suspend fun deleteGroupsForProfile(profileId: String)

    @Query("DELETE FROM tab_groups WHERE profileId = :profileId")
    suspend fun deleteGroupsForProfile(profileId: String)

    @Transaction
    suspend fun insertAndActivate(group: TabGroupEntity) {
        markActiveGroup("")
        upsertGroup(group.copy(isActive = true))
    }
}
