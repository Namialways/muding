package com.muding.android.domain.usecase

import android.Manifest
import android.app.Activity
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.text.TextUtils
import androidx.core.content.ContextCompat
import com.muding.android.service.MudingAccessibilityService

enum class AccessibilityScreenshotStatus {
    RUNNING,
    KILLED_BY_SYSTEM,
    DISABLED
}

/**
 * 权限处理工具类
 */
class PermissionHandler(private val context: Context) {

    /**
     * 检查是否有悬浮窗权限
     */
    fun hasOverlayPermission(): Boolean {
        return Settings.canDrawOverlays(context)
    }

    /**
     * 检查是否有通知权限（Android 13 及以上需要动态申请）
     */
    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    /**
     * 检测自身是否已通过 App Ops 获得 PROJECT_MEDIA（投影媒体）永久放行
     */
    fun hasProjectMediaAppOpsAllowed(): Boolean {
        return runCatching {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
                ?: return false
            appOps.unsafeCheckOpNoThrow(
                "android:project_media",
                Process.myUid(),
                context.packageName
            ) == AppOpsManager.MODE_ALLOWED
        }.getOrDefault(false)
    }

    /**
     * 当前系统是否支持 Android 11+ 无障碍截屏 API
     */
    fun supportsAccessibilityScreenshot(): Boolean = true

    /**
     * 获取无障碍免授权截屏服务的真实状态，精准区分「真实运行中」与「已被系统杀掉掉线」
     */
    fun getAccessibilityScreenshotStatus(): AccessibilityScreenshotStatus {
        if (MudingAccessibilityService.isRunning) {
            return AccessibilityScreenshotStatus.RUNNING
        }
        return if (isAccessibilityServiceConfiguredInSettings()) {
            AccessibilityScreenshotStatus.KILLED_BY_SYSTEM
        } else {
            AccessibilityScreenshotStatus.DISABLED
        }
    }

    /**
     * 检查无障碍免授权截屏服务是否真实在线
     */
    fun isAccessibilityScreenshotEnabled(): Boolean {
        return getAccessibilityScreenshotStatus() == AccessibilityScreenshotStatus.RUNNING
    }

    private fun isAccessibilityServiceConfiguredInSettings(): Boolean {
        val expectedComponent = ComponentName(context, MudingAccessibilityService::class.java)
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabledServices)
        while (splitter.hasNext()) {
            val flattened = splitter.next()
            val component = ComponentName.unflattenFromString(flattened)
            if (component != null && component == expectedComponent) {
                return true
            }
        }
        return false
    }

    /**
     * 请求悬浮窗权限
     */
    fun requestOverlayPermission(activity: Activity) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )
        activity.startActivityForResult(intent, REQUEST_CODE_OVERLAY_PERMISSION)
    }

    /**
     * 打开应用通知设置页（用于用户拒绝通知权限后的兜底跳转）
     */
    fun openNotificationSettings(activity: Activity) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        activity.startActivity(intent)
    }

    /**
     * 打开系统无障碍设置页
     */
    fun openAccessibilitySettings(activity: Activity) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        activity.startActivity(intent)
    }

    /**
     * 打开幕钉应用详情页（Android 13+ 侧载安装可在右上角点「允许受限设置」）
     */
    fun openAppDetailsSettings(activity: Activity) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        )
        activity.startActivity(intent)
    }

    companion object {
        const val REQUEST_CODE_OVERLAY_PERMISSION = 1001
    }
}
