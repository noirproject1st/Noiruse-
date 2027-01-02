package com.example.ui.theme

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Adaptive device performance tiering so Noiruse keeps silky 60/120Hz frame pacing and respects
 * battery/thermal conditions across flagship, mid-range, and low-RAM/Battery-Saver devices.
 */
enum class NoirusePerformanceTier(
    val allowRealTimeBlur: Boolean,
    val allowAgslShader: Boolean,
    val allowTiltParallax: Boolean,
    val allow3dCardDepth: Boolean,
    val blurRadiusScale: Float,
    val elevationScale: Float,
) {
    HIGH(
        allowRealTimeBlur = true,
        allowAgslShader = true,
        allowTiltParallax = true,
        allow3dCardDepth = true,
        blurRadiusScale = 1f,
        elevationScale = 1f,
    ),
    BALANCED(
        allowRealTimeBlur = true,
        allowAgslShader = false,
        allowTiltParallax = true,
        allow3dCardDepth = true,
        blurRadiusScale = 0.68f,
        elevationScale = 0.85f,
    ),
    LOW(
        allowRealTimeBlur = false,
        allowAgslShader = false,
        allowTiltParallax = false,
        allow3dCardDepth = false,
        blurRadiusScale = 0f,
        elevationScale = 0.60f,
    ),
}

val LocalNoirusePerformanceTier = staticCompositionLocalOf { NoirusePerformanceTier.HIGH }

/** Pure classification helper suitable for JVM unit testing. */
fun resolveNoirusePerformanceTier(
    sdkInt: Int,
    isLowRamDevice: Boolean,
    isPowerSaveMode: Boolean,
    totalRamGb: Float,
): NoirusePerformanceTier {
    if (isLowRamDevice || isPowerSaveMode || sdkInt < Build.VERSION_CODES.Q || totalRamGb < 3.0f) {
        return NoirusePerformanceTier.LOW
    }
    if (sdkInt >= Build.VERSION_CODES.TIRAMISU && totalRamGb >= 5.5f) {
        return NoirusePerformanceTier.HIGH
    }
    return NoirusePerformanceTier.BALANCED
}

@Composable
fun rememberNoirusePerformanceTier(): NoirusePerformanceTier {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    fun computeTier(): NoirusePerformanceTier = runCatching {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val totalRamGb = if (memInfo.totalMem > 0L) {
            memInfo.totalMem / (1024f * 1024f * 1024f)
        } else {
            6f // Conservative default when ActivityManager reports 0 (e.g. unit test sandbox)
        }
        resolveNoirusePerformanceTier(
            sdkInt = Build.VERSION.SDK_INT,
            isLowRamDevice = am?.isLowRamDevice == true,
            isPowerSaveMode = pm?.isPowerSaveMode == true,
            totalRamGb = totalRamGb,
        )
    }.getOrDefault(NoirusePerformanceTier.BALANCED)

    var tier by remember(context) { mutableStateOf(computeTier()) }

    DisposableEffect(context, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                tier = computeTier()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    return tier
}
