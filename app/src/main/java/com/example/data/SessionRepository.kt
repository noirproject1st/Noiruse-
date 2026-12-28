package com.example.data

import android.graphics.Bitmap
import android.os.Bundle
import kotlinx.coroutines.flow.Flow

class SessionRepository(
    private val tabDao: TabDao,
    private val tabGroupDao: TabGroupDao,
    private val recentlyClosedDao: RecentlyClosedDao,
    val stateStorage: TabStateStorage,
) {
    val tabsFlow: Flow<List<TabEntity>> = tabDao.observeTabs()
    val groupsFlow: Flow<List<TabGroupEntity>> = tabGroupDao.observeGroups()
    val recentlyClosedFlow: Flow<List<RecentlyClosedTabEntity>> =
        recentlyClosedDao.observeRecentlyClosed()

    suspend fun getAllTabs(): List<TabEntity> = tabDao.getAllTabs()

    suspend fun ensureDefaultGroupExists() {
        val groups = tabGroupDao.getAllGroups()
        if (groups.isEmpty()) {
            tabGroupDao.upsertGroup(
                TabGroupEntity(
                    id = TabGroupEntity.DEFAULT_GROUP_ID,
                    name = TabGroupEntity.DEFAULT_GROUP_NAME,
                    sortOrder = 0,
                    isActive = true,
                    createdAt = 0L,
                ),
            )
        }
    }

    suspend fun saveNewActiveTab(tab: TabEntity) {
        tabDao.replaceActiveAndInsert(tab)
    }

    suspend fun upsertTab(tab: TabEntity) {
        tabDao.upsertTab(tab)
    }

    suspend fun setActiveTab(tabId: String) {
        tabDao.markActiveTab(tabId)
    }

    suspend fun updatePageMeta(tabId: String, url: String, title: String, hasHistoryState: Boolean) {
        tabDao.updatePageMeta(
            id = tabId,
            url = url,
            title = title,
            hasHistoryState = hasHistoryState,
        )
    }

    suspend fun updateScrollPosition(tabId: String, scrollY: Int) {
        tabDao.updateScroll(id = tabId, scrollY = scrollY)
    }

    suspend fun setTabPinned(tabId: String, isPinned: Boolean) {
        tabDao.updatePinned(id = tabId, isPinned = isPinned)
    }

    suspend fun moveTabToGroup(tabId: String, groupId: String) {
        tabDao.moveTabToGroup(id = tabId, groupId = groupId)
    }

    suspend fun deleteTab(tabId: String, deleteArtifacts: Boolean = true) {
        tabDao.deleteTabById(tabId)
        if (deleteArtifacts) {
            stateStorage.deleteTabArtifacts(tabId)
        }
    }

    suspend fun deleteUnpinnedInGroup(groupId: String) {
        tabDao.deleteUnpinnedInGroup(groupId)
    }

    suspend fun clearAllTabs() {
        tabDao.deleteAllTabs()
        stateStorage.clearAllArtifacts()
    }

    // --- Tab Groups ---

    suspend fun createGroup(group: TabGroupEntity) {
        tabGroupDao.insertAndActivate(group)
    }

    suspend fun renameGroup(groupId: String, newName: String) {
        tabGroupDao.renameGroup(groupId, newName.trim())
    }

    suspend fun setActiveGroup(groupId: String) {
        tabGroupDao.markActiveGroup(groupId)
    }

    suspend fun deleteGroupAndTabs(groupId: String) {
        if (groupId == TabGroupEntity.DEFAULT_GROUP_ID) return
        val groupTabs = tabDao.getAllTabs().filter { it.groupId == groupId }
        groupTabs.forEach { tab ->
            if (!tab.isBlank) {
                recordRecentlyClosed(tab)
            }
            stateStorage.deleteTabArtifacts(tab.id)
        }
        tabDao.deleteTabsInGroup(groupId)
        tabGroupDao.deleteGroupById(groupId)
    }

    // --- Recently Closed Tabs ---

    suspend fun recordRecentlyClosed(tab: TabEntity) {
        if (tab.isBlank) return
        recentlyClosedDao.insert(
            RecentlyClosedTabEntity(
                id = tab.id,
                url = tab.url,
                title = tab.title.ifBlank { tab.url },
                groupId = tab.groupId,
                closedAt = System.currentTimeMillis(),
            ),
        )
        recentlyClosedDao.trimOldEntries(keepCount = 25)
    }

    suspend fun removeRecentlyClosed(id: String) {
        recentlyClosedDao.deleteById(id)
    }

    suspend fun clearRecentlyClosed() {
        recentlyClosedDao.clearAll()
    }

    // --- WebView state & thumbnail storage ---

    suspend fun saveWebState(tabId: String, bundle: Bundle): Boolean =
        stateStorage.saveWebState(tabId, bundle)

    suspend fun loadWebState(tabId: String): Bundle? =
        stateStorage.loadWebState(tabId)

    suspend fun saveThumbnail(tabId: String, bitmap: Bitmap): Boolean =
        stateStorage.saveThumbnail(tabId, bitmap)
}
