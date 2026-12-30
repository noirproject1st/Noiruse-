package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TabEntity::class,
        TabGroupEntity::class,
        RecentlyClosedTabEntity::class,
        BookmarkEntity::class,
        HistoryEntryEntity::class,
        ReadingListEntity::class,
        OfflinePageEntity::class,
        BlockedTrackerEventEntity::class,
        SitePermissionEntity::class,
        DownloadEntity::class,
        BrowserProfileEntity::class,
        SavedLoginEntity::class,
        HiddenElementEntity::class,
    ],
    version = 6,
    exportSchema = false,
)
abstract class NoiruseDatabase : RoomDatabase() {
    abstract fun tabDao(): TabDao
    abstract fun tabGroupDao(): TabGroupDao
    abstract fun recentlyClosedDao(): RecentlyClosedDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun historyDao(): HistoryDao
    abstract fun readingListDao(): ReadingListDao
    abstract fun offlinePageDao(): OfflinePageDao
    abstract fun privacyDao(): PrivacyDao
    abstract fun sitePermissionDao(): SitePermissionDao
    abstract fun downloadDao(): DownloadDao
    abstract fun profileDao(): ProfileDao
    abstract fun savedLoginDao(): SavedLoginDao
    abstract fun hiddenElementDao(): HiddenElementDao

    companion object {
        @Volatile
        private var INSTANCE: NoiruseDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE tabs ADD COLUMN groupId TEXT NOT NULL DEFAULT '${TabGroupEntity.DEFAULT_GROUP_ID}'",
                )
                db.execSQL(
                    "ALTER TABLE tabs ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS tab_groups (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        sortOrder INTEGER NOT NULL,
                        isActive INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO tab_groups (id, name, sortOrder, isActive, createdAt)
                    VALUES ('${TabGroupEntity.DEFAULT_GROUP_ID}', '${TabGroupEntity.DEFAULT_GROUP_NAME}', 0, 1, 0)
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS recently_closed_tabs (
                        id TEXT NOT NULL PRIMARY KEY,
                        url TEXT NOT NULL,
                        title TEXT NOT NULL,
                        groupId TEXT NOT NULL,
                        closedAt INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS bookmarks (
                        id TEXT NOT NULL PRIMARY KEY,
                        url TEXT NOT NULL,
                        title TEXT NOT NULL,
                        isFavorite INTEGER NOT NULL,
                        sortOrder INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS history_entries (
                        id TEXT NOT NULL PRIMARY KEY,
                        url TEXT NOT NULL,
                        title TEXT NOT NULL,
                        visitCount INTEGER NOT NULL,
                        lastVisitedAt INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS reading_list_items (
                        id TEXT NOT NULL PRIMARY KEY,
                        url TEXT NOT NULL,
                        title TEXT NOT NULL,
                        isRead INTEGER NOT NULL,
                        addedAt INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS offline_pages (
                        id TEXT NOT NULL PRIMARY KEY,
                        url TEXT NOT NULL,
                        title TEXT NOT NULL,
                        archivePath TEXT NOT NULL,
                        sizeBytes INTEGER NOT NULL,
                        savedAt INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS blocked_tracker_events (
                        id TEXT NOT NULL PRIMARY KEY,
                        pageHost TEXT NOT NULL,
                        trackerHost TEXT NOT NULL,
                        category TEXT NOT NULL,
                        blockedAt INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_blocked_tracker_events_blockedAt ON blocked_tracker_events (blockedAt)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_blocked_tracker_events_trackerHost ON blocked_tracker_events (trackerHost)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_blocked_tracker_events_pageHost ON blocked_tracker_events (pageHost)",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS site_permissions (
                        host TEXT NOT NULL PRIMARY KEY,
                        camera INTEGER NOT NULL,
                        microphone INTEGER NOT NULL,
                        location INTEGER NOT NULL,
                        popupsAllowed INTEGER NOT NULL,
                        contentBlockerAllowed INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE tabs ADD COLUMN profileId TEXT NOT NULL DEFAULT '${BrowserProfileEntity.DEFAULT_PROFILE_ID}'",
                )
                db.execSQL(
                    "ALTER TABLE tab_groups ADD COLUMN profileId TEXT NOT NULL DEFAULT '${BrowserProfileEntity.DEFAULT_PROFILE_ID}'",
                )
                db.execSQL(
                    "ALTER TABLE bookmarks ADD COLUMN profileId TEXT NOT NULL DEFAULT '${BrowserProfileEntity.DEFAULT_PROFILE_ID}'",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS downloads (
                        id TEXT NOT NULL PRIMARY KEY,
                        systemDownloadId INTEGER NOT NULL,
                        url TEXT NOT NULL,
                        fileName TEXT NOT NULL,
                        mimeType TEXT NOT NULL,
                        sizeBytes INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        localUri TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS profiles (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        colorKey TEXT NOT NULL,
                        searchEngineId TEXT NOT NULL,
                        isDefault INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO profiles (id, name, colorKey, searchEngineId, isDefault, createdAt)
                    VALUES ('${BrowserProfileEntity.DEFAULT_PROFILE_ID}', '${BrowserProfileEntity.DEFAULT_PROFILE_NAME}', 'blue', '${SearchEngine.GOOGLE.id}', 1, 0)
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS saved_logins (
                        id TEXT NOT NULL PRIMARY KEY,
                        profileId TEXT NOT NULL,
                        host TEXT NOT NULL,
                        username TEXT NOT NULL,
                        encryptedPassword TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE site_permissions ADD COLUMN desktopSite INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "ALTER TABLE site_permissions ADD COLUMN autoReader INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "ALTER TABLE bookmarks ADD COLUMN folder TEXT NOT NULL DEFAULT ''",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS hidden_elements (
                        id TEXT NOT NULL PRIMARY KEY,
                        host TEXT NOT NULL,
                        selector TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_hidden_elements_host ON hidden_elements (host)",
                )
            }
        }

        fun getInstance(context: Context): NoiruseDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NoiruseDatabase::class.java,
                    "noiruse.db",
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                    )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
