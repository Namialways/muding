package com.muding.android.service

import android.os.Build
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class CaptureEngineSelectorTest {

    @Test
    fun `prefers Shizuku over accessibility and MediaProjection when ready`() {
        assertEquals(
            CaptureEngine.SHIZUKU,
            CaptureEngineSelector.resolve(
                sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                accessibilityServiceRunning = true,
                shizukuReady = true
            )
        )
        assertEquals(
            CaptureEngine.SHIZUKU,
            CaptureEngineSelector.resolve(
                sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                accessibilityServiceRunning = false,
                shizukuReady = true
            )
        )
    }

    @Test
    fun `parses screencap raw headers for both 12-byte and 16-byte formats`() {
        val pixels = 4 * 3 * 4
        val raw12 = ByteBuffer.allocate(12 + pixels).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(4)
            putInt(3)
            putInt(1) // RGBA_8888
        }.array()
        val parsed12 = ShizukuScreenshotController.parseScreencapRawHeader(raw12)
        assertNotNull(parsed12)
        assertEquals(12, parsed12?.headerBytes)
        assertEquals(4, parsed12?.width)
        assertEquals(3, parsed12?.height)

        val raw16 = ByteBuffer.allocate(16 + pixels).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(4)
            putInt(3)
            putInt(1) // RGBA_8888
            putInt(0) // colorSpace
        }.array()
        val parsed16 = ShizukuScreenshotController.parseScreencapRawHeader(raw16)
        assertNotNull(parsed16)
        assertEquals(16, parsed16?.headerBytes)

        assertNull(ShizukuScreenshotController.parseScreencapRawHeader(ByteArray(10)))
    }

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
