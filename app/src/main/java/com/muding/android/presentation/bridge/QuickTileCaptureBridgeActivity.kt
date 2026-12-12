package com.muding.android.presentation.bridge

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import com.muding.android.service.FloatingBallService

/**
 * 极简透明中转页：配合 TileService.startActivityAndCollapse 让系统平滑收起下拉控制中心，
 * 随后通知 FloatingBallService 延迟触发截屏并立刻退出自身。
 */
class QuickTileCaptureBridgeActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val delayMs = intent.getLongExtra(
            FloatingBallService.EXTRA_CAPTURE_DELAY_MS,
            DEFAULT_COLLAPSE_DELAY_MS
        )
        startService(
            Intent(this, FloatingBallService::class.java).apply {
                action = FloatingBallService.ACTION_TRIGGER_QUICK_TILE_CAPTURE
                putExtra(FloatingBallService.EXTRA_CAPTURE_DELAY_MS, delayMs)
            }
        )
        finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    companion object {
        const val DEFAULT_COLLAPSE_DELAY_MS = 360L
    }
}
