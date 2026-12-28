package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY isFavorite DESC, sortOrder ASC, createdAt DESC")
    fun observeAll(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE isFavorite = 1 ORDER BY sortOrder ASC, createdAt DESC")
    fun observeFavorites(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE url = :url LIMIT 1")
    suspend fun getByUrl(url: String): BookmarkEntity?

    @Query("SELECT * FROM bookmarks WHERE url = :url AND profileId = :profileId LIMIT 1")
    suspend fun getByUrlForProfile(url: String, profileId: String): BookmarkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(bookmark: BookmarkEntity)

    @Query("UPDATE bookmarks SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun setFavorite(id: String, isFavorite: Boolean)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM bookmarks WHERE url = :url")
    suspend fun deleteByUrl(url: String)

    @Query("DELETE FROM bookmarks WHERE profileId = :profileId")
    suspend fun deleteForProfile(profileId: String)
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history_entries ORDER BY lastVisitedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 200): Flow<List<HistoryEntryEntity>>

    @Query("SELECT * FROM history_entries ORDER BY visitCount DESC, lastVisitedAt DESC LIMIT :limit")
    fun observeFrequentlyVisited(limit: Int = 8): Flow<List<HistoryEntryEntity>>

    @Query(
        """
        SELECT * FROM history_entries
        WHERE title LIKE '%' || :query || '%' OR url LIKE '%' || :query || '%'
        ORDER BY lastVisitedAt DESC
        LIMIT :limit
        """,
    )
    fun search(query: String, limit: Int = 100): Flow<List<HistoryEntryEntity>>

    @Query("SELECT * FROM history_entries WHERE url = :url LIMIT 1")
    suspend fun getByUrl(url: String): HistoryEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: HistoryEntryEntity)

    @Query("DELETE FROM history_entries WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM history_entries")
    suspend fun clearAll()
}

@Dao
interface ReadingListDao {
    @Query("SELECT * FROM reading_list_items ORDER BY isRead ASC, addedAt DESC")
    fun observeAll(): Flow<List<ReadingListEntity>>

    @Query("SELECT * FROM reading_list_items WHERE url = :url LIMIT 1")
    suspend fun getByUrl(url: String): ReadingListEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ReadingListEntity)

    @Query("UPDATE reading_list_items SET isRead = :isRead WHERE id = :id")
    suspend fun setRead(id: String, isRead: Boolean)

    @Query("DELETE FROM reading_list_items WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM reading_list_items WHERE url = :url")
    suspend fun deleteByUrl(url: String)
}

@Dao
interface OfflinePageDao {
    @Query("SELECT * FROM offline_pages ORDER BY savedAt DESC")
    fun observeAll(): Flow<List<OfflinePageEntity>>

    @Query("SELECT * FROM offline_pages WHERE url = :url LIMIT 1")
    suspend fun getByUrl(url: String): OfflinePageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(page: OfflinePageEntity)

    @Query("DELETE FROM offline_pages WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM offline_pages")
    suspend fun clearAll()
}
