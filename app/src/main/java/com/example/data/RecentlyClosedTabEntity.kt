package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recently_closed_tabs")
data class RecentlyClosedTabEntity(
    @PrimaryKey val id: String,
    val url: String,
    val title: String,
    val groupId: String = TabGroupEntity.DEFAULT_GROUP_ID,
    val closedAt: Long = System.currentTimeMillis(),
)
