package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.browser.PageToolsScripts
import com.example.browser.ReaderArticle
import com.example.browser.ReaderBlock
import com.example.browser.ReaderBlockKind
import com.example.data.BookmarkEntity
import com.example.data.BrowserGeneralSettings
import com.example.data.BrowserPreferences
import com.example.data.BrowserProfileEntity
import com.example.data.DownloadEntity
import com.example.data.NoiruseDatabase
import com.example.data.Phase5Repository
import com.example.data.ReaderFont
import com.example.data.ReaderTheme
import com.example.data.SavedLoginEntity
import com.example.data.SearchEngine
import com.example.data.TabEntity
import com.example.data.TabGroupEntity
import com.example.data.ThemeMode
import com.example.ui.components.AutofillVaultSheet
import com.example.ui.components.DownloadsSheet
import com.example.ui.components.FindInPageBar
import com.example.ui.components.ListenMiniBar
import com.example.ui.components.ProfilesSheet
import com.example.ui.components.ReaderOverlay
import com.example.ui.components.SettingsSheet
import com.example.ui.components.TranslateSheet
import com.example.ui.theme.NoiruseTheme
import com.example.util.DownloadHelper
import com.example.util.HomeShortcutHelper
import com.example.util.PageSpeechHelper
import com.example.util.SpeechState
import com.example.util.TranslateHelper
import com.example.util.UrlResolver
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
class Phase5FeaturesTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `url resolver routes queries to selected search engine`() {
        assertTrue(UrlResolver.resolve("privacy browser", SearchEngine.DUCKDUCKGO).startsWith("https://duckduckgo.com/?q="))
        assertTrue(UrlResolver.resolve("compose tips", SearchEngine.BRAVE).startsWith("https://search.brave.com/search?q="))
        assertTrue(UrlResolver.resolve("kotlin flow", SearchEngine.BING).startsWith("https://www.bing.com/search?q="))
        assertTrue(UrlResolver.resolve("reforestation", SearchEngine.ECOSIA).startsWith("https://www.ecosia.org/search?q="))
        assertTrue(UrlResolver.resolve("Noir", SearchEngine.WIKIPEDIA).startsWith("https://en.wikipedia.org/w/index.php?search="))
        assertEquals("https://example.org", UrlResolver.resolve("example.org", SearchEngine.DUCKDUCKGO))
    }

    @Test
    fun `reader script parses extracted json and autofill escapes untrusted characters`() {
        val raw = "\"{\\\"title\\\":\\\"Clean Article\\\",\\\"byline\\\":\\\"Ada\\\",\\\"siteName\\\":\\\"example.com\\\",\\\"url\\\":\\\"https://example.com/post\\\",\\\"blocks\\\":[{\\\"kind\\\":\\\"heading\\\",\\\"text\\\":\\\"Intro\\\"},{\\\"kind\\\":\\\"paragraph\\\",\\\"text\\\":\\\"First paragraph content here.\\\"},{\\\"kind\\\":\\\"quote\\\",\\\"text\\\":\\\"Stay simple.\\\"}]}\""
        val article = PageToolsScripts.parseReaderResult(raw)
        assertNotNull(article)
        assertEquals("Clean Article", article?.title)
        assertEquals("Ada", article?.byline)
        assertEquals(3, article?.blocks?.size)
        assertEquals(ReaderBlockKind.QUOTE, article?.blocks?.last()?.kind)
        assertTrue(article?.fullSpeechText?.contains("Clean Article") == true)

        assertNull(PageToolsScripts.parseReaderResult("null"))

        val trickyScript = PageToolsScripts.buildAutofillJs("user\");alert(1);//", "p'\\w\"\nline")
        assertTrue(trickyScript.contains("user\\\");alert(1);"))
        assertFalse(trickyScript.contains("\"user\");alert(1);"))
        assertFalse(trickyScript.contains("\nline"))
    }

    @Test
    fun `speech chunker splits long text at natural boundaries`() {
        val sentence = "Noiruse keeps browsing calm and fast on Android. "
        val longText = sentence.repeat(120)
        val chunks = PageSpeechHelper.chunkText(longText, maxChars = 500)
        assertTrue(chunks.size > 4)
        assertTrue(chunks.all { it.length <= 500 })
        assertTrue(chunks.all { it.isNotBlank() })
        assertTrue(PageSpeechHelper.chunkText("   ").isEmpty())
    }

    @Test
    fun `translate helper validates schemes and language codes`() {
        val url = TranslateHelper.buildTranslateUrl("https://example.com/news?a=1", "bn")
        assertNotNull(url)
        assertTrue(url!!.startsWith("https://translate.google.com/translate?sl=auto&tl=bn&u="))
        assertNull(TranslateHelper.buildTranslateUrl("file:///data/user/0/offline.mht", "en"))
        assertNull(TranslateHelper.buildTranslateUrl("javascript:alert(1)", "en"))
        assertNull(TranslateHelper.buildTranslateUrl("https://example.com", "bad;lang"))
    }

    @Test
    fun `download helper sanitizes path traversal filenames and formats sizes`() {
        assertEquals("report.pdf", DownloadHelper.sanitizeFileName("../../etc/report.pdf"))
        assertEquals("file_name.zip", DownloadHelper.sanitizeFileName("dir\\file:name.zip"))
        assertEquals("download", DownloadHelper.sanitizeFileName("..."))
        assertEquals("2.0 MB", DownloadHelper.formatBytes(2 * 1024 * 1024L))
        assertEquals("12 KB", DownloadHelper.formatBytes(12 * 1024L))
    }

    @Test
    fun `home shortcut helper only allows http and https launch urls`() {
        val valid = Intent(Intent.ACTION_VIEW, Uri.parse("https://wikipedia.org"))
        assertEquals("https://wikipedia.org", HomeShortcutHelper.extractSafeLaunchUrl(valid))

        val unsafe = Intent(Intent.ACTION_VIEW, Uri.parse("file:///etc/passwd"))
        assertNull(HomeShortcutHelper.extractSafeLaunchUrl(unsafe))
    }

    @Test
    fun `migration 4 to 5 preserves v4 tables and seeds default profile`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_4_5_test.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(4) {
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
                            """
                            CREATE TABLE tab_groups (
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
                            CREATE TABLE bookmarks (
                                id TEXT NOT NULL PRIMARY KEY,
                                url TEXT NOT NULL,
                                title TEXT NOT NULL,
                                isFavorite INTEGER NOT NULL,
                                sortOrder INTEGER NOT NULL,
                                createdAt INTEGER NOT NULL
                            )
                            """.trimIndent(),
                        )
                        db.execSQL("INSERT INTO tabs VALUES ('t1','https://example.com','Example',1,0,0,1,0,'default',0)")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build(),
        )
        val rawDb = helper.writableDatabase
        NoiruseDatabase.MIGRATION_4_5.migrate(rawDb)

        rawDb.query("SELECT profileId FROM tabs WHERE id='t1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(BrowserProfileEntity.DEFAULT_PROFILE_ID, c.getString(0))
        }
        rawDb.query("SELECT name FROM profiles WHERE id='${BrowserProfileEntity.DEFAULT_PROFILE_ID}'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Personal", c.getString(0))
        }
        rawDb.execSQL("INSERT INTO downloads VALUES ('d1',42,'https://example.com/a.pdf','a.pdf','application/pdf',1024,'completed','content://downloads/42',100)")
        rawDb.execSQL("INSERT INTO saved_logins VALUES ('l1','${BrowserProfileEntity.DEFAULT_PROFILE_ID}','example.com','ada','v1:ENC',100)")
        rawDb.close()
        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `phase 5 repository manages downloads, profile isolation, and encrypted logins`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, NoiruseDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = Phase5Repository(
            downloadDao = db.downloadDao(),
            profileDao = db.profileDao(),
            savedLoginDao = db.savedLoginDao(),
            tabDao = db.tabDao(),
            tabGroupDao = db.tabGroupDao(),
            bookmarkDao = db.bookmarkDao(),
            encryptor = { plain -> "v1:${plain.reversed()}" },
            decryptor = { payload -> payload.removePrefix("v1:").reversed() },
        )

        repo.ensureDefaultProfileExists()
        val defaultProfile = repo.profilesFlow.first().first()
        assertEquals("Personal", defaultProfile.name)

        val dl = repo.recordDownload(101L, "https://example.com/file.pdf", "file.pdf", "application/pdf")
        repo.updateDownloadStatus(dl.id, DownloadEntity.STATUS_COMPLETED, 2048L, "content://downloads/101")
        val savedDl = repo.downloadsFlow.first().first()
        assertEquals(DownloadEntity.STATUS_COMPLETED, savedDl.status)
        assertEquals(2048L, savedDl.sizeBytes)
        assertEquals("content://downloads/101", savedDl.localUri)

        val work = repo.createProfile("Work", "green", SearchEngine.BRAVE)!!
        db.tabDao().upsertTab(TabEntity(id = "wt1", url = "https://work.example", profileId = work.id))
        db.tabGroupDao().upsertGroup(TabGroupEntity(id = "wg1", name = "Projects", profileId = work.id))
        db.bookmarkDao().upsert(BookmarkEntity(id = "wb1", url = "https://work.example", title = "Work", profileId = work.id))

        val didSave = repo.saveLogin(
            profileId = work.id,
            rawHost = "https://www.example.com/login",
            username = "ada@example.com",
            plaintextPassword = "s3cr3t-password",
        )
        assertTrue(didSave)
        val savedLogin = repo.savedLoginsFlow.first().first { it.profileId == work.id }
        assertEquals("example.com", savedLogin.host)
        assertNotEquals("s3cr3t-password", savedLogin.encryptedPassword)
        assertEquals("s3cr3t-password", repo.decryptPassword(savedLogin))

        // Deleting a custom profile cascades its tabs, groups, bookmarks, and saved logins
        assertTrue(repo.deleteProfileCascade(work.id))
        assertTrue(db.tabDao().getAllTabs().none { it.profileId == work.id })
        assertTrue(db.tabGroupDao().getAllGroups().none { it.profileId == work.id })
        assertTrue(repo.savedLoginsFlow.first().none { it.profileId == work.id })
        db.close()
    }

    @Test
    fun `browser preferences persists Phase 5 settings`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = BrowserPreferences(context)
        prefs.setSearchEngine(SearchEngine.DUCKDUCKGO)
        prefs.setDefaultTextZoom(130)
        prefs.setDesktopSiteByDefault(true)
        prefs.setReaderFont(ReaderFont.SERIF)
        prefs.setReaderTheme(ReaderTheme.SEPIA)
        prefs.setReaderFontScale(1.25f)
        prefs.setSpeechRate(1.5f)
        prefs.setJavaScriptEnabled(false)
        prefs.setOpenExternalAppsEnabled(false)

        val current = prefs.settings.value
        assertEquals(SearchEngine.DUCKDUCKGO, current.searchEngine)
        assertEquals(130, current.defaultTextZoomPercent)
        assertTrue(current.desktopSiteByDefault)
        assertEquals(ReaderFont.SERIF, current.readerFont)
        assertEquals(ReaderTheme.SEPIA, current.readerTheme)
        assertEquals(1.25f, current.readerFontScale, 0.001f)
        assertEquals(1.5f, current.speechRate, 0.001f)
        assertFalse(current.javaScriptEnabled)
        assertFalse(current.openExternalAppsEnabled)

        prefs.setSearchEngine(SearchEngine.GOOGLE)
        prefs.setDefaultTextZoom(100)
        prefs.setDesktopSiteByDefault(false)
        prefs.setJavaScriptEnabled(true)
        prefs.setOpenExternalAppsEnabled(true)
    }

    @Test
    fun `reader overlay renders article and triggers font theme and listen controls`() {
        var fontSelected: ReaderFont? = null
        var themeSelected: ReaderTheme? = null
        var listened = false
        val article = ReaderArticle(
            url = "https://example.com/a",
            title = "Quiet Software",
            byline = "Ada Lovelace",
            siteName = "example.com",
            blocks = listOf(ReaderBlock(ReaderBlockKind.PARAGRAPH, "Simple software lasts.")),
        )
        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                ReaderOverlay(
                    article = article,
                    isLoading = false,
                    readerTheme = ReaderTheme.AUTO,
                    readerFont = ReaderFont.SANS,
                    fontScale = 1.0f,
                    onSelectTheme = { themeSelected = it },
                    onSelectFont = { fontSelected = it },
                    onAdjustScale = {},
                    onListen = { listened = true },
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reader_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("reader_listen_button").performClick()
        composeRule.onNodeWithTag("reader_font_toggle").performClick()
        composeRule.onNodeWithTag("reader_theme_sepia").performClick()
        assertTrue(listened)
        assertEquals(ReaderFont.SERIF, fontSelected)
        assertEquals(ReaderTheme.SEPIA, themeSelected)
    }

    @Test
    fun `find in page bar and listen mini bar trigger actions`() {
        var nextClicked = false
        var rateChanged: Float? = null
        var toggledSpeech = false
        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                Column {
                    FindInPageBar(
                        query = "noir",
                        activeMatch = 2,
                        totalMatches = 5,
                        onQueryChange = {},
                        onNext = { nextClicked = true },
                        onPrevious = {},
                        onClose = {},
                    )
                    ListenMiniBar(
                        speechState = SpeechState(
                            isActive = true,
                            isPlaying = true,
                            title = "Article",
                            chunkIndex = 0,
                            totalChunks = 3,
                            speechRate = 1.25f,
                        ),
                        onTogglePlayPause = { toggledSpeech = true },
                        onSelectRate = { rateChanged = it },
                        onStop = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("find_in_page_count").assertIsDisplayed()
        composeRule.onNodeWithTag("find_next_button").performClick()
        composeRule.onNodeWithTag("listen_rate_button").performClick()
        composeRule.onNodeWithTag("listen_play_pause_button").performClick()
        assertTrue(nextClicked)
        assertEquals(1.5f, rateChanged)
        assertTrue(toggledSpeech)
    }

    @Test
    fun `translate sheet selects target language`() {
        var chosenLang: String? = null
        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                TranslateSheet(
                    onSelectLanguage = { chosenLang = it },
                    onDismiss = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        composeRule.onNodeWithTag("translate_lang_bn").performScrollTo().performClick()
        assertEquals("bn", chosenLang)
    }

    @Test
    fun `settings sheet updates search engine desktop default and opens sub sheets`() {
        var selectedEngine: SearchEngine? = null
        var openedDownloads = false
        var openedProfiles = false
        var openedAutofill = false
        var toggledDesktop: Boolean? = null

        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                SettingsSheet(
                    settings = BrowserGeneralSettings(),
                    effectiveSearchEngine = SearchEngine.GOOGLE,
                    activeProfileName = "Personal",
                    themeMode = ThemeMode.AUTO,
                    onSelectSearchEngine = { selectedEngine = it },
                    onSelectThemeMode = {},
                    onSetDefaultTextZoom = {},
                    onToggleDesktopDefault = { toggledDesktop = it },
                    onToggleJavaScript = {},
                    onToggleExternalApps = {},
                    onOpenProfiles = { openedProfiles = true },
                    onOpenAutofill = { openedAutofill = true },
                    onOpenDownloads = { openedDownloads = true },
                    onOpenPrivacyReport = {},
                    onOpenSitePermissions = {},
                    onOpenClearData = {},
                    onDismiss = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        composeRule.onNodeWithTag("settings_list", useUnmergedTree = true)
            .performScrollToNode(hasTestTag("settings_engine_duckduckgo"))
        composeRule.onNodeWithTag("settings_engine_duckduckgo").performClick()
        composeRule.onNodeWithTag("settings_list", useUnmergedTree = true)
            .performScrollToNode(hasTestTag("settings_toggle_desktop"))
        composeRule.onNodeWithTag("settings_toggle_desktop").performClick()
        composeRule.onNodeWithTag("settings_list", useUnmergedTree = true)
            .performScrollToNode(hasTestTag("settings_link_profiles"))
        composeRule.onNodeWithTag("settings_link_profiles").performClick()
        composeRule.onNodeWithTag("settings_list", useUnmergedTree = true)
            .performScrollToNode(hasTestTag("settings_link_downloads"))
        composeRule.onNodeWithTag("settings_link_downloads").performClick()
        composeRule.onNodeWithTag("settings_list", useUnmergedTree = true)
            .performScrollToNode(hasTestTag("settings_link_autofill"))
        composeRule.onNodeWithTag("settings_link_autofill").performClick()

        assertEquals(SearchEngine.DUCKDUCKGO, selectedEngine)
        assertEquals(true, toggledDesktop)
        assertTrue(openedProfiles)
        assertTrue(openedDownloads)
        assertTrue(openedAutofill)
    }

    @Test
    fun `profiles sheet opens create dialog and creates profile`() {
        var createdName: String? = null
        var createdEngine: SearchEngine? = null
        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                ProfilesSheet(
                    profiles = listOf(
                        BrowserProfileEntity(
                            id = BrowserProfileEntity.DEFAULT_PROFILE_ID,
                            name = "Personal",
                            isDefault = true,
                        ),
                    ),
                    activeProfileId = BrowserProfileEntity.DEFAULT_PROFILE_ID,
                    onSwitchProfile = {},
                    onCreateProfile = { name, _, engine ->
                        createdName = name
                        createdEngine = engine
                    },
                    onDeleteProfile = {},
                    onDismiss = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        composeRule.onNodeWithTag("profiles_new_button").performClick()
        composeRule.onNodeWithTag("profile_name_input").performTextInput("Study")
        composeRule.onNodeWithTag("profile_create_confirm").performClick()
        assertEquals("Study", createdName)
        assertNotNull(createdEngine)
    }

    @Test
    fun `autofill vault sheet saves encrypted login and triggers fill`() {
        var savedTriple: Triple<String, String, String>? = null
        var filledId: String? = null
        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                AutofillVaultSheet(
                    logins = listOf(
                        SavedLoginEntity(
                            id = "l1",
                            profileId = BrowserProfileEntity.DEFAULT_PROFILE_ID,
                            host = "example.com",
                            username = "ada",
                            encryptedPassword = "v1:ENC",
                        ),
                    ),
                    currentHost = "example.com",
                    isCurrentPageHttps = true,
                    onSaveLogin = { h, u, p -> savedTriple = Triple(h, u, p) },
                    onFillLogin = { filledId = it.id },
                    onDeleteLogin = {},
                    onDismiss = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        composeRule.onNodeWithTag("login_fill_l1").performClick()
        composeRule.onNodeWithTag("autofill_add_button").performClick()
        composeRule.onNodeWithTag("autofill_username_input").performTextInput("bob")
        composeRule.onNodeWithTag("autofill_password_input").performTextInput("secret123")
        composeRule.onNodeWithTag("autofill_save_confirm").performClick()
        assertEquals("l1", filledId)
        assertEquals(Triple("example.com", "bob", "secret123"), savedTriple)
    }

    @Test
    fun `downloads sheet displays status and triggers clear and refresh`() {
        var refreshed = false
        var cleared = false
        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                DownloadsSheet(
                    downloads = listOf(
                        DownloadEntity(
                            id = "d1",
                            systemDownloadId = 10L,
                            url = "https://example.com/a.pdf",
                            fileName = "a.pdf",
                            mimeType = "application/pdf",
                            sizeBytes = 4096L,
                            status = DownloadEntity.STATUS_COMPLETED,
                        ),
                    ),
                    onRefresh = { refreshed = true },
                    onDelete = {},
                    onClearAll = { cleared = true },
                    onDismiss = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        composeRule.onNodeWithTag("download_item_d1").assertIsDisplayed()
        composeRule.onNodeWithTag("downloads_refresh").performClick()
        composeRule.onNodeWithTag("downloads_clear_all").performClick()
        assertTrue(refreshed)
        assertTrue(cleared)
    }
}
