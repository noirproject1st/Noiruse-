package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.browser.BrowserUiState
import com.example.browser.LibraryTab
import com.example.browser.LinkPreviewTarget
import com.example.data.AppearancePreferences
import com.example.data.BookmarkEntity
import com.example.data.HistoryEntryEntity
import com.example.data.LibraryRepository
import com.example.data.NoiruseDatabase
import com.example.data.OfflinePageEntity
import com.example.data.OfflinePageStorage
import com.example.data.ReadingListEntity
import com.example.data.RecentlyClosedTabEntity
import com.example.data.StartWallpaper
import com.example.data.TabEntity
import com.example.data.TabGroupEntity
import com.example.data.ThemeMode
import com.example.ui.components.FloatingBottomBar
import com.example.ui.components.FullPageMenuSheet
import com.example.ui.components.LibrarySheet
import com.example.ui.components.LinkPreviewSheet
import com.example.ui.components.MoreMenuPopup
import com.example.ui.components.QuickPageMenuPanel
import com.example.ui.components.RecentlyClosedSheet
import com.example.ui.components.StartPageCustomizeSheet
import com.example.ui.components.StartPageView
import com.example.ui.components.TabGridOverlay
import com.example.ui.components.TabGroupsSheet
import com.example.ui.theme.NoiruseTheme
import com.example.util.UrlResolver
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NoiruseRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `app name matches Noiruse`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Noiruse", context.getString(R.string.app_name))
    }

    @Test
    fun `displayHost strips scheme and www`() {
        assertEquals("wikipedia.org", UrlResolver.displayHost("https://www.wikipedia.org/wiki/Kotlin"))
        assertEquals("example.com", UrlResolver.displayHost("http://example.com"))
        assertEquals("", UrlResolver.displayHost("about:blank"))
    }

    @Test
    fun `room session persistence supports create switch scroll and close`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, NoiruseDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.tabDao()

        val first = TabEntity(id = "t1", url = "https://example.com", title = "Example", isActive = true, sortOrder = 0)
        val second = TabEntity(id = "t2", url = "https://kotlinlang.org", title = "Kotlin", isActive = false, sortOrder = 1)
        dao.upsertTabs(listOf(first, second))

        dao.markActiveTab("t2")
        dao.updateScroll("t2", scrollY = 420)
        val afterSwitch = dao.observeTabs().first()
        assertEquals(2, afterSwitch.size)
        assertTrue(afterSwitch.first { it.id == "t2" }.isActive)
        assertEquals(420, afterSwitch.first { it.id == "t2" }.scrollY)

        dao.deleteTabById("t1")
        assertEquals(1, dao.getAllTabs().size)

        dao.deleteAllTabs()
        assertEquals(0, dao.getAllTabs().size)
        db.close()
    }

    @Test
    fun `room tab groups pins move and unpinned close all protect pinned tabs`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, NoiruseDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val groupDao = db.tabGroupDao()
        val tabDao = db.tabDao()

        val defaultGroup = TabGroupEntity(id = TabGroupEntity.DEFAULT_GROUP_ID, name = "Tabs", sortOrder = 0, isActive = true)
        val workGroup = TabGroupEntity(id = "work", name = "Work", sortOrder = 1, isActive = false)
        groupDao.upsertGroup(defaultGroup)
        groupDao.insertAndActivate(workGroup)
        assertTrue(groupDao.getAllGroups().first { it.id == "work" }.isActive)
        assertFalse(groupDao.getAllGroups().first { it.id == TabGroupEntity.DEFAULT_GROUP_ID }.isActive)

        groupDao.renameGroup("work", "Research")
        assertEquals("Research", groupDao.getAllGroups().first { it.id == "work" }.name)

        tabDao.upsertTabs(
            listOf(
                TabEntity(id = "p1", url = "https://a.com", title = "A", groupId = "default", isPinned = true, sortOrder = 0),
                TabEntity(id = "r1", url = "https://b.com", title = "B", groupId = "default", isPinned = false, sortOrder = 1),
                TabEntity(id = "r2", url = "https://c.com", title = "C", groupId = "default", isPinned = false, sortOrder = 2),
            ),
        )
        tabDao.moveTabToGroup("r2", "work")
        assertEquals("work", tabDao.getTabById("r2")?.groupId)

        tabDao.deleteUnpinnedInGroup("default")
        val remainingDefault = tabDao.getAllTabs().filter { it.groupId == "default" }
        assertEquals(listOf("p1"), remainingDefault.map { it.id })

        tabDao.deleteTabsInGroup("work")
        groupDao.deleteGroupById("work")
        assertEquals(1, groupDao.getAllGroups().size)
        db.close()
    }

    @Test
    fun `recently closed dao orders newest first and trims to limit`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, NoiruseDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val closedDao = db.recentlyClosedDao()

        for (i in 1..30) {
            closedDao.insert(
                RecentlyClosedTabEntity(
                    id = "closed-$i",
                    url = "https://example.com/$i",
                    title = "Page $i",
                    groupId = TabGroupEntity.DEFAULT_GROUP_ID,
                    closedAt = i.toLong() * 1000L,
                ),
            )
        }
        closedDao.trimOldEntries(keepCount = 25)
        val entries = closedDao.observeRecentlyClosed(limit = 50).first()
        assertEquals(25, entries.size)
        assertEquals("closed-30", entries.first().id)

        closedDao.deleteById("closed-30")
        assertEquals(24, closedDao.observeRecentlyClosed(limit = 50).first().size)

        closedDao.clearAll()
        assertTrue(closedDao.observeRecentlyClosed(limit = 50).first().isEmpty())
        db.close()
    }

    @Test
    fun `migration 1 to 2 preserves existing tabs and seeds default group`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE tabs (
                            id TEXT NOT NULL PRIMARY KEY,
                            url TEXT NOT NULL,
                            title TEXT NOT NULL,
                            isActive INTEGER NOT NULL,
                            sortOrder INTEGER NOT NULL,
                            scrollY INTEGER NOT NULL,
                            updatedAt INTEGER NOT NULL,
                            hasHistoryState INTEGER NOT NULL
                        )
                        """.trimIndent(),
                    )
                    db.execSQL(
                        "INSERT INTO tabs VALUES ('legacy-1', 'https://example.com', 'Legacy', 1, 0, 120, 1000, 0)",
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val writable = helper.writableDatabase
        NoiruseDatabase.MIGRATION_1_2.migrate(writable)

        val tabCursor = writable.query("SELECT id, groupId, isPinned FROM tabs WHERE id = 'legacy-1'")
        assertTrue(tabCursor.moveToFirst())
        assertEquals(TabGroupEntity.DEFAULT_GROUP_ID, tabCursor.getString(1))
        assertEquals(0, tabCursor.getInt(2))
        tabCursor.close()

        val groupCursor = writable.query("SELECT id, name, isActive FROM tab_groups WHERE id = 'default'")
        assertTrue(groupCursor.moveToFirst())
        assertEquals(TabGroupEntity.DEFAULT_GROUP_NAME, groupCursor.getString(1))
        assertEquals(1, groupCursor.getInt(2))
        groupCursor.close()

        helper.close()
        SQLiteDatabase.deleteDatabase(dbFile)
    }

    @Test
    fun `appearance preferences persists theme mode`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = AppearancePreferences(context)
        prefs.setThemeMode(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, prefs.themeMode.value)
        prefs.setThemeMode(ThemeMode.LIGHT)
        assertEquals(ThemeMode.LIGHT, prefs.themeMode.value)
        prefs.setThemeMode(ThemeMode.AUTO)
        assertEquals(ThemeMode.AUTO, prefs.themeMode.value)
    }

    @Test
    fun `start page and single-row floating bar triggers edit mode page menu and more menu`() {
        var addressTapped = false
        var pageMenuTapped = false
        var moreMenuTapped = false

        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                StartPageView(
                    themeMode = ThemeMode.DARK,
                    onSelectThemeMode = {},
                    onFocusSearch = { addressTapped = true },
                )
                FloatingBottomBar(
                    uiState = BrowserUiState(
                        tabs = listOf(TabEntity(id = "a", url = "https://example.com", isActive = true)),
                        activeTabId = "a",
                        isRestoring = false,
                        canGoForward = true,
                    ),
                    onAddressBarTap = { addressTapped = true },
                    onAddressInputChange = {},
                    onSubmitAddress = {},
                    onCancelEditing = {},
                    onExpandCompactBar = {},
                    onBack = {},
                    onForward = {},
                    onReloadOrStop = {},
                    onOpenQuickPageMenu = { pageMenuTapped = true },
                    onOpenMoreMenu = { moreMenuTapped = true },
                    onSwitchTab = { false },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("forward_button").assertIsDisplayed()
        composeRule.onNodeWithTag("address_bar").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("page_menu_icon_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("more_menu_button").assertIsDisplayed().performClick()
        assertTrue(addressTapped)
        assertTrue(pageMenuTapped)
        assertTrue(moreMenuTapped)
    }

    @Test
    fun `tab grid shows pinned strip group picker history and handles actions`() {
        var closedId: String? = null
        var newTabClicked = false
        var groupsOpened = false
        var recentlyClosedOpened = false
        val tabs = listOf(
            TabEntity(id = "pin-1", url = "https://kotlinlang.org", title = "Kotlin", isActive = false, sortOrder = 0, isPinned = true),
            TabEntity(id = "tab-1", url = "https://example.com", title = "Example", isActive = true, sortOrder = 1),
            TabEntity(id = "tab-2", url = "", title = "", isActive = false, sortOrder = 2),
        )
        val groups = listOf(
            TabGroupEntity(id = TabGroupEntity.DEFAULT_GROUP_ID, name = "Tabs", isActive = true),
            TabGroupEntity(id = "work", name = "Work", sortOrder = 1, isActive = false),
        )

        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.LIGHT) {
                TabGridOverlay(
                    visible = true,
                    tabs = tabs,
                    groups = groups,
                    activeGroupId = TabGroupEntity.DEFAULT_GROUP_ID,
                    activeGroupName = "Tabs",
                    activeTabId = "tab-1",
                    recentlyClosedCount = 2,
                    thumbnailsVersion = 0,
                    getThumbnailFile = { File("/nonexistent/$it.jpg") },
                    onSelectTab = {},
                    onCloseTab = { closedId = it },
                    onTogglePinTab = {},
                    onMoveTabToGroup = { _, _ -> },
                    onOpenGroupsSheet = { groupsOpened = true },
                    onOpenRecentlyClosed = { recentlyClosedOpened = true },
                    onNewTab = { newTabClicked = true },
                    onCloseAll = {},
                    onDone = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pinned_tabs_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("pinned_tab_pin-1").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_card_tab-1").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_group_picker_pill").performClick()
        composeRule.onNodeWithTag("recently_closed_button").performClick()
        composeRule.onNodeWithTag("close_tab_tab-1").performClick()
        composeRule.onNodeWithTag("tab_grid_new_tab_button").performClick()
        assertTrue(groupsOpened)
        assertTrue(recentlyClosedOpened)
        assertEquals("tab-1", closedId)
        assertTrue(newTabClicked)
    }

    @Test
    fun `tab groups sheet creates and selects groups`() {
        var createdName: String? = null
        var selectedGroupId: String? = null
        val groups = listOf(
            TabGroupEntity(id = TabGroupEntity.DEFAULT_GROUP_ID, name = "Tabs", isActive = true),
            TabGroupEntity(id = "work", name = "Work", sortOrder = 1, isActive = false),
        )

        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                TabGroupsSheet(
                    groups = groups,
                    activeGroupId = TabGroupEntity.DEFAULT_GROUP_ID,
                    allTabs = emptyList(),
                    onSelectGroup = { selectedGroupId = it },
                    onCreateGroup = { createdName = it },
                    onRenameGroup = { _, _ -> },
                    onDeleteGroup = {},
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("group_row_work").performClick()
        assertEquals("work", selectedGroupId)

        composeRule.onNodeWithTag("new_tab_group_button").performClick()
        composeRule.onNodeWithTag("tab_group_name_input").performTextInput("Reading")
        composeRule.onNodeWithTag("tab_group_confirm_button").performClick()
        assertEquals("Reading", createdName)
    }

    @Test
    fun `recently closed sheet handles reopen and clear`() {
        var reopenedId: String? = null
        var cleared = false
        val entries = listOf(
            RecentlyClosedTabEntity(id = "c1", url = "https://example.com", title = "Example", closedAt = System.currentTimeMillis()),
        )

        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                RecentlyClosedSheet(
                    entries = entries,
                    onReopen = { reopenedId = it.id },
                    onClearAll = { cleared = true },
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("recently_closed_item_c1").performClick()
        composeRule.onNodeWithTag("clear_recently_closed_button").performClick()
        assertEquals("c1", reopenedId)
        assertTrue(cleared)
    }

    @Test
    fun `link preview sheet triggers open new tab copy and share`() {
        var opened = false
        var openedNewTab = false
        var copied = false
        var shared = false

        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                LinkPreviewSheet(
                    target = LinkPreviewTarget(url = "https://example.com/article"),
                    onOpen = { opened = true },
                    onOpenNewTab = { openedNewTab = true },
                    onCopy = { copied = true },
                    onShare = { shared = true },
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("preview_open_button").performClick()
        composeRule.onNodeWithTag("preview_open_new_tab_button").performClick()
        composeRule.onNodeWithTag("preview_copy_button").performClick()
        composeRule.onNodeWithTag("preview_share_button").performClick()
        assertTrue(opened)
        assertTrue(openedNewTab)
        assertTrue(copied)
        assertTrue(shared)
    }

    @Test
    fun `displayHost formats offline file archive urls cleanly`() {
        assertEquals("Offline Copy", UrlResolver.displayHost("file:///data/user/0/app/files/offline_pages/123.mht"))
        assertTrue(UrlResolver.isOfflineFile("file:///data/user/0/app/files/offline_pages/123.mht"))
        assertFalse(UrlResolver.isOfflineFile("https://example.com"))
    }

    @Test
    fun `migration 2 to 3 creates bookmarks history reading list and offline tables`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_2_3_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE tabs (
                            id TEXT NOT NULL PRIMARY KEY,
                            url TEXT NOT NULL,
                            title TEXT NOT NULL,
                            isActive INTEGER NOT NULL,
                            sortOrder INTEGER NOT NULL,
                            scrollY INTEGER NOT NULL,
                            updatedAt INTEGER NOT NULL,
                            hasHistoryState INTEGER NOT NULL,
                            groupId TEXT NOT NULL DEFAULT 'default',
                            isPinned INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent(),
                    )
                    db.execSQL(
                        "INSERT INTO tabs VALUES ('v2-tab', 'https://kotlinlang.org', 'Kotlin', 1, 0, 50, 2000, 0, 'default', 1)",
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val writable = helper.writableDatabase
        NoiruseDatabase.MIGRATION_2_3.migrate(writable)

        // Verify v2 tab preserved
        val tabCursor = writable.query("SELECT id, isPinned FROM tabs WHERE id = 'v2-tab'")
        assertTrue(tabCursor.moveToFirst())
        assertEquals(1, tabCursor.getInt(1))
        tabCursor.close()

        // Verify all 4 Phase 3 tables exist and accept reads
        listOf("bookmarks", "history_entries", "reading_list_items", "offline_pages").forEach { table ->
            val c = writable.query("SELECT COUNT(*) FROM $table")
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
            c.close()
        }

        helper.close()
        SQLiteDatabase.deleteDatabase(dbFile)
    }

    @Test
    fun `library repository handles bookmarks favorites history search reading list and offline`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, NoiruseDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val offlineStorage = OfflinePageStorage(context)
        val repo = LibraryRepository(
            bookmarkDao = db.bookmarkDao(),
            historyDao = db.historyDao(),
            readingListDao = db.readingListDao(),
            offlinePageDao = db.offlinePageDao(),
            offlineStorage = offlineStorage,
        )

        // Bookmarks & Favorites
        assertTrue(repo.saveBookmark("https://kotlinlang.org", "Kotlin", isFavorite = true))
        assertTrue(repo.saveBookmark("https://developer.android.com", "Android Docs", isFavorite = false))
        assertEquals(2, repo.bookmarksFlow.first().size)
        assertEquals(1, repo.favoritesFlow.first().size)

        // History visit counting + search + frequently visited ordering
        repo.recordVisit("https://kotlinlang.org", "Kotlin")
        repo.recordVisit("https://kotlinlang.org", "Kotlin")
        repo.recordVisit("https://example.com", "Example")
        val frequent = repo.frequentlyVisitedFlow.first()
        assertEquals("https://kotlinlang.org", frequent.first().url)
        assertEquals(2, frequent.first().visitCount)
        assertEquals(1, repo.searchHistory("example").first().size)
        repo.clearHistory()
        assertTrue(repo.historyFlow.first().isEmpty())

        // Reading list toggle & read state
        assertTrue(repo.toggleReadingList("https://example.com/post", "Great Post"))
        val readingItem = repo.readingListFlow.first().first()
        assertFalse(readingItem.isRead)
        repo.setReadingListRead(readingItem.id, true)
        assertTrue(repo.readingListFlow.first().first().isRead)
        repo.deleteReadingListItem(readingItem.id)
        assertTrue(repo.readingListFlow.first().isEmpty())

        // Offline storage path safety guard
        val target = repo.createOfflineTarget("https://example.com/article")!!
        assertTrue(offlineStorage.isInsideOfflineDir(target.second.absolutePath))
        assertFalse(offlineStorage.isInsideOfflineDir("/etc/passwd"))
        target.second.writeText("mht-content")
        repo.commitOfflinePage(target.first, "https://example.com/article", "Article", target.second.absolutePath)
        val savedOffline = repo.offlinePagesFlow.first().first()
        assertTrue(savedOffline.sizeBytes > 0L)
        repo.deleteOfflinePage(savedOffline)
        assertFalse(target.second.exists())
        db.close()
    }

    @Test
    fun `appearance preferences persists wallpaper and start page toggles`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = AppearancePreferences(context)
        prefs.setWallpaper(StartWallpaper.AURORA)
        prefs.setShowFavorites(false)
        prefs.setShowFrequentlyVisited(true)

        assertEquals(StartWallpaper.AURORA, prefs.wallpaper.value)
        assertFalse(prefs.showFavorites.value)
        assertTrue(prefs.showFrequentlyVisited.value)

        prefs.setWallpaper(StartWallpaper.DEFAULT)
        prefs.setShowFavorites(true)
    }

    @Test
    fun `start page displays favorites frequently visited privacy card and edit pill`() {
        var openedUrl: String? = null
        var privacyOpened = false
        var customizeOpened = false

        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                StartPageView(
                    themeMode = ThemeMode.DARK,
                    wallpaper = StartWallpaper.AURORA,
                    favorites = listOf(
                        BookmarkEntity(id = "f1", url = "https://kotlinlang.org", title = "Kotlin", isFavorite = true),
                    ),
                    frequentlyVisited = listOf(
                        HistoryEntryEntity(id = "h1", url = "https://developer.android.com", title = "Android", visitCount = 5),
                    ),
                    totalTrackersBlocked = 7,
                    onSelectThemeMode = {},
                    onFocusSearch = {},
                    onOpenUrl = { openedUrl = it },
                    onOpenCustomize = { customizeOpened = true },
                    onOpenPrivacyReport = { privacyOpened = true },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("favorite_tile_f1").performClick()
        composeRule.onNodeWithTag("start_page_list").performScrollToKey("privacy_report_card")
        composeRule.onNodeWithTag("start_privacy_card").performClick()
        composeRule.onNodeWithTag("start_page_list").performScrollToKey("edit_pill")
        composeRule.onNodeWithTag("start_edit_button").performClick()
        assertEquals("https://kotlinlang.org", openedUrl)
        assertTrue(privacyOpened)
        assertTrue(customizeOpened)
    }

    @Test
    fun `library sheet switches tabs and searches history`() {
        var selectedTab: LibraryTab? = null
        var querySeen = ""

        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.LIGHT) {
                LibrarySheet(
                    activeTab = LibraryTab.HISTORY,
                    bookmarks = listOf(BookmarkEntity(id = "b1", url = "https://a.com", title = "A")),
                    readingList = listOf(ReadingListEntity(id = "r1", url = "https://b.com", title = "B")),
                    historyEntries = listOf(HistoryEntryEntity(id = "h1", url = "https://c.com", title = "Kotlin")),
                    offlinePages = listOf(OfflinePageEntity(id = "o1", url = "https://d.com", title = "D", archivePath = "/tmp/d.mht", sizeBytes = 4096)),
                    historySearchQuery = "",
                    onSelectTab = { selectedTab = it },
                    onOpenUrl = {},
                    onAddBookmark = { _, _, _ -> },
                    onToggleBookmarkFavorite = { _, _ -> },
                    onDeleteBookmark = {},
                    onToggleReadingRead = { _, _ -> },
                    onDeleteReadingItem = {},
                    onHistorySearchChange = { querySeen = it },
                    onDeleteHistoryEntry = {},
                    onClearHistory = {},
                    onOpenOfflinePage = {},
                    onDeleteOfflinePage = {},
                    onClearOfflinePages = {},
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("history_search_input").performTextInput("kot")
        composeRule.onNodeWithTag("library_tab_offline").performClick()
        assertEquals("kot", querySeen)
        assertEquals(LibraryTab.OFFLINE, selectedTab)
    }

    @Test
    fun `start customize sheet and page actions sheet trigger callbacks`() {
        var pickedWallpaper: StartWallpaper? = null
        var photoPickerClicked = false

        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                StartPageCustomizeSheet(
                    wallpaper = StartWallpaper.DEFAULT,
                    customWallpaperPath = null,
                    showFavorites = true,
                    showFrequentlyVisited = true,
                    onSelectWallpaper = { pickedWallpaper = it },
                    onPickCustomPhoto = { photoPickerClicked = true },
                    onToggleFavorites = {},
                    onToggleFrequentlyVisited = {},
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallpaper_preset_sand").performClick()
        composeRule.onNodeWithTag("wallpaper_presets_row", useUnmergedTree = true).performScrollToKey("pick_photo")
        composeRule.onNodeWithTag("wallpaper_pick_photo_button", useUnmergedTree = true).performClick()
        assertEquals(StartWallpaper.SAND, pickedWallpaper)
        assertTrue(photoPickerClicked)
    }

    @Test
    fun `more menu popup triggers share bookmarks settings privacy theme and all tabs`() {
        var shareClicked = false
        var bookmarksClicked = false
        var allTabsClicked = false
        var settingsClicked = false
        var privacyClicked = false
        var themeClicked = false

        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                MoreMenuPopup(
                    visible = true,
                    isOnStartPage = false,
                    isBookmarked = false,
                    pageTintColor = null,
                    onShare = { shareClicked = true },
                    onToggleBookmark = {},
                    onAddBookmarkTo = {},
                    onNewTab = {},
                    onNewPrivateTab = {},
                    onOpenBookmarks = { bookmarksClicked = true },
                    onOpenAllTabs = { allTabsClicked = true },
                    onDismiss = {},
                    themeMode = ThemeMode.DARK,
                    onOpenPrivacyReport = { privacyClicked = true },
                    onOpenSettings = { settingsClicked = true },
                    onCycleThemeMode = { themeClicked = true },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("more_menu_share").performScrollTo().performClick()
        composeRule.onNodeWithTag("more_menu_privacy_report").performScrollTo().performClick()
        composeRule.onNodeWithTag("more_menu_settings").performScrollTo().performClick()
        composeRule.onNodeWithTag("more_menu_theme").performScrollTo().performClick()
        composeRule.onNodeWithTag("more_menu_bookmarks_tile").performScrollTo().performClick()
        composeRule.onNodeWithTag("more_menu_all_tabs_tile").performScrollTo().performClick()
        assertTrue(shareClicked)
        assertTrue(privacyClicked)
        assertTrue(settingsClicked)
        assertTrue(themeClicked)
        assertTrue(bookmarksClicked)
        assertTrue(allTabsClicked)
    }

    @Test
    fun `full page menu sheet triggers page actions and website setting switches`() {
        var hideToolbarClicked = false
        var securityClicked = false
        var desktopToggled = false
        var autoReaderToggled = false

        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                FullPageMenuSheet(
                    visible = true,
                    domain = "example.com",
                    trackersBlockedOnPage = 0,
                    isDesktopSite = false,
                    autoReaderEnabled = false,
                    isFavorite = false,
                    isBookmarked = false,
                    isInReadingList = false,
                    isPinned = false,
                    cameraState = 0,
                    microphoneState = 0,
                    locationState = 0,
                    onOpenPrivacyReport = {},
                    onHideToolbar = { hideToolbarClicked = true },
                    onToggleDesktopSite = { desktopToggled = it },
                    onToggleAutoReader = { autoReaderToggled = it },
                    onPrint = {},
                    onReportIssue = {},
                    onOpenSecurityDetails = { securityClicked = true },
                    onToggleFavorite = {},
                    onToggleBookmark = {},
                    onToggleReadingList = {},
                    onMoveToTabGroup = {},
                    onTogglePinTab = {},
                    onUpdatePermission = { _, _ -> },
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("page_menu_hide_toolbar").performScrollTo().performClick()
        composeRule.onNodeWithTag("page_menu_security_details").performScrollTo().performClick()
        composeRule.onNodeWithTag("site_setting_desktop_switch").performScrollTo().performClick()
        composeRule.onNodeWithTag("site_setting_auto_reader_switch").performScrollTo().performClick()
        assertTrue(hideToolbarClicked)
        assertTrue(securityClicked)
        assertTrue(desktopToggled)
        assertTrue(autoReaderToggled)
    }

    @Test
    fun `quick page menu panel exposes hide distracting translate text size and more`() {
        var hideClicked = false
        var findClicked = false
        var moreClicked = false

        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.LIGHT) {
                QuickPageMenuPanel(
                    visible = true,
                    hiddenCount = 0,
                    pageTintColor = null,
                    onHideDistracting = { hideClicked = true },
                    onResetHidden = {},
                    onTranslateEnglish = {},
                    onTranslateBangla = {},
                    onFindOnPage = { findClicked = true },
                    onDecreaseText = {},
                    onIncreaseText = {},
                    onOpenFullPageMenu = { moreClicked = true },
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quick_menu_hide_distracting").performClick()
        composeRule.onNodeWithTag("quick_menu_find").performClick()
        composeRule.onNodeWithTag("quick_menu_more_button").performClick()
        assertTrue(hideClicked)
        assertTrue(findClicked)
        assertTrue(moreClicked)
    }
}
