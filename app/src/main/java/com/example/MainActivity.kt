package com.example

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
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
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        ensureSystemBarsVisible()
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
                window.setBackgroundDrawable(
                    ColorDrawable(if (isDark) 0xFF0A0D13.toInt() else 0xFFF3F6FC.toInt()),
                )
            }

            // Update only icon/gesture-pill contrast in place without re-calling enableEdgeToEdge()
            // to avoid OxygenOS 16 navigation bar relayout jitter or disappearing gesture pills.
            LaunchedEffect(effectiveTopDark, effectiveBottomDark) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !effectiveTopDark
                controller.isAppearanceLightNavigationBars = !effectiveBottomDark
                if (viewModel.fullscreenVideoView.value == null) {
                    controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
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

    private fun ensureSystemBarsVisible() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
        controller.show(WindowInsetsCompat.Type.systemBars())
    }

    override fun onPause() {
        viewModel.onHostPause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        if (viewModel.fullscreenVideoView.value == null) {
            ensureSystemBarsVisible()
        }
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
