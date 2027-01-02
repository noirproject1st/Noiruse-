package com.example

import android.os.Build
import com.example.ui.theme.NoirusePerformanceTier
import com.example.ui.theme.resolveNoirusePerformanceTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoirusePerformanceTierTest {

    @Test
    fun flagshipDeviceGetsHighTier() {
        val tier = resolveNoirusePerformanceTier(
            sdkInt = Build.VERSION_CODES.TIRAMISU,
            isLowRamDevice = false,
            isPowerSaveMode = false,
            totalRamGb = 8.0f,
        )
        assertEquals(NoirusePerformanceTier.HIGH, tier)
        assertTrue(tier.allowRealTimeBlur)
        assertTrue(tier.allowAgslShader)
        assertTrue(tier.allowTiltParallax)
        assertTrue(tier.allow3dCardDepth)
        assertEquals(1f, tier.blurRadiusScale, 0.001f)
    }

    @Test
    fun midRangeOrOlderApiGetsBalancedTier() {
        val api31 = resolveNoirusePerformanceTier(
            sdkInt = Build.VERSION_CODES.S,
            isLowRamDevice = false,
            isPowerSaveMode = false,
            totalRamGb = 6.0f,
        )
        val ram4gb = resolveNoirusePerformanceTier(
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            isLowRamDevice = false,
            isPowerSaveMode = false,
            totalRamGb = 4.0f,
        )
        assertEquals(NoirusePerformanceTier.BALANCED, api31)
        assertEquals(NoirusePerformanceTier.BALANCED, ram4gb)
        assertTrue(api31.allowRealTimeBlur)
        assertFalse(api31.allowAgslShader)
    }

    @Test
    fun powerSaveOrLowRamGetsLowTier() {
        val powerSave = resolveNoirusePerformanceTier(
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            isLowRamDevice = false,
            isPowerSaveMode = true,
            totalRamGb = 12.0f,
        )
        val lowRamFlag = resolveNoirusePerformanceTier(
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            isLowRamDevice = true,
            isPowerSaveMode = false,
            totalRamGb = 8.0f,
        )
        val lowRamBytes = resolveNoirusePerformanceTier(
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            isLowRamDevice = false,
            isPowerSaveMode = false,
            totalRamGb = 2.0f,
        )
        val oldSdk = resolveNoirusePerformanceTier(
            sdkInt = Build.VERSION_CODES.P,
            isLowRamDevice = false,
            isPowerSaveMode = false,
            totalRamGb = 8.0f,
        )
        listOf(powerSave, lowRamFlag, lowRamBytes, oldSdk).forEach { tier ->
            assertEquals(NoirusePerformanceTier.LOW, tier)
            assertFalse(tier.allowRealTimeBlur)
            assertFalse(tier.allowAgslShader)
            assertFalse(tier.allowTiltParallax)
            assertFalse(tier.allow3dCardDepth)
        }
    }
}
