package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tab_groups")
data class TabGroupEntity(
    @PrimaryKey val id: String,
    val name: String,
    val sortOrder: Int = 0,
    val isActive: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val profileId: String = BrowserProfileEntity.DEFAULT_PROFILE_ID,
) {
    val isDefault: Boolean
        get() = id == DEFAULT_GROUP_ID

    companion object {
        const val DEFAULT_GROUP_ID = "default"
        const val DEFAULT_GROUP_NAME = "Tabs"
    }
}
