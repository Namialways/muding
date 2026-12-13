package com.muding.android.presentation.main

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muding.android.domain.usecase.AccessibilityScreenshotStatus
import com.muding.android.service.ShizukuStatus

@Composable
fun FloatingBallStatusStrip(
    permissionGranted: Boolean,
    notificationPermissionGranted: Boolean,
    floatingBallRunning: Boolean,
    accessibilityScreenshotSupported: Boolean = false,
    accessibilityScreenshotStatus: AccessibilityScreenshotStatus = AccessibilityScreenshotStatus.DISABLED,
    shizukuStatus: ShizukuStatus = ShizukuStatus.NOT_RUNNING,
    projectMediaAppOpsAllowed: Boolean = false,
    accessibilityPromptDismissed: Boolean = false,
    onRequestPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onSetFloatingBallEnabled: (Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit = {},
    onOpenAppDetailsSettings: () -> Unit = {},
    onDismissAccessibilityPrompt: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tokens = rememberMainUiTokens()
    var showAccessibilityGuide by remember { mutableStateOf(false) }
    val containerColor = if (permissionGranted && floatingBallRunning) {
        tokens.palette.surfaceAccent
    } else {
        tokens.palette.surfaceStrong
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(tokens.corners.group),
            color = containerColor,
            border = BorderStroke(1.dp, tokens.palette.outline)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier.size(36.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = tokens.palette.surface
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (!permissionGranted) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = null,
                                tint = tokens.palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(
                                        color = if (floatingBallRunning) {
                                            Color(0xFF4E7A5B)
                                        } else {
                                            tokens.palette.body.copy(alpha = 0.45f)
                                        },
                                        shape = CircleShape
                                    )
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = when {
                            !permissionGranted -> "开启悬浮窗权限"
                            floatingBallRunning -> "悬浮球运行中"
                            else -> "悬浮球已暂停"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = tokens.palette.title
                    )
                    Text(
                        text = when {
                            !permissionGranted -> "授权后即可在任意界面截图贴图"
                            floatingBallRunning -> "点一下截图 · 长按展开更多"
                            else -> "开启右侧开关随时唤醒"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.palette.body
                    )
                }

                if (!permissionGranted) {
                    Button(
                        onClick = onRequestPermission,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text("去授权", style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    Switch(
                        checked = floatingBallRunning,
                        onCheckedChange = onSetFloatingBallEnabled
                    )
                }
            }
        }

        val showAccessibilityPrompt = permissionGranted &&
            accessibilityScreenshotSupported &&
            !accessibilityPromptDismissed &&
            !projectMediaAppOpsAllowed &&
            shizukuStatus != ShizukuStatus.GRANTED &&
            accessibilityScreenshotStatus != AccessibilityScreenshotStatus.RUNNING
        if (showAccessibilityPrompt) {
            val isKilled = accessibilityScreenshotStatus == AccessibilityScreenshotStatus.KILLED_BY_SYSTEM
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(tokens.corners.card),
                color = tokens.palette.surfaceMuted,
                border = BorderStroke(1.dp, tokens.palette.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = tokens.palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isKilled) {
                            "无障碍服务已被系统回收，重新开启可免录屏授权"
                        } else {
                            "开启无障碍可免每次录屏授权，点悬浮球即截"
                        },
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.palette.body
                    )
                    TextButton(
                        onClick = { showAccessibilityGuide = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(if (isKilled) "去重开" else "去开启")
                    }
                    IconButton(
                        onClick = onDismissAccessibilityPrompt,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "不再提示",
                            tint = tokens.palette.body,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        if (permissionGranted && !notificationPermissionGranted) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(tokens.corners.card),
                color = tokens.palette.surfaceMuted,
                border = BorderStroke(1.dp, tokens.palette.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Notifications,
                        contentDescription = null,
                        tint = tokens.palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "建议开启通知权限，防后台截图服务中断",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.palette.body
                    )
                    TextButton(onClick = onRequestNotificationPermission) {
                        Text("开启")
                    }
                }
            }
        }
    }

    if (showAccessibilityGuide) {
        AccessibilityScreenshotGuideDialog(
            status = accessibilityScreenshotStatus,
            onDismiss = { showAccessibilityGuide = false },
            onOpenAccessibilitySettings = {
                showAccessibilityGuide = false
                onOpenAccessibilitySettings()
            },
            onOpenAppDetailsSettings = {
                showAccessibilityGuide = false
                onOpenAppDetailsSettings()
            }
        )
    }
}

@Composable
internal fun AccessibilityScreenshotGuideDialog(
    status: AccessibilityScreenshotStatus,
    onDismiss: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppDetailsSettings: () -> Unit
) {
    val tokens = rememberMainUiTokens()
    val isRunning = status == AccessibilityScreenshotStatus.RUNNING
    val isKilled = status == AccessibilityScreenshotStatus.KILLED_BY_SYSTEM
    val needsRestrictedHint = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = when (status) {
                    AccessibilityScreenshotStatus.RUNNING -> "免授权极速截屏已开启"
                    AccessibilityScreenshotStatus.KILLED_BY_SYSTEM -> "无障碍服务已被系统回收"
                    AccessibilityScreenshotStatus.DISABLED -> "开启免授权极速截屏"
                },
                style = MaterialTheme.typography.titleLarge,
                color = tokens.palette.title
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = when (status) {
                        AccessibilityScreenshotStatus.RUNNING ->
                            "当前已通过系统无障碍服务截屏，点击悬浮球不再弹出录屏授权框，顶部也不再显示「屏幕共享中」。"
                        AccessibilityScreenshotStatus.KILLED_BY_SYSTEM ->
                            "系统设置中虽已勾选无障碍，但后台清理后进程被系统回收导致服务掉线。请前往无障碍重新关闭再打开一次。"
                        AccessibilityScreenshotStatus.DISABLED ->
                            "开启「幕钉免授权截屏」无障碍服务后，点击悬浮球可直接截屏，不再频繁弹出录屏授权，也不会在状态栏显示「屏幕共享中」。"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.palette.title
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = tokens.palette.surfaceMuted
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "隐私说明：仅使用系统截屏能力，不读取屏幕文字、密码或任何操作事件。",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.palette.body
                        )
                        Text(
                            text = "防掉线建议（小米 / 澎湃 OS 等）：在「应用详情」中开启「自启动」、省电策略设为「无限制」，并在多任务界面给幕钉卡片加锁。",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = tokens.palette.title
                        )
                        if (!isRunning && !isKilled && needsRestrictedHint) {
                            Text(
                                text = "Android 13+ 若提示「受限设置」无法勾选：先点下方「应用详情」→ 右上角菜单点「允许受限设置」，再前往无障碍开启。",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = tokens.palette.accent
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onOpenAccessibilitySettings) {
                Text(
                    when (status) {
                        AccessibilityScreenshotStatus.RUNNING -> "前往管理"
                        AccessibilityScreenshotStatus.KILLED_BY_SYSTEM -> "前往重新开启"
                        AccessibilityScreenshotStatus.DISABLED -> "前往无障碍设置"
                    }
                )
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onOpenAppDetailsSettings) {
                    Text("应用详情")
                }
                OutlinedButton(onClick = onDismiss) {
                    Text("关闭")
                }
            }
        }
    )
}

@Composable
internal fun ShizukuScreenshotGuideDialog(
    status: ShizukuStatus,
    onDismiss: () -> Unit,
    onRequestPermission: () -> Unit
) {
    val tokens = rememberMainUiTokens()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = when (status) {
                    ShizukuStatus.GRANTED -> "Shizuku 极速截屏已就绪"
                    ShizukuStatus.NEED_PERMISSION -> "授权 Shizuku 截屏"
                    ShizukuStatus.NOT_RUNNING -> "Shizuku 未运行"
                },
                style = MaterialTheme.typography.titleLarge,
                color = tokens.palette.title
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = when (status) {
                        ShizukuStatus.GRANTED ->
                            "当前已优先使用 Shizuku 静默截屏：无需无障碍、无录屏授权弹窗、无顶部「屏幕共享中」提示，且清理后台不会掉线。"
                        ShizukuStatus.NEED_PERMISSION ->
                            "检测到 Shizuku 正在运行。授予权限后，幕钉将优先通过 Shizuku 截屏，清理后台不掉线，也无需开启无障碍。"
                        ShizukuStatus.NOT_RUNNING ->
                            "未检测到运行中的 Shizuku 服务。若你希望在不开启无障碍的前提下实现免授权、清理后台不掉线的截屏，请先安装并启动 Shizuku 后返回此处授权。"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.palette.title
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = tokens.palette.surfaceMuted
                ) {
                    Text(
                        text = "提示：手机重启后需要在 Shizuku 中重新激活一次；若未启动 Shizuku，幕钉会自动回落到无障碍或系统录屏。",
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.palette.body
                    )
                }
            }
        },
        confirmButton = {
            if (status == ShizukuStatus.NEED_PERMISSION) {
                Button(onClick = onRequestPermission) {
                    Text("立即授权")
                }
            } else {
                Button(onClick = onDismiss) {
                    Text("知道了")
                }
            }
        },
        dismissButton = {
            if (status == ShizukuStatus.NEED_PERMISSION) {
                OutlinedButton(onClick = onDismiss) {
                    Text("取消")
                }
            }
        }
    )
}

@Composable
fun CompactOnboardingBanner(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = rememberMainUiTokens()
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.corners.card),
        color = tokens.palette.surfaceStrong,
        border = BorderStroke(1.dp, tokens.palette.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "手势：长按悬浮球开菜单 · 长按贴图编辑 · 双击关闭贴图\n提示：长按历史卡片可批量删除 · 点星标收藏可防自动清理与误删",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.palette.body
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "收起提示",
                    tint = tokens.palette.body,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
