package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val systemDownloadId: Long = -1L,
    val url: String,
    val fileName: String,
    val mimeType: String = "",
    val sizeBytes: Long = 0L,
    val status: String = STATUS_RUNNING,
    val localUri: String = "",
    val createdAt: Long = System.currentTimeMillis(),
) {
    companion object {
        const val STATUS_RUNNING = "running"
        const val STATUS_PAUSED = "paused"
        const val STATUS_COMPLETED = "completed"
        const val STATUS_FAILED = "failed"
    }
}

@Entity(tableName = "profiles")
data class BrowserProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorKey: String = "blue",
    val searchEngineId: String = SearchEngine.GOOGLE.id,
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
) {
    companion object {
        const val DEFAULT_PROFILE_ID = "default_profile"
        const val DEFAULT_PROFILE_NAME = "Personal"
    }
}

@Entity(tableName = "saved_logins")
data class SavedLoginEntity(
    @PrimaryKey val id: String,
    val profileId: String = BrowserProfileEntity.DEFAULT_PROFILE_ID,
    val host: String,
    val username: String,
    val encryptedPassword: String,
    val updatedAt: Long = System.currentTimeMillis(),
)
