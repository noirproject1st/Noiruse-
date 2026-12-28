package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE status = 'running'")
    suspend fun getRunning(): List<DownloadEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(download: DownloadEntity)

    @Query(
        """
        UPDATE downloads
        SET status = :status, sizeBytes = :sizeBytes, localUri = :localUri
        WHERE id = :id
        """,
    )
    suspend fun updateStatus(id: String, status: String, sizeBytes: Long, localUri: String)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM downloads")
    suspend fun clearAll()
}

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profiles ORDER BY isDefault DESC, createdAt ASC")
    fun observeAll(): Flow<List<BrowserProfileEntity>>

    @Query("SELECT * FROM profiles ORDER BY isDefault DESC, createdAt ASC")
    suspend fun getAll(): List<BrowserProfileEntity>

    @Query("SELECT * FROM profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): BrowserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: BrowserProfileEntity)

    @Query("UPDATE profiles SET name = :name, colorKey = :colorKey, searchEngineId = :searchEngineId WHERE id = :id")
    suspend fun updateProfile(id: String, name: String, colorKey: String, searchEngineId: String)

    @Query("DELETE FROM profiles WHERE id = :id AND isDefault = 0")
    suspend fun deleteNonDefault(id: String)
}

@Dao
interface SavedLoginDao {
    @Query("SELECT * FROM saved_logins WHERE profileId = :profileId ORDER BY updatedAt DESC")
    fun observeForProfile(profileId: String): Flow<List<SavedLoginEntity>>

    @Query("SELECT * FROM saved_logins ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<SavedLoginEntity>>

    @Query("SELECT * FROM saved_logins WHERE profileId = :profileId AND host = :host ORDER BY updatedAt DESC")
    suspend fun getForHost(profileId: String, host: String): List<SavedLoginEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(login: SavedLoginEntity)

    @Query("DELETE FROM saved_logins WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM saved_logins WHERE profileId = :profileId")
    suspend fun deleteForProfile(profileId: String)

    @Query("DELETE FROM saved_logins")
    suspend fun clearAll()
}
