package com.muding.android.service

import android.os.Build

enum class CaptureEngine {
    ACCESSIBILITY,
    MEDIA_PROJECTION
}

internal object CaptureEngineSelector {

    fun resolve(
        sdkInt: Int,
        accessibilityServiceRunning: Boolean
    ): CaptureEngine {
        return if (sdkInt >= Build.VERSION_CODES.R && accessibilityServiceRunning) {
            CaptureEngine.ACCESSIBILITY
        } else {
            CaptureEngine.MEDIA_PROJECTION
        }
    }
}
