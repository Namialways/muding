package com.muding.android.presentation.main

import android.os.Build
import com.muding.android.domain.usecase.DiagnosticEventLogger
import com.muding.android.feature.update.AppUpdateResult
import com.muding.android.feature.update.GitHubReleaseAsset

data class PermissionSupportUiState(
    val overlayPermissionGranted: Boolean,
    val notificationPermissionGranted: Boolean,
    val overlayStatusLabel: String,
    val notificationStatusLabel: String,
    val screenshotStatusLabel: String,
    val summary: String,
    val showOverlayPermissionAction: Boolean,
    val showNotificationPermissionAction: Boolean
) {
    companion object {
        fun from(
            overlayPermissionGranted: Boolean,
            notificationPermissionGranted: Boolean = true
        ): PermissionSupportUiState {
            return PermissionSupportUiState(
                overlayPermissionGranted = overlayPermissionGranted,
                notificationPermissionGranted = notificationPermissionGranted,
                overlayStatusLabel = if (overlayPermissionGranted) "已授权" else "需要授权",
                notificationStatusLabel = if (notificationPermissionGranted) "已授权" else "建议开启",
                screenshotStatusLabel = "截图时授权",
                summary = when {
                    !overlayPermissionGranted -> "悬浮窗权限未开启，悬浮球无法显示。"
                    !notificationPermissionGranted -> "悬浮窗已就绪，建议开启通知权限以避免后台截图服务被中断。"
                    else -> "悬浮窗与通知权限正常，截图授权会在首次截图时弹出。"
                },
                showOverlayPermissionAction = !overlayPermissionGranted,
                showNotificationPermissionAction = !notificationPermissionGranted
            )
        }
    }
}

data class UpdateCheckUiState(
    val message: String,
    val checking: Boolean = false,
    val latestVersionName: String? = null,
    val releaseUrl: String? = null,
    val apkAsset: GitHubReleaseAsset? = null,
    val releaseNotes: String? = null
) {
    val openReleasePageUrl: String?
        get() = releaseUrl
            ?.trim()
            ?.takeIf { it.startsWith("https://") || it.startsWith("http://") }

    val canOpenReleasePage: Boolean
        get() = !openReleasePageUrl.isNullOrBlank()

    val canDownloadApk: Boolean
        get() = apkAsset != null

    val apkSizeLabel: String?
        get() = apkAsset
            ?.sizeBytes
            ?.takeIf { it > 0L }
            ?.let(::formatFileSize)

    companion object {
        fun idle(currentVersionName: String): UpdateCheckUiState {
            return UpdateCheckUiState(message = "当前版本 $currentVersionName")
        }

        fun checking(): UpdateCheckUiState {
            return UpdateCheckUiState(message = "正在检查更新...", checking = true)
        }

        fun fromResult(result: AppUpdateResult): UpdateCheckUiState {
            return when (result) {
                is AppUpdateResult.Available -> UpdateCheckUiState(
                    message = "发现新版本 ${result.latestVersionName}",
                    latestVersionName = result.latestVersionName,
                    releaseUrl = result.releaseUrl,
                    apkAsset = result.apkAsset,
                    releaseNotes = result.releaseNotes
                )

                is AppUpdateResult.UpToDate -> UpdateCheckUiState(
                    message = "已是最新版本 ${result.currentVersionName}"
                )

                is AppUpdateResult.Failed -> UpdateCheckUiState(
                    message = result.message.ifBlank { "检查更新失败" }
                )
            }
        }
    }
}

data class UpdateDownloadUiState(
    val assetName: String,
    val bytesDownloaded: Long,
    val totalBytes: Long
) {
    val progress: Float?
        get() = if (totalBytes > 0L) {
            (bytesDownloaded / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            null
        }

    val progressLabel: String
        get() = if (totalBytes > 0L) {
            "${formatFileSize(bytesDownloaded)} / ${formatFileSize(totalBytes)}"
        } else {
            formatFileSize(bytesDownloaded)
        }
}

internal const val AUTO_UPDATE_CHECK_COOLDOWN_MS = 6 * 60 * 60 * 1000L

internal fun shouldRunAutoUpdateCheck(
    lastCheckAtMs: Long,
    nowMs: Long,
    cooldownMs: Long = AUTO_UPDATE_CHECK_COOLDOWN_MS
): Boolean {
    if (lastCheckAtMs <= 0L) return true
    if (nowMs < lastCheckAtMs) return true
    return (nowMs - lastCheckAtMs) >= cooldownMs
}

internal fun shouldRecordAutoUpdateCheck(result: AppUpdateResult): Boolean {
    return result is AppUpdateResult.Available || result is AppUpdateResult.UpToDate
}

internal fun shouldShowStartupUpdateDialog(
    result: AppUpdateResult,
    ignoredVersionTag: String?
): Boolean {
    if (result !is AppUpdateResult.Available) return false
    val latestNormalized = normalizeVersionTag(result.latestVersionName)
    val ignoredNormalized = ignoredVersionTag?.let(::normalizeVersionTag)
    return latestNormalized != ignoredNormalized
}

internal fun formatReleaseNotesForDialog(rawNotes: String?): String {
    val cleaned = rawNotes
        ?.replace("\r\n", "\n")
        ?.lines()
        ?.map { line ->
            line.trim()
                .replace(Regex("^#{1,6}\\s+"), "")
                .replace("**", "")
        }
        ?.filter { it.isNotEmpty() }
        ?.joinToString("\n")
        ?.trim()
        .orEmpty()
    if (cleaned.isEmpty()) {
        return "包含最新功能优化与问题修复，建议更新体验。"
    }
    return if (cleaned.length > 600) {
        cleaned.take(600).trimEnd() + "\n..."
    } else {
        cleaned
    }
}

private fun normalizeVersionTag(tag: String): String {
    return tag.trim().removePrefix("v").removePrefix("V").lowercase()
}

fun buildDiagnosticLogContent(
    appVersionName: String,
    permissionState: PermissionSupportUiState,
    updateState: UpdateCheckUiState,
    snapshot: MainScreenSnapshot,
    floatingBallRunning: Boolean? = null,
    floatingBallRuntimeSummary: String? = null,
    recentEvents: List<String> = DiagnosticEventLogger.snapshotLines()
): String {
    return buildString {
        appendLine("Muding Diagnostic Log")
        appendLine("Version: $appVersionName")
        appendLine("Device: ${Build.MANUFACTURER.orEmpty()} ${Build.BRAND.orEmpty()} ${Build.MODEL.orEmpty()}".trim())
        appendLine("Android SDK: ${Build.VERSION.SDK_INT} (${Build.VERSION.RELEASE.orEmpty()})")
        appendLine("ROM Display: ${Build.DISPLAY.orEmpty()}")
        appendLine("Overlay permission: ${permissionState.overlayStatusLabel}")
        appendLine("Notification permission: ${permissionState.notificationStatusLabel}")
        appendLine("Screenshot permission: ${permissionState.screenshotStatusLabel}")
        floatingBallRunning?.let {
            appendLine("Floating ball running: $it")
        }
        if (!floatingBallRuntimeSummary.isNullOrBlank()) {
            appendLine("Floating ball runtime: $floatingBallRuntimeSummary")
        }
        appendLine("Update state: ${updateState.message}")
        appendLine("Session files: ${snapshot.sessionFileCount}")
        appendLine("Recent closed pins: ${snapshot.recentClosedPinCount}")
        appendLine("Pin history records: ${snapshot.pinHistoryRecords.size}")
        appendLine("Image cache: ${formatFileSize(snapshot.runtimeStorage.imageCacheBytes)}")
        appendLine("Work records: ${formatFileSize(snapshot.runtimeStorage.recordBytes)}")
        appendLine("Total storage: ${formatFileSize(snapshot.runtimeStorage.totalBytes)}")
        appendLine()
        appendLine("--- Runtime Events (${recentEvents.size}) ---")
        if (recentEvents.isEmpty()) {
            appendLine("(no events recorded yet)")
        } else {
            recentEvents.forEach { appendLine(it) }
        }
    }
}
