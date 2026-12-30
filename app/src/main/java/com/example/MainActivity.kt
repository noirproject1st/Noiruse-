package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.browser.BrowserViewModel
import com.example.data.AppearancePreferences
import com.example.data.BrowserPreferences
import com.example.data.LibraryRepository
import com.example.data.NoiruseDatabase
import com.example.data.OfflinePageStorage
import com.example.data.Phase5Repository
import com.example.data.PrivacyPreferences
import com.example.data.PrivacyRepository
import com.example.data.SessionRepository
import com.example.data.TabStateStorage
import com.example.data.ThemeMode
import com.example.ui.BrowserScreen
import com.example.ui.theme.NoiruseTheme
import com.example.util.ConnectivityMonitor
import com.example.util.HomeShortcutHelper

class MainActivity : ComponentActivity() {

    private val viewModel: BrowserViewModel by viewModels {
        val db = NoiruseDatabase.getInstance(applicationContext)
        val storage = TabStateStorage(applicationContext)
        val offlineStorage = OfflinePageStorage(applicationContext)
        val repository = SessionRepository(
            tabDao = db.tabDao(),
            tabGroupDao = db.tabGroupDao(),
            recentlyClosedDao = db.recentlyClosedDao(),
            stateStorage = storage,
        )
        val libraryRepository = LibraryRepository(
            bookmarkDao = db.bookmarkDao(),
            historyDao = db.historyDao(),
            readingListDao = db.readingListDao(),
            offlinePageDao = db.offlinePageDao(),
            offlineStorage = offlineStorage,
        )
        val privacyRepository = PrivacyRepository(
            privacyDao = db.privacyDao(),
            sitePermissionDao = db.sitePermissionDao(),
        )
        val privacyPreferences = PrivacyPreferences(applicationContext)
        val browserPreferences = BrowserPreferences(applicationContext)
        val phase5Repository = Phase5Repository(
            downloadDao = db.downloadDao(),
            profileDao = db.profileDao(),
            savedLoginDao = db.savedLoginDao(),
            tabDao = db.tabDao(),
            tabGroupDao = db.tabGroupDao(),
            bookmarkDao = db.bookmarkDao(),
        )
        val connectivityMonitor = ConnectivityMonitor(applicationContext)
        val appearancePreferences = AppearancePreferences(applicationContext)
        BrowserViewModel.Factory(
            appContext = applicationContext,
            sessionRepository = repository,
            libraryRepository = libraryRepository,
            privacyRepository = privacyRepository,
            privacyPreferences = privacyPreferences,
            connectivityMonitor = connectivityMonitor,
            appearancePreferences = appearancePreferences,
            phase5Repository = phase5Repository,
            browserPreferences = browserPreferences,
            hiddenElementDao = db.hiddenElementDao(),
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewModel.attachHostContext(this)
        HomeShortcutHelper.extractSafeLaunchUrl(intent)?.let { launchUrl ->
            viewModel.openExternalLaunchUrl(launchUrl)
        }
        enableEdgeToEdge()
        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val isDark = when (uiState.themeMode) {
                ThemeMode.AUTO -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            val topArgb = uiState.sampledTopColorArgb ?: uiState.sampledPageColorArgb
            val bottomArgb = uiState.sampledBottomColorArgb ?: topArgb
            val topIsDark = topArgb?.let { androidx.core.graphics.ColorUtils.calculateLuminance(it) < 0.48 }
            val bottomIsDark = bottomArgb?.let { androidx.core.graphics.ColorUtils.calculateLuminance(it) < 0.48 }
            val effectiveTopDark = if (uiState.isOnStartPage || uiState.isTabGridOpen || topIsDark == null) isDark else topIsDark
            val effectiveBottomDark = if (uiState.isOnStartPage || uiState.isTabGridOpen || bottomIsDark == null) isDark else bottomIsDark

            LaunchedEffect(isDark) {
                viewModel.webViewManager.updateThemeBackgroundColor(isDark)
            }

            LaunchedEffect(effectiveTopDark, effectiveBottomDark, uiState.isOnStartPage, uiState.isTabGridOpen) {
                val statusStyle = if (effectiveTopDark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                val navStyle = if (effectiveBottomDark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = statusStyle, navigationBarStyle = navStyle)
            }

            NoiruseTheme(
                themeMode = uiState.themeMode,
                glassConfig = com.example.ui.theme.NoiruseGlassConfig(
                    intensity = uiState.generalSettings.liquidGlassIntensity,
                    reduceTransparency = uiState.generalSettings.reduceTransparency,
                    increaseContrast = uiState.generalSettings.increaseContrast,
                ),
            ) {
                BrowserScreen(viewModel = viewModel)
            }
        }
    }

    override fun onPause() {
        viewModel.onHostPause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        viewModel.onHostResume()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        val safeUrl = HomeShortcutHelper.extractSafeLaunchUrl(intent) ?: return
        viewModel.openExternalLaunchUrl(safeUrl)
    }

    override fun onDestroy() {
        viewModel.detachHostContext()
        super.onDestroy()
    }
}
