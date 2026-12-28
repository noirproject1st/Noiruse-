package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PrivacySettings(
    val contentBlockerEnabled: Boolean = true,
    val popupBlockerEnabled: Boolean = true,
    val trackingProtectionEnabled: Boolean = true,
    val blockThirdPartyCookies: Boolean = true,
    val fraudWarningEnabled: Boolean = true,
    val privateLockEnabled: Boolean = false,
)

class PrivacyPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<PrivacySettings> = _settings.asStateFlow()

    private fun readSettings(): PrivacySettings = PrivacySettings(
        contentBlockerEnabled = prefs.getBoolean(KEY_CONTENT_BLOCKER, true),
        popupBlockerEnabled = prefs.getBoolean(KEY_POPUP_BLOCKER, true),
        trackingProtectionEnabled = prefs.getBoolean(KEY_TRACKING_PROTECTION, true),
        blockThirdPartyCookies = prefs.getBoolean(KEY_BLOCK_THIRD_PARTY_COOKIES, true),
        fraudWarningEnabled = prefs.getBoolean(KEY_FRAUD_WARNING, true),
        privateLockEnabled = prefs.getBoolean(KEY_PRIVATE_LOCK, false),
    )

    fun setContentBlockerEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CONTENT_BLOCKER, enabled).apply()
        _settings.value = _settings.value.copy(contentBlockerEnabled = enabled)
    }

    fun setPopupBlockerEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_POPUP_BLOCKER, enabled).apply()
        _settings.value = _settings.value.copy(popupBlockerEnabled = enabled)
    }

    fun setTrackingProtectionEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TRACKING_PROTECTION, enabled).apply()
        _settings.value = _settings.value.copy(trackingProtectionEnabled = enabled)
    }

    fun setBlockThirdPartyCookies(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BLOCK_THIRD_PARTY_COOKIES, enabled).apply()
        _settings.value = _settings.value.copy(blockThirdPartyCookies = enabled)
    }

    fun setFraudWarningEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FRAUD_WARNING, enabled).apply()
        _settings.value = _settings.value.copy(fraudWarningEnabled = enabled)
    }

    fun setPrivateLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PRIVATE_LOCK, enabled).apply()
        _settings.value = _settings.value.copy(privateLockEnabled = enabled)
    }

    companion object {
        private const val PREFS_NAME = "noiruse_privacy_prefs"
        private const val KEY_CONTENT_BLOCKER = "content_blocker_enabled"
        private const val KEY_POPUP_BLOCKER = "popup_blocker_enabled"
        private const val KEY_TRACKING_PROTECTION = "tracking_protection_enabled"
        private const val KEY_BLOCK_THIRD_PARTY_COOKIES = "block_third_party_cookies"
        private const val KEY_FRAUD_WARNING = "fraud_warning_enabled"
        private const val KEY_PRIVATE_LOCK = "private_lock_enabled"
    }
}
