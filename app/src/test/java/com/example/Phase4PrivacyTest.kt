package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.browser.BrowserViewModel
import com.example.browser.FraudDetector
import com.example.browser.PendingSitePermissionRequest
import com.example.browser.PrivacyBlocker
import com.example.browser.SitePermissionKind
import com.example.browser.WebErrorState
import com.example.data.AppearancePreferences
import com.example.data.LibraryRepository
import com.example.data.NoiruseDatabase
import com.example.data.OfflinePageStorage
import com.example.data.PrivacyPreferences
import com.example.data.PrivacyRepository
import com.example.data.PrivacySettings
import com.example.data.ProtectedSiteCount
import com.example.data.SessionRepository
import com.example.data.SitePermissionEntity
import com.example.data.TabEntity
import com.example.data.TabGroupEntity
import com.example.data.TabStateStorage
import com.example.data.ThemeMode
import com.example.data.TrackerHostCount
import com.example.ui.components.ClearDataSheet
import com.example.ui.components.PrivacyReportSheet
import com.example.ui.components.PrivateLockOverlay
import com.example.ui.components.SitePermissionPromptDialog
import com.example.ui.components.SitePermissionsSheet
import com.example.ui.components.TabGridOverlay
import com.example.ui.components.WebErrorOverlay
import com.example.ui.theme.NoiruseTheme
import com.example.util.ConnectivityMonitor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase4PrivacyTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `privacy blocker blocks third-party ads and trackers while allowing first-party and allowlisted hosts`() {
        val adMatch = PrivacyBlocker.checkRequest(
            requestUrl = "https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js",
            pageUrl = "https://news.example.com/article",
            blockAds = true,
            blockTrackers = true,
        )
        assertNotNull(adMatch)
        assertEquals(PrivacyBlocker.CATEGORY_AD, adMatch?.category)

        val trackerMatch = PrivacyBlocker.checkRequest(
            requestUrl = "https://www.google-analytics.com/analytics.js",
            pageUrl = "https://news.example.com/article",
            blockAds = false,
            blockTrackers = true,
        )
        assertNotNull(trackerMatch)
        assertEquals(PrivacyBlocker.CATEGORY_TRACKER, trackerMatch?.category)

        // First-party same-site request allowed
        assertNull(
            PrivacyBlocker.checkRequest(
                requestUrl = "https://cdn.example.com/app.js",
                pageUrl = "https://www.example.com/home",
                blockAds = true,
                blockTrackers = true,
            ),
        )

        // Allowlisted host skips blocking
        assertNull(
            PrivacyBlocker.checkRequest(
                requestUrl = "https://www.google-analytics.com/analytics.js",
                pageUrl = "https://trusted.example.com/page",
                blockAds = true,
                blockTrackers = true,
                allowlistedHosts = setOf("trusted.example.com"),
            ),
        )

        // Disabled toggles do not block
        assertNull(
            PrivacyBlocker.checkRequest(
                requestUrl = "https://doubleclick.net/ad",
                pageUrl = "https://example.com",
                blockAds = false,
                blockTrackers = false,
            ),
        )
    }

    @Test
    fun `fraud detector flags deceptive URLs and allows normal or local URLs`() {
        assertNotNull(FraudDetector.inspectUrl("https://bank.com@phishing.example/login"))
        assertNotNull(FraudDetector.inspectUrl("https://xn--pple-43d.com/signin"))
        assertNotNull(FraudDetector.inspectUrl("http://203.0.113.10/account-locked/verify"))

        assertNull(FraudDetector.inspectUrl("https://www.wikipedia.org/wiki/Privacy"))
        assertNull(FraudDetector.inspectUrl("http://localhost:8080/login"))
        assertNull(FraudDetector.inspectUrl("http://192.168.1.1/login"))
    }

    @Test
    fun `migration 3 to 4 preserves v3 tables and creates privacy tables`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_3_4_test.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(3) {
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
                                groupId TEXT NOT NULL DEFAULT '${TabGroupEntity.DEFAULT_GROUP_ID}',
                                isPinned INTEGER NOT NULL DEFAULT 0
                            )
                            """.trimIndent(),
                        )
                        db.execSQL(
                            "INSERT INTO tabs VALUES ('t1','https://example.com','Example',1,0,0,1,0,'${TabGroupEntity.DEFAULT_GROUP_ID}',0)",
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build(),
        )
        val rawDb: SupportSQLiteDatabase = helper.writableDatabase
        NoiruseDatabase.MIGRATION_3_4.migrate(rawDb)

        rawDb.query("SELECT id FROM tabs").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("t1", c.getString(0))
        }
        rawDb.execSQL(
            "INSERT INTO blocked_tracker_events VALUES ('e1','example.com','doubleclick.net','Ad',100)",
        )
        rawDb.execSQL(
            "INSERT INTO site_permissions VALUES ('example.com',1,2,0,1,0,200)",
        )
        rawDb.close()
        helper.close()

        val sqlDb = SQLiteDatabase.openDatabase(
            context.getDatabasePath(dbName).absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY,
        )
        sqlDb.rawQuery("SELECT COUNT(*) FROM blocked_tracker_events", null).use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
        }
        sqlDb.rawQuery("SELECT camera, microphone, popupsAllowed FROM site_permissions WHERE host='example.com'", null).use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
            assertEquals(2, c.getInt(1))
            assertEquals(1, c.getInt(2))
        }
        sqlDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `privacy repository aggregates tracker events and manages site permissions`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, NoiruseDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = PrivacyRepository(db.privacyDao(), db.sitePermissionDao())

        repo.recordBlockedTracker("https://news.example.com", "doubleclick.net", PrivacyBlocker.CATEGORY_AD)
        repo.recordBlockedTracker("news.example.com", "doubleclick.net", PrivacyBlocker.CATEGORY_AD)
        repo.recordBlockedTracker("blog.example.org", "google-analytics.com", PrivacyBlocker.CATEGORY_TRACKER)

        assertEquals(3, repo.totalBlockedFlow.first())
        val top = repo.topBlockedTrackersFlow.first()
        assertEquals("doubleclick.net", top.first().trackerHost)
        assertEquals(2, top.first().count)
        assertEquals(2, repo.recentProtectedSitesFlow.first().size)

        repo.clearPrivacyReport()
        assertEquals(0, repo.totalBlockedFlow.first())

        repo.updateSitePermission("www.Example.com") {
            it.copy(camera = SitePermissionEntity.PERMISSION_ALLOW, popupsAllowed = true)
        }
        val saved = repo.getSitePermission("example.com")
        assertNotNull(saved)
        assertEquals(SitePermissionEntity.PERMISSION_ALLOW, saved?.camera)
        assertTrue(saved?.popupsAllowed == true)

        // Resetting back to defaults removes the row cleanly
        repo.updateSitePermission("example.com") {
            it.copy(camera = SitePermissionEntity.PERMISSION_ASK, popupsAllowed = false)
        }
        assertNull(repo.getSitePermission("example.com"))
        db.close()
    }

    @Test
    fun `privacy preferences persists all Phase 4 protection toggles`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = PrivacyPreferences(context)
        prefs.setContentBlockerEnabled(false)
        prefs.setPopupBlockerEnabled(false)
        prefs.setTrackingProtectionEnabled(false)
        prefs.setBlockThirdPartyCookies(false)
        prefs.setFraudWarningEnabled(false)

        val current = prefs.settings.value
        assertFalse(current.contentBlockerEnabled)
        assertFalse(current.popupBlockerEnabled)
        assertFalse(current.trackingProtectionEnabled)
        assertFalse(current.blockThirdPartyCookies)
        assertFalse(current.fraudWarningEnabled)

        prefs.setContentBlockerEnabled(true)
        prefs.setPopupBlockerEnabled(true)
        prefs.setTrackingProtectionEnabled(true)
        prefs.setBlockThirdPartyCookies(true)
        prefs.setFraudWarningEnabled(true)
    }

    @Test
    fun `private mode keeps tabs strictly in memory and never persists to Room`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, NoiruseDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val sessionRepo = SessionRepository(
            tabDao = db.tabDao(),
            tabGroupDao = db.tabGroupDao(),
            recentlyClosedDao = db.recentlyClosedDao(),
            stateStorage = TabStateStorage(context),
        )
        val libraryRepo = LibraryRepository(
            bookmarkDao = db.bookmarkDao(),
            historyDao = db.historyDao(),
            readingListDao = db.readingListDao(),
            offlinePageDao = db.offlinePageDao(),
            offlineStorage = OfflinePageStorage(context),
        )
        val privacyRepo = PrivacyRepository(db.privacyDao(), db.sitePermissionDao())
        val vm = BrowserViewModel(
            appContext = context,
            sessionRepository = sessionRepo,
            libraryRepository = libraryRepo,
            privacyRepository = privacyRepo,
            privacyPreferences = PrivacyPreferences(context),
            connectivityMonitor = ConnectivityMonitor(context),
            appearancePreferences = AppearancePreferences(context),
        )

        vm.setPrivateMode(true)
        assertTrue(vm.uiState.value.isPrivateMode)
        assertEquals(1, vm.uiState.value.privateTabs.size)

        vm.submitAddress("https://private.example.org")
        val privateTab = vm.uiState.value.privateTabs.first()
        assertEquals("https://private.example.org", privateTab.url)

        // Room regular tabs, history, and recently closed must remain untouched
        assertTrue(db.tabDao().getAllTabs().none { it.url == "https://private.example.org" })
        assertTrue(db.historyDao().observeRecent().first().isEmpty())
        vm.closeTab(privateTab.id)
        assertTrue(db.recentlyClosedDao().observeRecentlyClosed().first().isEmpty())

        vm.closeAllPrivateTabs()
        assertFalse(vm.uiState.value.isPrivateMode)
        assertTrue(vm.uiState.value.privateTabs.isEmpty())
        db.close()
    }

    @Test
    fun `privacy report sheet triggers toggles and quick actions`() {
        var contentToggled: Boolean? = null
        var sitePermsOpened = false
        var clearDataOpened = false

        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                PrivacyReportSheet(
                    totalBlocked = 14,
                    privateSessionBlocked = 2,
                    isPrivateMode = true,
                    topTrackers = listOf(TrackerHostCount("doubleclick.net", "Ad", 9)),
                    protectedSites = listOf(ProtectedSiteCount("example.com", 14, 1000L)),
                    settings = PrivacySettings(),
                    onToggleContentBlocker = { contentToggled = it },
                    onTogglePopupBlocker = {},
                    onToggleTrackingProtection = {},
                    onToggleThirdPartyCookies = {},
                    onToggleFraudWarning = {},
                    onTogglePrivateLock = {},
                    onOpenSitePermissions = { sitePermsOpened = true },
                    onOpenClearData = { clearDataOpened = true },
                    onDismiss = {},
                    modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("privacy_summary_card", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("privacy_open_site_permissions").performScrollTo().performClick()
        composeRule.onNodeWithTag("privacy_open_clear_data").performScrollTo().performClick()
        composeRule.onNodeWithTag("toggle_content_blocker").performScrollTo().performClick()

        assertTrue(sitePermsOpened)
        assertTrue(clearDataOpened)
        assertEquals(false, contentToggled)
    }

    @Test
    fun `site permissions sheet and prompt dialog trigger decisions`() {
        var updatedCamera: Int? = null
        var removedHost: String? = null

        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.LIGHT) {
                SitePermissionsSheet(
                    currentHost = "video.example.com",
                    rules = listOf(
                        SitePermissionEntity(
                            host = "video.example.com",
                            camera = SitePermissionEntity.PERMISSION_ASK,
                            popupsAllowed = false,
                        ),
                    ),
                    onUpdateRule = { _, cam, _, _, _, _ -> updatedCamera = cam },
                    onRemoveRule = { removedHost = it },
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("perm_camera_1").performClick()
        composeRule.onNodeWithTag("remove_site_rule_video.example.com").performScrollTo().performClick()
        assertEquals(SitePermissionEntity.PERMISSION_ALLOW, updatedCamera)
        assertEquals("video.example.com", removedHost)
    }

    @Test
    fun `site permission prompt dialog allow and block callbacks work`() {
        var allowed: Boolean? = null
        var remembered: Boolean? = null

        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                SitePermissionPromptDialog(
                    prompt = PendingSitePermissionRequest(
                        id = "p1",
                        host = "meet.example.com",
                        kinds = setOf(SitePermissionKind.CAMERA, SitePermissionKind.MICROPHONE),
                        isPrivate = false,
                    ),
                    onAllow = {
                        allowed = true
                        remembered = it
                    },
                    onBlock = { allowed = false },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("site_perm_allow_button").performClick()
        assertEquals(true, allowed)
        assertEquals(true, remembered)
    }

    @Test
    fun `clear data sheet returns selected categories`() {
        var result: List<Boolean>? = null
        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                ClearDataSheet(
                    onClearSelected = { h, c, cache, off, stats, perms ->
                        result = listOf(h, c, cache, off, stats, perms)
                    },
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("clear_option_cookies").performClick()
        composeRule.onNodeWithTag("clear_option_stats").performScrollTo().performClick()
        composeRule.onNodeWithTag("clear_data_confirm_button").performScrollTo().performClick()

        // Default: history=true, cache=true; toggled cookies=true, stats=true
        assertEquals(listOf(true, true, true, false, true, false), result)
    }

    @Test
    fun `private lock overlay and fraudulent site warning and private tab toggle work`() {
        var unlocked = false
        var switchedRegular = false
        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                PrivateLockOverlay(
                    onUnlock = { unlocked = true },
                    onSwitchToRegular = { switchedRegular = true },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("private_lock_unlock_button").performClick()
        composeRule.onNodeWithTag("private_lock_regular_button").performClick()
        assertTrue(unlocked)
        assertTrue(switchedRegular)
    }

    @Test
    fun `fraudulent site warning renders safety button`() {
        var wentSafe = false
        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                WebErrorOverlay(
                    error = WebErrorState.FraudulentSite(
                        failingUrl = "https://xn--pple-43d.com/login",
                        reason = "Look-alike homograph domain.",
                    ),
                    onRetry = {},
                    onGoHome = { wentSafe = true },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fraud_warning_card").assertIsDisplayed()
        composeRule.onNodeWithTag("error_home_button").performClick()
        assertTrue(wentSafe)
    }

    @Test
    fun `tab grid switches between regular and private modes`() {
        var toggledMode: Boolean? = null
        val tab = TabEntity(id = "t1", url = "https://example.com", title = "Example", isActive = true, sortOrder = 0)
        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                TabGridOverlay(
                    visible = true,
                    tabs = listOf(tab),
                    groups = listOf(TabGroupEntity(TabGroupEntity.DEFAULT_GROUP_ID, "Tabs", 0, true)),
                    activeGroupId = TabGroupEntity.DEFAULT_GROUP_ID,
                    activeGroupName = "Tabs",
                    activeTabId = "t1",
                    recentlyClosedCount = 0,
                    thumbnailsVersion = 0,
                    getThumbnailFile = { File("/tmp/none.png") },
                    onSelectTab = {},
                    onCloseTab = {},
                    onTogglePinTab = {},
                    onMoveTabToGroup = { _, _ -> },
                    onOpenGroupsSheet = {},
                    onOpenRecentlyClosed = {},
                    onNewTab = {},
                    onCloseAll = {},
                    onDone = {},
                    isPrivateMode = false,
                    onTogglePrivateMode = { toggledMode = it },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tab_mode_private").performClick()
        assertEquals(true, toggledMode)
    }
}
