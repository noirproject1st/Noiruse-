package com.example.util

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat

/**
 * Zero-dependency device-lock authentication helper for Private Browsing.
 * Uses Android's system [BiometricPrompt] on API 28+ (supporting biometric and device PIN/pattern)
 * and falls back to [KeyguardManager.createConfirmDeviceCredentialIntent] on API 24–27.
 */
object PrivateLockHelper {

    fun isDeviceLockAvailable(context: Context): Boolean {
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            ?: return false
        return runCatching { keyguard.isDeviceSecure }.getOrDefault(false)
    }

    fun canUseBiometricPrompt(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bm = context.getSystemService(BiometricManager::class.java) ?: return false
            val allowed = BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
            return bm.canAuthenticate(allowed) == BiometricManager.BIOMETRIC_SUCCESS
        }
        return isDeviceLockAvailable(context)
    }

    fun authenticateWithBiometricPrompt(
        context: Context,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onError: (String?) -> Unit,
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        return try {
            val builder = BiometricPrompt.Builder(context)
                .setTitle(title)
                .setSubtitle(subtitle)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL,
                )
            } else {
                @Suppress("DEPRECATION")
                builder.setDeviceCredentialAllowed(true)
            }

            val prompt = builder.build()
            val signal = CancellationSignal()
            val executor = ContextCompat.getMainExecutor(context)

            prompt.authenticate(
                signal,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        onError(errString?.toString())
                    }

                    override fun onAuthenticationFailed() {
                        // System prompt stays open for retries; no state change needed.
                    }
                },
            )
            true
        } catch (_: Exception) {
            false
        }
    }

    @Suppress("DEPRECATION")
    fun createCredentialIntent(
        context: Context,
        title: String,
        description: String,
    ): Intent? {
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            ?: return null
        if (!keyguard.isDeviceSecure) return null
        return runCatching {
            keyguard.createConfirmDeviceCredentialIntent(title, description)
        }.getOrNull()
    }
}
