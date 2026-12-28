package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.autofill.AutofillManager

data class AutofillSystemStatus(
    val isSupported: Boolean,
    val isEnabled: Boolean,
    val providerSummary: String,
    val supportsSystemPasskeys: Boolean,
)

object AutofillSystemHelper {
    fun getStatus(context: Context): AutofillSystemStatus {
        val supportsPasskeys = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return AutofillSystemStatus(
                isSupported = false,
                isEnabled = false,
                providerSummary = "Android 8+ required for system autofill",
                supportsSystemPasskeys = false,
            )
        }
        val manager = context.getSystemService(AutofillManager::class.java)
        val supported = manager?.isAutofillSupported == true
        val enabled = supported && manager?.hasEnabledAutofillServices() == true
        val provider = when {
            !supported -> "System autofill not supported on this device"
            enabled -> "Active via your Android autofill service"
            else -> "No Android autofill service selected yet"
        }
        return AutofillSystemStatus(
            isSupported = supported,
            isEnabled = enabled,
            providerSummary = provider,
            supportsSystemPasskeys = supportsPasskeys,
        )
    }

    fun openSystemAutofillSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val opened = runCatching {
                val intent = Intent(Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (opened) return true
        }
        return runCatching {
            val fallback = Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallback)
            true
        }.getOrDefault(false)
    }
}
