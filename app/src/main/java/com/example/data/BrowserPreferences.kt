package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ReaderTheme(val id: String, val label: String) {
    AUTO("auto", "Auto"),
    LIGHT("light", "Light"),
    SEPIA("sepia", "Sepia"),
    DARK("dark", "Dark"),
    ;

    companion object {
        fun fromId(id: String?): ReaderTheme =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: AUTO
    }
}

enum class ReaderFont(val id: String, val label: String) {
    SANS("sans", "Sans"),
    SERIF("serif", "Serif"),
    ;

    companion object {
        fun fromId(id: String?): ReaderFont =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: SANS
    }
}

data class BrowserGeneralSettings(
    val searchEngine: SearchEngine = SearchEngine.GOOGLE,
    val defaultTextZoomPercent: Int = 100,
    val desktopSiteByDefault: Boolean = false,
    val javaScriptEnabled: Boolean = true,
    val openExternalAppsEnabled: Boolean = true,
    val readerTheme: ReaderTheme = ReaderTheme.AUTO,
    val readerFont: ReaderFont = ReaderFont.SANS,
    val readerFontScale: Float = 1.0f,
    val speechRate: Float = 1.0f,
    val activeProfileId: String = BrowserProfileEntity.DEFAULT_PROFILE_ID,
    val liquidGlassIntensity: Float = DEFAULT_LIQUID_GLASS_INTENSITY,
    val reduceTransparency: Boolean = false,
    val increaseContrast: Boolean = false,
) {
    companion object {
        const val DEFAULT_LIQUID_GLASS_INTENSITY = 0.35f
    }
}

class BrowserPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<BrowserGeneralSettings> = _settings.asStateFlow()

    private fun loadSettings(): BrowserGeneralSettings = BrowserGeneralSettings(
        searchEngine = SearchEngine.fromId(prefs.getString(KEY_SEARCH_ENGINE, SearchEngine.GOOGLE.id)),
        defaultTextZoomPercent = prefs.getInt(KEY_TEXT_ZOOM, 100).coerceIn(MIN_TEXT_ZOOM, MAX_TEXT_ZOOM),
        desktopSiteByDefault = prefs.getBoolean(KEY_DESKTOP_DEFAULT, false),
        javaScriptEnabled = prefs.getBoolean(KEY_JS_ENABLED, true),
        openExternalAppsEnabled = prefs.getBoolean(KEY_OPEN_EXTERNAL_APPS, true),
        readerTheme = ReaderTheme.fromId(prefs.getString(KEY_READER_THEME, ReaderTheme.AUTO.id)),
        readerFont = ReaderFont.fromId(prefs.getString(KEY_READER_FONT, ReaderFont.SANS.id)),
        readerFontScale = prefs.getFloat(KEY_READER_FONT_SCALE, 1.0f).coerceIn(0.85f, 1.6f),
        speechRate = prefs.getFloat(KEY_SPEECH_RATE, 1.0f).coerceIn(0.6f, 2.0f),
        activeProfileId = prefs.getString(KEY_ACTIVE_PROFILE_ID, BrowserProfileEntity.DEFAULT_PROFILE_ID)
            ?.takeIf { it.isNotBlank() } ?: BrowserProfileEntity.DEFAULT_PROFILE_ID,
        liquidGlassIntensity = prefs.getFloat(
            KEY_LIQUID_GLASS_INTENSITY,
            BrowserGeneralSettings.DEFAULT_LIQUID_GLASS_INTENSITY,
        ).coerceIn(0f, 1f),
        reduceTransparency = prefs.getBoolean(KEY_REDUCE_TRANSPARENCY, false),
        increaseContrast = prefs.getBoolean(KEY_INCREASE_CONTRAST, false),
    )

    private fun update(transform: (BrowserGeneralSettings) -> BrowserGeneralSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.edit()
            .putString(KEY_SEARCH_ENGINE, next.searchEngine.id)
            .putInt(KEY_TEXT_ZOOM, next.defaultTextZoomPercent)
            .putBoolean(KEY_DESKTOP_DEFAULT, next.desktopSiteByDefault)
            .putBoolean(KEY_JS_ENABLED, next.javaScriptEnabled)
            .putBoolean(KEY_OPEN_EXTERNAL_APPS, next.openExternalAppsEnabled)
            .putString(KEY_READER_THEME, next.readerTheme.id)
            .putString(KEY_READER_FONT, next.readerFont.id)
            .putFloat(KEY_READER_FONT_SCALE, next.readerFontScale)
            .putFloat(KEY_SPEECH_RATE, next.speechRate)
            .putString(KEY_ACTIVE_PROFILE_ID, next.activeProfileId)
            .putFloat(KEY_LIQUID_GLASS_INTENSITY, next.liquidGlassIntensity)
            .putBoolean(KEY_REDUCE_TRANSPARENCY, next.reduceTransparency)
            .putBoolean(KEY_INCREASE_CONTRAST, next.increaseContrast)
            .apply()
    }

    fun setSearchEngine(engine: SearchEngine) = update { it.copy(searchEngine = engine) }

    fun setDefaultTextZoom(percent: Int) = update {
        it.copy(defaultTextZoomPercent = percent.coerceIn(MIN_TEXT_ZOOM, MAX_TEXT_ZOOM))
    }

    fun setDesktopSiteByDefault(enabled: Boolean) = update { it.copy(desktopSiteByDefault = enabled) }

    fun setJavaScriptEnabled(enabled: Boolean) = update { it.copy(javaScriptEnabled = enabled) }

    fun setOpenExternalAppsEnabled(enabled: Boolean) = update { it.copy(openExternalAppsEnabled = enabled) }

    fun setReaderTheme(theme: ReaderTheme) = update { it.copy(readerTheme = theme) }

    fun setReaderFont(font: ReaderFont) = update { it.copy(readerFont = font) }

    fun setReaderFontScale(scale: Float) = update {
        it.copy(readerFontScale = scale.coerceIn(0.85f, 1.6f))
    }

    fun setSpeechRate(rate: Float) = update {
        it.copy(speechRate = rate.coerceIn(0.6f, 2.0f))
    }

    fun setActiveProfileId(profileId: String) = update {
        it.copy(activeProfileId = profileId.ifBlank { BrowserProfileEntity.DEFAULT_PROFILE_ID })
    }

    fun setLiquidGlassIntensity(intensity: Float) = update {
        it.copy(liquidGlassIntensity = intensity.coerceIn(0f, 1f))
    }

    fun setReduceTransparency(enabled: Boolean) = update {
        it.copy(reduceTransparency = enabled)
    }

    fun setIncreaseContrast(enabled: Boolean) = update {
        it.copy(increaseContrast = enabled)
    }

    companion object {
        const val PREFS_NAME = "noiruse_browser_prefs"
        const val MIN_TEXT_ZOOM = 50
        const val MAX_TEXT_ZOOM = 200
        const val TEXT_ZOOM_STEP = 10

        private const val KEY_SEARCH_ENGINE = "search_engine"
        private const val KEY_TEXT_ZOOM = "default_text_zoom"
        private const val KEY_DESKTOP_DEFAULT = "desktop_site_default"
        private const val KEY_JS_ENABLED = "javascript_enabled"
        private const val KEY_OPEN_EXTERNAL_APPS = "open_external_apps"
        private const val KEY_READER_THEME = "reader_theme"
        private const val KEY_READER_FONT = "reader_font"
        private const val KEY_READER_FONT_SCALE = "reader_font_scale"
        private const val KEY_SPEECH_RATE = "speech_rate"
        private const val KEY_ACTIVE_PROFILE_ID = "active_profile_id"
        private const val KEY_LIQUID_GLASS_INTENSITY = "liquid_glass_intensity"
        private const val KEY_REDUCE_TRANSPARENCY = "reduce_transparency"
        private const val KEY_INCREASE_CONTRAST = "increase_contrast"
    }
}
