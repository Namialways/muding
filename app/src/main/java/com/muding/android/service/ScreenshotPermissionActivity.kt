package com.muding.android.service

import android.app.Activity
import android.content.Context
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts

class ScreenshotPermissionActivity : ComponentActivity() {

    private val mediaProjectionManager by lazy {
        getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
    }
    private var resultDelivered = false

    private val screenCaptureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        resultDelivered = true
        val route = ScreenshotPermissionResultRouting.from(
            resultCode = result.resultCode,
            hasResultData = result.data != null
        )
        // 趁 Activity 仍处于合法前台时先同步交付给同进程 FloatingBallService，
        // 避免先 moveTaskToBack/finish 退入后台导致 Android 12+ 拦截 startService / startForeground。
        val deliveredInProcess = FloatingBallService.dispatchPermissionResult(
            resultCode = route.resultCode,
            resultData = if (route.includeResultData) result.data else null,
            captureAfterPermission = route.captureAfterPermission
        )
        if (!deliveredInProcess) {
            val serviceIntent = ScreenshotPermissionResultIntentFactory.create(
                resultCode = result.resultCode,
                resultData = result.data
            ).setClass(this, FloatingBallService::class.java)
            runCatching {
                applicationContext.startService(serviceIntent)
            }
        }
        moveTaskToBack(true)
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            screenCaptureLauncher.launch(mediaProjectionManager.createScreenCaptureIntent())
        } catch (_: Exception) {
            resultDelivered = true
            FloatingBallService.dispatchPermissionResult(
                resultCode = Activity.RESULT_CANCELED,
                resultData = null,
                captureAfterPermission = false
            )
            finish()
        }
    }

    override fun onDestroy() {
        if (!resultDelivered && !isChangingConfigurations) {
            FloatingBallService.dispatchPermissionResult(
                resultCode = Activity.RESULT_CANCELED,
                resultData = null,
                captureAfterPermission = false
            )
        }
        super.onDestroy()
    }
}
