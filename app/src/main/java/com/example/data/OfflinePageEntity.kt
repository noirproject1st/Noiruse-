package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "offline_pages")
data class OfflinePageEntity(
    @PrimaryKey
    val id: String,
    val url: String,
    val title: String,
    val archivePath: String,
    val sizeBytes: Long = 0L,
    val savedAt: Long = System.currentTimeMillis(),
)
