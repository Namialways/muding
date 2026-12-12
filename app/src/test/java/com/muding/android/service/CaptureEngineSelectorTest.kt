package com.muding.android.service

import android.os.Build
import org.junit.Assert.assertEquals
import org.junit.Test

class CaptureEngineSelectorTest {

    @Test
    fun `uses accessibility capture on Android 11+ when service is running`() {
        assertEquals(
            CaptureEngine.ACCESSIBILITY,
            CaptureEngineSelector.resolve(
                sdkInt = Build.VERSION_CODES.R,
                accessibilityServiceRunning = true
            )
        )
        assertEquals(
            CaptureEngine.ACCESSIBILITY,
            CaptureEngineSelector.resolve(
                sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                accessibilityServiceRunning = true
            )
        )
    }

    @Test
    fun `falls back to MediaProjection when accessibility service is not running`() {
        assertEquals(
            CaptureEngine.MEDIA_PROJECTION,
            CaptureEngineSelector.resolve(
                sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                accessibilityServiceRunning = false
            )
        )
    }

    @Test
    fun `always uses MediaProjection below Android 11`() {
        assertEquals(
            CaptureEngine.MEDIA_PROJECTION,
            CaptureEngineSelector.resolve(
                sdkInt = Build.VERSION_CODES.Q,
                accessibilityServiceRunning = true
            )
        )
    }
}
