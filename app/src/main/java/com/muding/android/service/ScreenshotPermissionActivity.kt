package com.muding.android.service

import android.app.Activity
import android.content.Context
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.muding.android.domain.usecase.DiagnosticEventLogger

class ScreenshotPermissionActivity : ComponentActivity() {

    private val mediaProjectionManager by lazy {
        getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
    }
    private var resultDelivered = false

    private val screenCaptureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        resultDelivered = true
        val hasData = result.data != null
        DiagnosticEventLogger.record(
            TAG,
            "onActivityResult: resultCode=${result.resultCode}, hasData=$hasData"
        )
        val route = ScreenshotPermissionResultRouting.from(
            resultCode = result.resultCode,
            hasResultData = hasData
        )
        // 趁 Activity 仍处于合法前台时先同步交付给同进程 FloatingBallService，
        // 避免先 finish 退入后台导致 Android 12+ 拦截 startService / startForeground。
        val deliveredInProcess = FloatingBallService.dispatchPermissionResult(
            resultCode = route.resultCode,
            resultData = if (route.includeResultData) result.data else null,
            captureAfterPermission = route.captureAfterPermission
        )
        if (!deliveredInProcess) {
            DiagnosticEventLogger.record(TAG, "in-process dispatch unavailable, fallback to startService")
            val serviceIntent = ScreenshotPermissionResultIntentFactory.create(
                resultCode = result.resultCode,
                resultData = result.data
            ).setClass(this, FloatingBallService::class.java)
            runCatching {
                applicationContext.startService(serviceIntent)
            }.onFailure { error ->
                DiagnosticEventLogger.record(TAG, "fallback startService failed: ${error.message}")
            }
        }
        closePermissionTask()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val launchToken = intent?.getLongExtra(EXTRA_LAUNCH_TOKEN, 0L) ?: 0L
        FloatingBallService.notifyPermissionActivityCreated(launchToken)
        DiagnosticEventLogger.record(TAG, "onCreate(token=$launchToken, taskId=$taskId)")
        try {
            screenCaptureLauncher.launch(mediaProjectionManager.createScreenCaptureIntent())
        } catch (e: Exception) {
            resultDelivered = true
            DiagnosticEventLogger.record(
                TAG,
                "createScreenCaptureIntent launch failed: ${e.javaClass.simpleName}: ${e.message}"
            )
            FloatingBallService.dispatchPermissionResult(
                resultCode = Activity.RESULT_CANCELED,
                resultData = null,
                captureAfterPermission = false
            )
            closePermissionTask()
        }
    }

    override fun onDestroy() {
        if (!resultDelivered && !isChangingConfigurations) {
            DiagnosticEventLogger.record(TAG, "onDestroy without resultDelivered -> dispatching CANCELED")
            FloatingBallService.dispatchPermissionResult(
                resultCode = Activity.RESULT_CANCELED,
                resultData = null,
                captureAfterPermission = false
            )
        }
        super.onDestroy()
    }

    private fun closePermissionTask() {
        // 本 Activity 声明了独立 android:taskAffinity=""，只销毁自身所在的临时空任务栈，
        // 绝不调用 moveTaskToBack(true) 以免把主应用任务栈踢入后台受限态。
        runCatching {
            finishAndRemoveTask()
        }.onFailure {
            finish()
        }
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    companion object {
        private const val TAG = "PermissionActivity"
        const val EXTRA_LAUNCH_TOKEN = "extra_launch_token"
    }
}
