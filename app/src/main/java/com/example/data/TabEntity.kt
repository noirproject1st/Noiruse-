package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tabs")
data class TabEntity(
    @PrimaryKey val id: String,
    val url: String = "",
    val title: String = "",
    val isActive: Boolean = false,
    val sortOrder: Int = 0,
    val scrollY: Int = 0,
    val updatedAt: Long = System.currentTimeMillis(),
    val hasHistoryState: Boolean = false,
    val groupId: String = TabGroupEntity.DEFAULT_GROUP_ID,
    val isPinned: Boolean = false,
    val profileId: String = BrowserProfileEntity.DEFAULT_PROFILE_ID,
) {
    val isBlank: Boolean
        get() = url.isBlank() || url == ABOUT_BLANK

    companion object {
        const val ABOUT_BLANK = "about:blank"
    }
}
