package com.example.data

import com.example.util.UrlResolver
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.util.UUID

class LibraryRepository(
    private val bookmarkDao: BookmarkDao,
    private val historyDao: HistoryDao,
    private val readingListDao: ReadingListDao,
    private val offlinePageDao: OfflinePageDao,
    val offlineStorage: OfflinePageStorage,
) {
    val bookmarksFlow: Flow<List<BookmarkEntity>> = bookmarkDao.observeAll()
    val favoritesFlow: Flow<List<BookmarkEntity>> = bookmarkDao.observeFavorites()
    val historyFlow: Flow<List<HistoryEntryEntity>> = historyDao.observeRecent()
    val frequentlyVisitedFlow: Flow<List<HistoryEntryEntity>> = historyDao.observeFrequentlyVisited()
    val readingListFlow: Flow<List<ReadingListEntity>> = readingListDao.observeAll()
    val offlinePagesFlow: Flow<List<OfflinePageEntity>> = offlinePageDao.observeAll()

    fun searchHistory(query: String): Flow<List<HistoryEntryEntity>> =
        if (query.isBlank()) historyDao.observeRecent() else historyDao.search(query.trim())

    // --- Bookmarks & Favorites ---

    suspend fun toggleBookmark(
        url: String,
        title: String,
        isFavorite: Boolean = false,
        profileId: String = BrowserProfileEntity.DEFAULT_PROFILE_ID,
    ): Boolean {
        val cleanUrl = url.trim()
        if (!isTrackableWebUrl(cleanUrl)) return false
        val existing = bookmarkDao.getByUrlForProfile(cleanUrl, profileId)
        return if (existing != null) {
            bookmarkDao.deleteById(existing.id)
            false
        } else {
            bookmarkDao.upsert(
                BookmarkEntity(
                    id = UUID.randomUUID().toString(),
                    url = cleanUrl,
                    title = title.ifBlank { UrlResolver.displayHost(cleanUrl) },
                    isFavorite = isFavorite,
                    profileId = profileId,
                ),
            )
            true
        }
    }

    suspend fun saveBookmark(
        url: String,
        title: String,
        isFavorite: Boolean,
        profileId: String = BrowserProfileEntity.DEFAULT_PROFILE_ID,
        folder: String = "",
    ): Boolean {
        val cleanUrl = UrlResolver.resolve(url)
        if (!isTrackableWebUrl(cleanUrl)) return false
        val existing = bookmarkDao.getByUrlForProfile(cleanUrl, profileId)
        bookmarkDao.upsert(
            BookmarkEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                url = cleanUrl,
                title = title.trim().ifBlank { UrlResolver.displayHost(cleanUrl) },
                isFavorite = isFavorite,
                sortOrder = existing?.sortOrder ?: 0,
                createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                profileId = profileId,
                folder = folder.trim().ifBlank { existing?.folder.orEmpty() },
            ),
        )
        return true
    }

    suspend fun setBookmarkFavorite(id: String, isFavorite: Boolean) {
        bookmarkDao.setFavorite(id, isFavorite)
    }

    suspend fun deleteBookmark(id: String) {
        bookmarkDao.deleteById(id)
    }

    // --- History & Frequently Visited ---

    suspend fun recordVisit(url: String, title: String) {
        val cleanUrl = url.trim()
        if (!isTrackableWebUrl(cleanUrl)) return
        val existing = historyDao.getByUrl(cleanUrl)
        val displayTitle = title.trim().ifBlank {
            existing?.title?.takeIf { it.isNotBlank() } ?: UrlResolver.displayHost(cleanUrl)
        }
        historyDao.upsert(
            HistoryEntryEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                url = cleanUrl,
                title = displayTitle,
                visitCount = (existing?.visitCount ?: 0) + 1,
                lastVisitedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun deleteHistoryEntry(id: String) {
        historyDao.deleteById(id)
    }

    suspend fun clearHistory() {
        historyDao.clearAll()
    }

    // --- Reading List ---

    suspend fun toggleReadingList(url: String, title: String): Boolean {
        val cleanUrl = url.trim()
        if (!isTrackableWebUrl(cleanUrl)) return false
        val existing = readingListDao.getByUrl(cleanUrl)
        return if (existing != null) {
            readingListDao.deleteById(existing.id)
            false
        } else {
            readingListDao.upsert(
                ReadingListEntity(
                    id = UUID.randomUUID().toString(),
                    url = cleanUrl,
                    title = title.ifBlank { UrlResolver.displayHost(cleanUrl) },
                    isRead = false,
                ),
            )
            true
        }
    }

    suspend fun addToReadingList(url: String, title: String): Boolean {
        val cleanUrl = UrlResolver.resolve(url)
        if (!isTrackableWebUrl(cleanUrl)) return false
        val existing = readingListDao.getByUrl(cleanUrl)
        readingListDao.upsert(
            ReadingListEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                url = cleanUrl,
                title = title.trim().ifBlank { UrlResolver.displayHost(cleanUrl) },
                isRead = existing?.isRead ?: false,
                addedAt = existing?.addedAt ?: System.currentTimeMillis(),
            ),
        )
        return true
    }

    suspend fun setReadingListRead(id: String, isRead: Boolean) {
        readingListDao.setRead(id, isRead)
    }

    suspend fun deleteReadingListItem(id: String) {
        readingListDao.deleteById(id)
    }

    // --- Offline Pages ---

    suspend fun createOfflineTarget(url: String): Pair<String, File>? {
        val cleanUrl = url.trim()
        if (!isTrackableWebUrl(cleanUrl)) return null
        val existing = offlinePageDao.getByUrl(cleanUrl)
        val id = existing?.id ?: UUID.randomUUID().toString()
        return id to offlineStorage.archiveFile(id)
    }

    suspend fun commitOfflinePage(id: String, url: String, title: String, archivePath: String) {
        val file = File(archivePath)
        val size = if (file.exists()) file.length() else 0L
        offlinePageDao.upsert(
            OfflinePageEntity(
                id = id,
                url = url.trim(),
                title = title.trim().ifBlank { UrlResolver.displayHost(url) },
                archivePath = archivePath,
                sizeBytes = size,
                savedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun deleteOfflinePage(page: OfflinePageEntity) {
        offlinePageDao.deleteById(page.id)
        offlineStorage.deleteArchive(page.archivePath)
    }

    suspend fun clearOfflinePages() {
        offlinePageDao.clearAll()
        offlineStorage.clearAll()
    }

    private fun isTrackableWebUrl(url: String): Boolean =
        url.startsWith("https://", ignoreCase = true) ||
            url.startsWith("http://", ignoreCase = true)
}
