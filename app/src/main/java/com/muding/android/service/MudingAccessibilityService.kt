package com.muding.android.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import androidx.annotation.RequiresApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import java.lang.ref.WeakReference
import kotlin.coroutines.resume

sealed interface AccessibilityCaptureResult {
    data class Success(val bitmap: Bitmap) : AccessibilityCaptureResult
    data object RateLimited : AccessibilityCaptureResult
    data object Unavailable : AccessibilityCaptureResult
    data class Failed(val errorCode: Int, val message: String) : AccessibilityCaptureResult
}

/**
 * 最小权限无障碍截屏服务：仅声明 canTakeScreenshot，不监听任何界面事件、不读取控件树。
 */
class MudingAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instanceRef = WeakReference(this)
        _isRunningFlow.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // 不订阅也不处理任何界面事件
    }

    override fun onInterrupt() {
        // 无需反馈中断处理
    }

    override fun onUnbind(intent: Intent?): Boolean {
        clearInstance(this)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        clearInstance(this)
        super.onDestroy()
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private suspend fun takeScreenshotBitmap(): AccessibilityCaptureResult {
        return suspendCancellableCoroutine { continuation ->
            try {
                takeScreenshot(
                    Display.DEFAULT_DISPLAY,
                    mainExecutor,
                    object : TakeScreenshotCallback {
                        override fun onSuccess(screenshot: ScreenshotResult) {
                            val hardwareBuffer = screenshot.hardwareBuffer
                            val softwareBitmap = try {
                                val wrapped = Bitmap.wrapHardwareBuffer(
                                    hardwareBuffer,
                                    screenshot.colorSpace
                                )
                                try {
                                    wrapped?.copy(Bitmap.Config.ARGB_8888, false)
                                } finally {
                                    if (wrapped != null && !wrapped.isRecycled) {
                                        wrapped.recycle()
                                    }
                                }
                            } catch (e: Exception) {
                                if (continuation.isActive) {
                                    continuation.resume(
                                        AccessibilityCaptureResult.Failed(
                                            errorCode = -1,
                                            message = e.message ?: "截屏图像转换失败"
                                        )
                                    )
                                }
                                return
                            } finally {
                                runCatching { hardwareBuffer.close() }
                            }

                            if (!continuation.isActive) {
                                if (softwareBitmap != null && !softwareBitmap.isRecycled) {
                                    softwareBitmap.recycle()
                                }
                                return
                            }
                            if (softwareBitmap == null) {
                                continuation.resume(
                                    AccessibilityCaptureResult.Failed(
                                        errorCode = -2,
                                        message = "无法生成截屏图像"
                                    )
                                )
                            } else {
                                continuation.resume(AccessibilityCaptureResult.Success(softwareBitmap))
                            }
                        }

                        override fun onFailure(errorCode: Int) {
                            if (!continuation.isActive) return
                            if (errorCode == ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT) {
                                continuation.resume(AccessibilityCaptureResult.RateLimited)
                            } else {
                                continuation.resume(
                                    AccessibilityCaptureResult.Failed(
                                        errorCode = errorCode,
                                        message = "无障碍截屏失败 (code=$errorCode)"
                                    )
                                )
                            }
                        }
                    }
                )
            } catch (e: Exception) {
                if (continuation.isActive) {
                    continuation.resume(
                        AccessibilityCaptureResult.Failed(
                            errorCode = -3,
                            message = e.message ?: "调用无障碍截屏异常"
                        )
                    )
                }
            }
        }
    }

    companion object {
        @Volatile
        private var instanceRef: WeakReference<MudingAccessibilityService>? = null

        private val _isRunningFlow = MutableStateFlow(false)
        val isRunningFlow: StateFlow<Boolean> = _isRunningFlow.asStateFlow()

        val isRunning: Boolean
            get() = _isRunningFlow.value && instanceRef?.get() != null

        private fun clearInstance(service: MudingAccessibilityService) {
            if (instanceRef?.get() === service) {
                instanceRef = null
            }
            _isRunningFlow.value = instanceRef?.get() != null
        }

        suspend fun captureScreen(): AccessibilityCaptureResult {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                return AccessibilityCaptureResult.Unavailable
            }
            val service = instanceRef?.get() ?: return AccessibilityCaptureResult.Unavailable
            return service.takeScreenshotBitmap()
        }
    }
}
