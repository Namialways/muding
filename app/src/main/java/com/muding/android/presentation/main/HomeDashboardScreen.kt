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

@Composable
fun FloatingBallStatusStrip(
    permissionGranted: Boolean,
    notificationPermissionGranted: Boolean,
    floatingBallRunning: Boolean,
    accessibilityScreenshotSupported: Boolean = false,
    accessibilityScreenshotEnabled: Boolean = false,
    onRequestPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onSetFloatingBallEnabled: (Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit = {},
    onOpenAppDetailsSettings: () -> Unit = {},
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

        if (permissionGranted && accessibilityScreenshotSupported && !accessibilityScreenshotEnabled) {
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
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = tokens.palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "开启无障碍可免每次录屏授权，点悬浮球即截",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.palette.body
                    )
                    TextButton(onClick = { showAccessibilityGuide = true }) {
                        Text("去开启")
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
            enabled = accessibilityScreenshotEnabled,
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
    enabled: Boolean,
    onDismiss: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppDetailsSettings: () -> Unit
) {
    val tokens = rememberMainUiTokens()
    val needsRestrictedHint = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (enabled) "免授权极速截屏已开启" else "开启免授权极速截屏",
                style = MaterialTheme.typography.titleLarge,
                color = tokens.palette.title
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (enabled) {
                        "当前已通过系统无障碍服务截屏，点击悬浮球不再弹出录屏授权框，顶部也不再显示「屏幕共享中」。"
                    } else {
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
                        if (!enabled && needsRestrictedHint) {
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
                Text(if (enabled) "前往管理" else "前往无障碍设置")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!enabled && needsRestrictedHint) {
                    TextButton(onClick = onOpenAppDetailsSettings) {
                        Text("应用详情")
                    }
                }
                OutlinedButton(onClick = onDismiss) {
                    Text("关闭")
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
