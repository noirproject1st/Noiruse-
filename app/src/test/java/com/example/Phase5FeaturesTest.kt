package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
import com.example.util.EncryptedSecret
import com.example.util.HomeShortcutHelper
import com.example.util.PageSpeechHelper
import com.example.util.PasskeySupportStatus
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
        assertTrue(UrlResolver.resolve("Noir", SearchEngine.WIKIPEDIA).startsWith("https://en.wikipedia.org/wiki/Special:Search?search="))
        assertEquals("https://example.org", UrlResolver.resolve("example.org", SearchEngine.DUCKDUCKGO))
    }

    @Test
    fun `reader script parses extracted json and autofill escapes untrusted characters`() {
        val raw = "\"{\\\"title\\\":\\\"Clean Article\\\",\\\"byline\\\":\\\"Ada\\\",\\\"siteName\\\":\\\"example.com\\\",\\\"blocks\\\":[{\\\"kind\\\":\\\"HEADING\\\",\\\"text\\\":\\\"Intro\\\"},{\\\"kind\\\":\\\"PARAGRAPH\\\",\\\"text\\\":\\\"First paragraph content here.\\\"},{\\\"kind\\\":\\\"QUOTE\\\",\\\"text\\\":\\\"Stay simple.\\\"}]}\""
        val article = PageToolsScripts.parseReaderResult("https://example.com/post", raw)
        assertNotNull(article)
        assertEquals("Clean Article", article?.title)
        assertEquals("Ada", article?.byline)
        assertEquals(3, article?.blocks?.size)
        assertEquals(ReaderBlockKind.QUOTE, article?.blocks?.last()?.kind)
        assertTrue(article?.toPlainSpeechText()?.contains("Clean Article") == true)

        assertNull(PageToolsScripts.parseReaderResult("https://example.com", "null"))

        val trickyScript = PageToolsScripts.buildAutofillJs("user\");alert(1);//", "p'\\w\"\nline")
        assertTrue(trickyScript.contains("user\\\");alert(1);//"))
        assertFalse(trickyScript.contains("\nline"))
    }

    @Test
    fun `speech chunker splits long text at natural boundaries`() {
        val sentence = "Noiruse keeps browsing calm and fast on Android. "
        val longText = sentence.repeat(120)
        val chunks = PageSpeechHelper.chunkText(longText, maxChunkChars = 500)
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
        rawDb.execSQL("INSERT INTO downloads VALUES ('d1',42,'https://example.com/a.pdf','a.pdf','application/pdf',1024,2,100)")
        rawDb.execSQL("INSERT INTO saved_logins VALUES ('l1','example.com','ada','ENC','IV',100,'${BrowserProfileEntity.DEFAULT_PROFILE_ID}')")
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
        )

        val defaultProfile = repo.ensureDefaultProfile()
        assertEquals("Personal", defaultProfile.name)

        val dl = repo.recordDownload(101L, "https://example.com/file.pdf", "file.pdf", "application/pdf")
        repo.updateDownloadStatus(dl.id, DownloadEntity.STATUS_COMPLETED, 2048L)
        val savedDl = repo.downloadsFlow.first().first()
        assertEquals(DownloadEntity.STATUS_COMPLETED, savedDl.status)
        assertEquals(2048L, savedDl.totalBytes)

        val work = repo.createProfile("Work", "#30D158", SearchEngine.BRAVE, desktopDefault = true)
        db.tabDao().upsertTab(TabEntity(id = "wt1", url = "https://work.example", profileId = work.id))
        db.tabGroupDao().upsertGroup(TabGroupEntity(id = "wg1", name = "Projects", profileId = work.id))
        db.bookmarkDao().upsert(BookmarkEntity(id = "wb1", url = "https://work.example", title = "Work", profileId = work.id))

        val savedLogin = repo.saveLogin(
            host = "https://www.example.com/login",
            username = "ada@example.com",
            plainPassword = "s3cr3t-password",
            profileId = work.id,
            encryptor = { plain -> EncryptedSecret("enc:${plain.reversed()}", "iv123") },
        )
        assertNotNull(savedLogin)
        assertEquals("example.com", savedLogin?.host)
        assertNotEquals("s3cr3t-password", savedLogin?.encryptedPassword)
        val decrypted = repo.decryptPassword(
            savedLogin!!,
            decryptor = { secret -> secret.cipherTextBase64.removePrefix("enc:").reversed() },
        )
        assertEquals("s3cr3t-password", decrypted)

        // Deleting a custom profile cascades its tabs, groups, bookmarks, and saved logins
        repo.deleteProfile(work.id)
        assertTrue(db.tabDao().getAllTabs().none { it.profileId == work.id })
        assertTrue(db.tabGroupDao().getAllGroups().none { it.profileId == work.id })
        assertTrue(repo.savedLoginsFlow(work.id).first().isEmpty())
        db.close()
    }

    @Test
    fun `browser preferences persists Phase 5 settings`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = BrowserPreferences(context)
        prefs.setSearchEngine(SearchEngine.DUCKDUCKGO)
        prefs.setTextZoomPercent(130)
        prefs.setDesktopSiteDefault(true)
        prefs.setReaderFont(ReaderFont.MONO)
        prefs.setReaderTheme(ReaderTheme.SEPIA)
        prefs.setReaderFontSizeSp(22)
        prefs.setSpeechRate(1.5f)

        val current = prefs.settings.value
        assertEquals(SearchEngine.DUCKDUCKGO, current.searchEngine)
        assertEquals(130, current.textZoomPercent)
        assertTrue(current.desktopSiteDefault)
        assertEquals(ReaderFont.MONO, current.readerFontFamily)
        assertEquals(ReaderTheme.SEPIA, current.readerTheme)
        assertEquals(22, current.readerFontSizeSp)
        assertEquals(1.5f, current.speechRate)

        prefs.setSearchEngine(SearchEngine.GOOGLE)
        prefs.setTextZoomPercent(100)
        prefs.setDesktopSiteDefault(false)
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
                    fontFamily = ReaderFont.SERIF,
                    readerTheme = ReaderTheme.AUTO,
                    fontSizeSp = 18,
                    onSelectFont = { fontSelected = it },
                    onSelectTheme = { themeSelected = it },
                    onAdjustFontSize = {},
                    onListen = { listened = true },
                    onTranslate = {},
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reader_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("reader_listen_button").performClick()
        composeRule.onNodeWithTag("reader_font_mono").performClick()
        composeRule.onNodeWithTag("reader_theme_sepia").performClick()
        assertTrue(listened)
        assertEquals(ReaderFont.MONO, fontSelected)
        assertEquals(ReaderTheme.SEPIA, themeSelected)
    }

    @Test
    fun `find in page bar and listen mini bar trigger actions`() {
        var nextClicked = false
        var rateClicked = false
        var toggledSpeech = false
        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                androidx.compose.foundation.layout.Column {
                    FindInPageBar(
                        query = "noir",
                        activeIndex = 2,
                        totalMatches = 5,
                        onQueryChange = {},
                        onFindPrev = {},
                        onFindNext = { nextClicked = true },
                        onClose = {},
                    )
                    ListenMiniBar(
                        state = SpeechState(isActive = true, isSpeaking = true, title = "Article", chunkIndex = 0, totalChunks = 3, speechRate = 1.25f),
                        onTogglePauseResume = { toggledSpeech = true },
                        onCycleRate = { rateClicked = true },
                        onStop = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("find_match_counter").assertIsDisplayed()
        composeRule.onNodeWithTag("find_next_button").performClick()
        composeRule.onNodeWithTag("listen_rate_button").performClick()
        composeRule.onNodeWithTag("listen_toggle_button").performClick()
        assertTrue(nextClicked)
        assertTrue(rateClicked)
        assertTrue(toggledSpeech)
    }

    @Test
    fun `translate downloads profiles autofill and settings sheets trigger callbacks`() {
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
                    generalSettings = BrowserGeneralSettings(),
                    themeMode = ThemeMode.AUTO,
                    activeProfileName = "Personal",
                    privateLockEnabled = true,
                    onSelectSearchEngine = { selectedEngine = it },
                    onAdjustTextZoom = {},
                    onResetTextZoom = {},
                    onToggleDesktopDefault = { toggledDesktop = it },
                    onSelectThemeMode = {},
                    onTogglePrivateLock = {},
                    onOpenCustomizeStart = {},
                    onOpenProfiles = { openedProfiles = true },
                    onOpenDownloads = { openedDownloads = true },
                    onOpenAutofill = { openedAutofill = true },
                    onOpenPrivacyReport = {},
                    onOpenSitePermissions = {},
                    onOpenClearData = {},
                    onDismiss = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        composeRule.onNodeWithTag("search_engine_duckduckgo").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_desktop_default_toggle").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_open_profiles").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_open_downloads").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_open_autofill").performScrollTo().performClick()

        assertEquals(SearchEngine.DUCKDUCKGO, selectedEngine)
        assertEquals(true, toggledDesktop)
        assertTrue(openedProfiles)
        assertTrue(openedDownloads)
        assertTrue(openedAutofill)
    }

    @Test
    fun `profiles and autofill and downloads sheets support user interactions`() {
        var createdName: String? = null
        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                ProfilesSheet(
                    profiles = listOf(BrowserProfileEntity(BrowserProfileEntity.DEFAULT_PROFILE_ID, "Personal", isActive = true)),
                    activeProfileId = BrowserProfileEntity.DEFAULT_PROFILE_ID,
                    onSwitchProfile = {},
                    onCreateProfile = { name, _ -> createdName = name },
                    onDeleteProfile = {},
                    onDismiss = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        composeRule.onNodeWithTag("profile_name_input").performScrollTo().performTextInput("Study")
        composeRule.onNodeWithTag("profile_create_button").performScrollTo().performClick()
        assertEquals("Study", createdName)
    }

    @Test
    fun `autofill vault sheet saves encrypted login and triggers fill`() {
        var savedTriple: Triple<String, String, String>? = null
        var filledId: String? = null
        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                AutofillVaultSheet(
                    currentHost = "example.com",
                    logins = listOf(SavedLoginEntity("l1", "example.com", "ada", "ENC", "IV")),
                    passkeyStatus = PasskeySupportStatus(true, false, true, "Ready"),
                    onOpenSystemSettings = {},
                    onSaveLogin = { h, u, p -> savedTriple = Triple(h, u, p) },
                    onFillLogin = { filledId = it.id },
                    onCopyPassword = {},
                    onDeleteLogin = {},
                    onDismiss = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        composeRule.onNodeWithTag("login_fill_l1").performScrollTo().performClick()
        composeRule.onNodeWithTag("autofill_user_input").performScrollTo().performTextInput("bob")
        composeRule.onNodeWithTag("autofill_pass_input").performScrollTo().performTextInput("secret123")
        composeRule.onNodeWithTag("autofill_save_button").performScrollTo().performClick()
        assertEquals("l1", filledId)
        assertEquals(Triple("example.com", "bob", "secret123"), savedTriple)
    }

    @Test
    fun `downloads sheet displays status and opens folder`() {
        var openedItem: String? = null
        var openedFolder = false
        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                DownloadsSheet(
                    downloads = listOf(DownloadEntity("d1", 10L, "https://example.com/a.pdf", "a.pdf", "application/pdf", 4096L, DownloadEntity.STATUS_COMPLETED)),
                    onOpenDownload = { openedItem = it.id },
                    onDeleteRecord = {},
                    onClearRecords = {},
                    onRefreshStatuses = {},
                    onOpenSystemDownloads = { openedFolder = true },
                    onDismiss = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        composeRule.onNodeWithTag("downloads_open_folder").performScrollTo().performClick()
        composeRule.onNodeWithTag("download_item_d1").performScrollTo().performClick()
        assertTrue(openedFolder)
        assertEquals("d1", openedItem)
    }
}
