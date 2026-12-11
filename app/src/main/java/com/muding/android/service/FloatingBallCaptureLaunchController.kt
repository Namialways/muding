package com.muding.android.service

internal class FloatingBallCaptureLaunchController(
    private val nowMs: () -> Long = { System.currentTimeMillis() },
    private val pendingTimeoutMs: Long = DEFAULT_PENDING_TIMEOUT_MS
) {

    sealed interface Decision {
        data object Ignore : Decision
        data object RequestPermission : Decision
        data class StartCapture(
            val startDelayMs: Long,
            val dropFirstFrame: Boolean
        ) : Decision
    }

    private var pendingLaunch = false
    private var pendingSinceMs = 0L

    fun requestCapture(hasActiveProjection: Boolean): Decision {
        val now = nowMs()
        if (pendingLaunch && (now - pendingSinceMs) < pendingTimeoutMs) {
            return Decision.Ignore
        }
        pendingLaunch = true
        pendingSinceMs = now
        return if (hasActiveProjection) {
            Decision.StartCapture(
                startDelayMs = ACTIVE_PROJECTION_START_DELAY_MS,
                dropFirstFrame = false
            )
        } else {
            Decision.RequestPermission
        }
    }

    fun onPermissionGranted(): Decision {
        if (!pendingLaunch) {
            return Decision.Ignore
        }
        pendingSinceMs = nowMs()
        return Decision.StartCapture(
            startDelayMs = FIRST_CAPTURE_AFTER_PERMISSION_START_DELAY_MS,
            dropFirstFrame = false
        )
    }

    fun onPermissionDenied() {
        pendingLaunch = false
        pendingSinceMs = 0L
    }

    fun onCaptureUiShown() {
        pendingLaunch = false
        pendingSinceMs = 0L
    }

    fun onCaptureFailed() {
        pendingLaunch = false
        pendingSinceMs = 0L
    }

    fun hasPendingLaunch(): Boolean = pendingLaunch

    companion object {
        private const val ACTIVE_PROJECTION_START_DELAY_MS = 0L
        private const val FIRST_CAPTURE_AFTER_PERMISSION_START_DELAY_MS = 550L
        private const val DEFAULT_PENDING_TIMEOUT_MS = 8_000L
    }
}
