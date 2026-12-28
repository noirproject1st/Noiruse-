package com.example.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

enum class ThemeMode(val storageKey: String) {
    AUTO("auto"),
    LIGHT("light"),
    DARK("dark");

    fun next(): ThemeMode = when (this) {
        AUTO -> LIGHT
        LIGHT -> DARK
        DARK -> AUTO
    }

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: AUTO
    }
}

enum class StartWallpaper(val storageKey: String) {
    DEFAULT("default"),
    AURORA("aurora"),
    SAND("sand"),
    MINIMAL("minimal"),
    CUSTOM("custom");

    companion object {
        fun fromKey(key: String?): StartWallpaper =
            entries.firstOrNull { it.storageKey == key } ?: DEFAULT
    }
}

class AppearancePreferences(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("noiruse_appearance", Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(ThemeMode.fromKey(prefs.getString(KEY_THEME, null)))
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _wallpaper = MutableStateFlow(StartWallpaper.fromKey(prefs.getString(KEY_WALLPAPER, null)))
    val wallpaper: StateFlow<StartWallpaper> = _wallpaper.asStateFlow()

    private val _customWallpaperPath = MutableStateFlow(
        prefs.getString(KEY_CUSTOM_WALLPAPER_PATH, null)?.takeIf { File(it).exists() },
    )
    val customWallpaperPath: StateFlow<String?> = _customWallpaperPath.asStateFlow()

    private val _showFavorites = MutableStateFlow(prefs.getBoolean(KEY_SHOW_FAVORITES, true))
    val showFavorites: StateFlow<Boolean> = _showFavorites.asStateFlow()

    private val _showFrequentlyVisited = MutableStateFlow(prefs.getBoolean(KEY_SHOW_FREQUENT, true))
    val showFrequentlyVisited: StateFlow<Boolean> = _showFrequentlyVisited.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.storageKey).apply()
        _themeMode.value = mode
    }

    fun cycleThemeMode() {
        setThemeMode(_themeMode.value.next())
    }

    fun setWallpaper(wallpaper: StartWallpaper) {
        prefs.edit().putString(KEY_WALLPAPER, wallpaper.storageKey).apply()
        _wallpaper.value = wallpaper
    }

    fun setShowFavorites(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_FAVORITES, show).apply()
        _showFavorites.value = show
    }

    fun setShowFrequentlyVisited(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_FREQUENT, show).apply()
        _showFrequentlyVisited.value = show
    }

    suspend fun saveCustomWallpaper(sourceUri: Uri): Boolean = withContext(Dispatchers.IO) {
        val targetDir = File(appContext.filesDir, WALLPAPER_DIR).apply { mkdirs() }
        val targetFile = File(targetDir, "wallpaper_${System.currentTimeMillis()}.jpg")
        val oldPath = prefs.getString(KEY_CUSTOM_WALLPAPER_PATH, null)

        val copied = runCatching {
            appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
                targetFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } != null && targetFile.length() > 0L
        }.getOrDefault(false)

        if (copied) {
            oldPath?.let { path ->
                runCatching {
                    val prev = File(path)
                    if (prev.exists() && prev.absolutePath != targetFile.absolutePath) {
                        prev.delete()
                    }
                }
            }
            prefs.edit()
                .putString(KEY_CUSTOM_WALLPAPER_PATH, targetFile.absolutePath)
                .putString(KEY_WALLPAPER, StartWallpaper.CUSTOM.storageKey)
                .apply()
            _customWallpaperPath.value = targetFile.absolutePath
            _wallpaper.value = StartWallpaper.CUSTOM
        } else {
            runCatching { if (targetFile.exists()) targetFile.delete() }
        }
        copied
    }

    companion object {
        private const val KEY_THEME = "theme_mode"
        private const val KEY_WALLPAPER = "start_wallpaper"
        private const val KEY_CUSTOM_WALLPAPER_PATH = "custom_wallpaper_path"
        private const val KEY_SHOW_FAVORITES = "show_favorites"
        private const val KEY_SHOW_FREQUENT = "show_frequently_visited"
        private const val WALLPAPER_DIR = "wallpapers"
    }
}
