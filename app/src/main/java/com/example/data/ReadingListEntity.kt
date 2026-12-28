package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "reading_list_items")
data class ReadingListEntity(
    @PrimaryKey
    val id: String,
    val url: String,
    val title: String,
    val isRead: Boolean = false,
    val addedAt: Long = System.currentTimeMillis(),
)
