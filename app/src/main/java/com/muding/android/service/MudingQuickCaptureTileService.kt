package com.muding.android.service

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.muding.android.MainActivity
import com.muding.android.presentation.bridge.QuickTileCaptureBridgeActivity

/**
 * 下拉控制中心快捷磁贴：点一下自动收起通知栏并触发幕钉截屏（支持无悬浮球模式）。
 */
class MudingQuickCaptureTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTileState()
    }

    override fun onClick() {
        super.onClick()
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "请先在幕钉中开启悬浮窗权限", Toast.LENGTH_SHORT).show()
            val mainIntent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            launchAndCollapse(mainIntent, REQUEST_CODE_OPEN_MAIN)
            return
        }

        val bridgeIntent = Intent(this, QuickTileCaptureBridgeActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION
            )
            putExtra(
                FloatingBallService.EXTRA_CAPTURE_DELAY_MS,
                QuickTileCaptureBridgeActivity.DEFAULT_COLLAPSE_DELAY_MS
            )
        }
        launchAndCollapse(bridgeIntent, REQUEST_CODE_QUICK_CAPTURE)
    }

    private fun refreshTileState() {
        val tile = qsTile ?: return
        tile.state = Tile.STATE_INACTIVE
        tile.subtitle = when {
            ShizukuScreenshotController.isReady() -> "Shizuku 截屏"
            MudingAccessibilityService.isRunning -> "免授权截屏"
            else -> "截屏贴图"
        }
        tile.updateTile()
    }

    private fun launchAndCollapse(intent: Intent, requestCode: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    companion object {
        private const val REQUEST_CODE_OPEN_MAIN = 2001
        private const val REQUEST_CODE_QUICK_CAPTURE = 2002
    }
}
