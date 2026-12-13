package com.muding.android.service

import android.os.Build

enum class CaptureEngine {
    SHIZUKU,
    ACCESSIBILITY,
    MEDIA_PROJECTION
}

internal object CaptureEngineSelector {

    fun resolve(
        sdkInt: Int,
        accessibilityServiceRunning: Boolean,
        shizukuReady: Boolean = false
    ): CaptureEngine {
        return when {
            shizukuReady -> CaptureEngine.SHIZUKU
            sdkInt >= Build.VERSION_CODES.R && accessibilityServiceRunning -> CaptureEngine.ACCESSIBILITY
            else -> CaptureEngine.MEDIA_PROJECTION
        }
    }
}
