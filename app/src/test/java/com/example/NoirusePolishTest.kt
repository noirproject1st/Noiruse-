package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.BrowserGeneralSettings
import com.example.data.SearchEngine
import com.example.data.ThemeMode
import com.example.ui.components.MoreMenuPopup
import com.example.ui.components.SettingsSheet
import com.example.ui.theme.NoiruseTheme
import com.example.util.UrlResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NoirusePolishTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `toMobileUrlIfDesktopVariant converts desktop youtube links cleanly`() {
        assertEquals(
            "https://m.youtube.com/watch?v=abc123",
            UrlResolver.toMobileUrlIfDesktopVariant("https://www.youtube.com/watch?v=abc123&app=desktop"),
        )
        assertEquals(
            "https://m.youtube.com/results?search_query=noiruse",
            UrlResolver.toMobileUrlIfDesktopVariant("https://youtube.com/results?search_query=noiruse&persist_app=1"),
        )
        assertEquals(
            "https://aistudio.google.com/prompts",
            UrlResolver.toMobileUrlIfDesktopVariant("https://aistudio.google.com/prompts"),
        )
    }

    @Test
    fun `hasClipboardTextHint detects text clip without crashing on empty clipboard`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.clearPrimaryClip()
        assertFalse(UrlResolver.hasClipboardTextHint(context))

        clipboard.setPrimaryClip(ClipData.newPlainText("url", "https://m.youtube.com"))
        assertTrue(UrlResolver.hasClipboardTextHint(context))
    }

    @Test
    fun `settings sheet omits developer notes and duplicate privacy report link`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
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
                )
            }
        }
        composeRule.waitForIdle()
        assertEquals(
            0,
            composeRule.onAllNodesWithText(context.getString(R.string.settings_limitations_title)).fetchSemanticsNodes().size,
        )
        assertEquals(
            0,
            composeRule.onAllNodesWithText(context.getString(R.string.settings_blur_honest_note)).fetchSemanticsNodes().size,
        )
        assertEquals(
            0,
            composeRule.onAllNodesWithText(context.getString(R.string.privacy_report_title)).fetchSemanticsNodes().size,
        )
    }

    @Test
    fun `more menu disables share and bookmark actions on start page`() {
        var shareClicked = false
        var bookmarkClicked = false
        composeRule.setContent {
            NoiruseTheme(themeMode = ThemeMode.DARK) {
                MoreMenuPopup(
                    visible = true,
                    isOnStartPage = true,
                    isBookmarked = false,
                    pageTintColor = null,
                    onShare = { shareClicked = true },
                    onToggleBookmark = { bookmarkClicked = true },
                    onAddBookmarkTo = {},
                    onNewTab = {},
                    onNewPrivateTab = {},
                    onOpenBookmarks = {},
                    onOpenAllTabs = {},
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("more_menu_share").assertIsDisplayed().assertIsNotEnabled()
        composeRule.onNodeWithTag("more_menu_bookmark").assertIsDisplayed().assertIsNotEnabled()
        composeRule.onNodeWithTag("more_menu_bookmark_to").assertIsDisplayed().assertIsNotEnabled()
        composeRule.onNodeWithTag("more_menu_new_tab").assertIsEnabled()
        assertFalse(shareClicked)
        assertFalse(bookmarkClicked)
    }

    @Test
    fun `more menu enables share and bookmark actions on webpages`() {
        var shareClicked = false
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
                    onOpenBookmarks = {},
                    onOpenAllTabs = {},
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("more_menu_share").assertIsEnabled().performClick()
        assertTrue(shareClicked)
    }
}
