package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.browser.PageToolsScripts
import com.example.browser.PrivacyBlocker
import com.example.data.BrowserGeneralSettings
import com.example.data.BrowserPreferences
import com.example.data.DownloadEntity
import com.example.data.HiddenElementEntity
import com.example.data.NoiruseDatabase
import com.example.data.SearchEngine
import com.example.data.TabGroupEntity
import com.example.data.ThemeMode
import com.example.ui.components.DownloadsSheet
import com.example.ui.components.SettingsSheet
import com.example.ui.components.TabGroupsSheet
import com.example.ui.theme.NoiruseTheme
import com.example.util.CustomTabHelper
import com.example.util.DownloadHelper
import com.example.util.DownloadLiveProgress
import com.example.util.MlKitTranslateHelper
import com.example.util.SegmentedDownloadEngine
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NoirBrowserRedesignTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `easyList parser splits ad and tracker domains and paths`() {
        val sample = """
            ! Comment line
            [AD]
            ||doubleclick.net^
            /pagead/
            [TRACKER]
            ||google-analytics.com^
            /collect?v=
        """.trimIndent()
        val parsed = PrivacyBlocker.parseEasyList(sample)
        assertTrue(parsed.adDomains.contains("doubleclick.net"))
        assertTrue(parsed.adPaths.contains("/pagead/"))
        assertTrue(parsed.trackerDomains.contains("google-analytics.com"))
        assertTrue(parsed.trackerPaths.contains("/collect?v="))
    }

    @Test
    fun `parseSampledColorArgb handles quoted hex and rgb values`() {
        assertEquals(0xFF112233.toInt(), PageToolsScripts.parseSampledColorArgb("\"#112233\""))
        assertEquals(0xFFFF8800.toInt(), PageToolsScripts.parseSampledColorArgb("\"rgb(255, 136, 0)\""))
        assertEquals(0xFF00AA55.toInt(), PageToolsScripts.parseSampledColorArgb("rgba(0, 170, 85, 1)"))
        assertNull(PageToolsScripts.parseSampledColorArgb("null"))
        assertNull(PageToolsScripts.parseSampledColorArgb("\"transparent\""))
    }

    @Test
    fun `custom tab google sign-in URL matcher detects accounts routes only`() {
        assertTrue(CustomTabHelper.isGoogleSignInUrl("https://accounts.google.com/ServiceLogin"))
        assertTrue(CustomTabHelper.isGoogleSignInUrl("https://accounts.youtube.com/accounts/CheckConnection"))
        assertFalse(CustomTabHelper.isGoogleSignInUrl("https://example.com/login"))
        assertFalse(CustomTabHelper.isGoogleSignInUrl("https://www.google.com/search?q=test"))
    }

    @Test
    fun `ml kit language detector recognizes Bengali vs English text`() {
        assertEquals("bn", MlKitTranslateHelper.detectRoughLanguage(listOf("বাংলাদেশের রাজধানী ঢাকা।")))
        assertEquals("en", MlKitTranslateHelper.detectRoughLanguage(listOf("Welcome to Noiruse on Android.")))
    }

    @Test
    fun `hidden elements DAO inserts queries and clears per host`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, NoiruseDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.hiddenElementDao()
            dao.upsert(HiddenElementEntity(id = "1", host = "example.com", selector = ".banner"))
            dao.upsert(HiddenElementEntity(id = "2", host = "other.com", selector = "#popup"))
            val exampleRows = dao.getForHost("example.com")
            assertEquals(1, exampleRows.size)
            assertEquals(".banner", exampleRows.first().selector)
            dao.clearForHost("example.com")
            assertTrue(dao.getForHost("example.com").isEmpty())
            assertEquals(1, dao.getForHost("other.com").size)
        } finally {
            db.close()
        }
    }

    @Test
    fun `migration 5 to 6 adds hidden_elements and new columns safely`() {
        val dbFile = ApplicationProvider.getApplicationContext<Context>().getDatabasePath("migration_5_6_test.db")
        dbFile.delete()
        val sqlite = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            sqlite.execSQL(
                """
                CREATE TABLE site_permissions (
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
            sqlite.execSQL(
                """
                CREATE TABLE bookmarks (
                    id TEXT NOT NULL PRIMARY KEY,
                    profileId TEXT NOT NULL,
                    url TEXT NOT NULL,
                    title TEXT NOT NULL,
                    isFavorite INTEGER NOT NULL,
                    sortOrder INTEGER NOT NULL,
                    createdAt INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            val helper = FrameworkSQLiteOpenHelperFactory().create(
                androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(
                    ApplicationProvider.getApplicationContext(),
                ).name(dbFile.absolutePath).callback(
                    object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(5) {
                        override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {}
                        override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                    },
                ).build(),
            )
            val rawDb = helper.writableDatabase
            NoiruseDatabase.MIGRATION_5_6.migrate(rawDb)
            rawDb.query("SELECT desktopSite, autoReader FROM site_permissions").use { assertNotNull(it) }
            rawDb.query("SELECT folder FROM bookmarks").use { assertNotNull(it) }
            rawDb.query("SELECT host, selector FROM hidden_elements").use { assertNotNull(it) }
            helper.close()
        } finally {
            sqlite.close()
            dbFile.delete()
        }
    }

    @Test
    fun `tab groups sheet displays honest multi-profile status banner`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                TabGroupsSheet(
                    groups = listOf(TabGroupEntity(id = TabGroupEntity.DEFAULT_GROUP_ID, name = "Tabs", isActive = true)),
                    activeGroupId = "default",
                    allTabs = emptyList(),
                    onSelectGroup = {},
                    onCreateGroup = {},
                    onRenameGroup = { _, _ -> },
                    onDeleteGroup = {},
                    onDismiss = {},
                    isMultiProfileSupported = false,
                    modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tab_groups_profile_status", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.multi_profile_unsupported), useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `downloads sheet exposes pause and resume buttons`() {
        var pausedId: String? = null
        var resumedId: String? = null
        val running = DownloadEntity(
            id = "d1",
            url = "https://example.com/a.zip",
            fileName = "a.zip",
            sizeBytes = 2048L,
            status = DownloadEntity.STATUS_RUNNING,
        )
        val paused = DownloadEntity(
            id = "d2",
            url = "https://example.com/b.zip",
            fileName = "b.zip",
            sizeBytes = 1024L,
            status = DownloadEntity.STATUS_PAUSED,
        )
        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                DownloadsSheet(
                    downloads = listOf(running, paused),
                    onRefresh = {},
                    onDelete = {},
                    onClearAll = {},
                    onDismiss = {},
                    progressBytes = mapOf("d1" to (1024L to 4096L), "d2" to (1024L to 4096L)),
                    onPause = { pausedId = it },
                    onResume = { resumedId = it.id },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("download_pause_d1").performClick()
        composeRule.onNodeWithTag("download_resume_d2").performClick()
        assertEquals("d1", pausedId)
        assertEquals("d2", resumedId)
    }

    @Test
    fun `parseSampledPageColors parses top and bottom JSON colors with fallbacks`() {
        val both = PageToolsScripts.parseSampledPageColors("""{"top":"#101218","bottom":"rgb(32, 34, 40)"}""")
        assertEquals(0xFF101218.toInt(), both.topArgb)
        assertEquals(0xFF202228.toInt(), both.bottomArgb)

        val fallbackOnly = PageToolsScripts.parseSampledPageColors("""{"top":"#0A84FF","bottom":"transparent"}""")
        assertEquals(0xFF0A84FF.toInt(), fallbackOnly.topArgb)
        assertEquals(0xFF0A84FF.toInt(), fallbackOnly.bottomArgb)

        val empty = PageToolsScripts.parseSampledPageColors("null")
        assertNull(empty.topArgb)
        assertNull(empty.bottomArgb)
    }

    @Test
    fun `segmented download planner chooses 1 4 6 or 8 clean contiguous ranges`() {
        assertEquals(1, SegmentedDownloadEngine.planSegments(-1L, acceptsRanges = true).size)
        assertEquals(1, SegmentedDownloadEngine.planSegments(500_000L, acceptsRanges = true).size)
        assertEquals(1, SegmentedDownloadEngine.planSegments(20_000_000L, acceptsRanges = false).size)

        val four = SegmentedDownloadEngine.planSegments(5L * 1024 * 1024, acceptsRanges = true)
        assertEquals(4, four.size)
        assertEquals(0L, four.first().first)
        assertEquals(5L * 1024 * 1024 - 1, four.last().last)

        val six = SegmentedDownloadEngine.planSegments(20L * 1024 * 1024, acceptsRanges = true)
        assertEquals(6, six.size)

        val eight = SegmentedDownloadEngine.planSegments(80L * 1024 * 1024, acceptsRanges = true)
        assertEquals(8, eight.size)
        for (i in 0 until eight.lastIndex) {
            assertEquals(eight[i].last + 1, eight[i + 1].first)
        }
    }

    @Test
    fun `formatProgressDetail omits fake percentage when total size unknown`() {
        val known = DownloadLiveProgress(
            id = "k1",
            fileName = "app.apk",
            downloadedBytes = 5L * 1024 * 1024,
            totalBytes = 10L * 1024 * 1024,
            speedBytesPerSec = 2L * 1024 * 1024,
            etaSeconds = 3L,
            segmentCount = 4,
            supportsResume = true,
            status = SegmentedDownloadEngine.STATUS_RUNNING,
        )
        val knownText = SegmentedDownloadEngine.formatProgressDetail(known)
        assertTrue(knownText.contains("50%"))
        assertTrue(knownText.contains("left"))

        val unknown = known.copy(totalBytes = -1L, etaSeconds = null, segmentCount = 1)
        assertNull(unknown.progressFraction)
        val unknownText = SegmentedDownloadEngine.formatProgressDetail(unknown)
        assertFalse(unknownText.contains("%"))
    }

    @Test
    fun `download helper resolves APK mime type properly`() {
        assertEquals(
            "application/vnd.android.package-archive",
            DownloadHelper.resolveMimeType("noiruse-update.apk", "application/octet-stream"),
        )
        assertEquals(
            "application/pdf",
            DownloadHelper.resolveMimeType("doc.pdf", "application/pdf"),
        )
    }

    @Test
    fun `browser preferences persists liquid glass slider and accessibility toggles`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = BrowserPreferences(context)
        prefs.setLiquidGlassIntensity(0.72f)
        prefs.setReduceTransparency(true)
        prefs.setIncreaseContrast(true)

        val reloaded = BrowserPreferences(context).settings.value
        assertEquals(0.72f, reloaded.liquidGlassIntensity, 0.001f)
        assertTrue(reloaded.reduceTransparency)
        assertTrue(reloaded.increaseContrast)

        // Reset defaults
        prefs.setLiquidGlassIntensity(BrowserGeneralSettings.DEFAULT_LIQUID_GLASS_INTENSITY)
        prefs.setReduceTransparency(false)
        prefs.setIncreaseContrast(false)
    }

    @Test
    fun `downloads sheet shows indeterminate bar without fake percentage and triggers cancel`() {
        var cancelledId: String? = null
        val item = DownloadEntity(
            id = "u1",
            url = "https://example.com/stream.bin",
            fileName = "stream.bin",
            sizeBytes = 0L,
            status = DownloadEntity.STATUS_RUNNING,
        )
        val live = DownloadLiveProgress(
            id = "u1",
            fileName = "stream.bin",
            downloadedBytes = 1024L * 1024L,
            totalBytes = -1L,
            speedBytesPerSec = 512L * 1024L,
            etaSeconds = null,
            segmentCount = 1,
            supportsResume = false,
            status = SegmentedDownloadEngine.STATUS_RUNNING,
        )
        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                DownloadsSheet(
                    downloads = listOf(item),
                    liveProgressMap = mapOf("u1" to live),
                    onRefresh = {},
                    onDelete = {},
                    onClearAll = {},
                    onDismiss = {},
                    onCancel = { cancelledId = it.id },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("download_progress_indeterminate_u1").assertIsDisplayed()
        composeRule.onNodeWithTag("download_cancel_u1").performClick()
        assertEquals("u1", cancelledId)
    }

    @Test
    fun `settings sheet shows liquid glass live preview slider and accessibility toggles`() {
        var reducedToggled = false
        var contrastToggled = false
        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                SettingsSheet(
                    settings = BrowserGeneralSettings(),
                    effectiveSearchEngine = SearchEngine.GOOGLE,
                    activeProfileName = "Personal",
                    themeMode = ThemeMode.DARK,
                    onSelectSearchEngine = {},
                    onSelectThemeMode = {},
                    onSetDefaultTextZoom = {},
                    onToggleDesktopDefault = {},
                    onToggleJavaScript = {},
                    onToggleExternalApps = {},
                    onOpenProfiles = {},
                    onOpenAutofill = {},
                    onOpenDownloads = {},
                    onOpenPrivacyReport = {},
                    onOpenSitePermissions = {},
                    onOpenClearData = {},
                    onDismiss = {},
                    onToggleReduceTransparency = { reducedToggled = it },
                    onToggleIncreaseContrast = { contrastToggled = it },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_glass_preview", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("settings_glass_slider").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_toggle_reduce_transparency").performClick()
        composeRule.onNodeWithTag("settings_toggle_increase_contrast").performClick()
        assertTrue(reducedToggled)
        assertTrue(contrastToggled)
    }
}
