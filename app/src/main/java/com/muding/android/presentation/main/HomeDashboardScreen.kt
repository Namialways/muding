package com.muding.android.presentation.main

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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun FloatingBallStatusStrip(
    permissionGranted: Boolean,
    notificationPermissionGranted: Boolean,
    floatingBallRunning: Boolean,
    onRequestPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onSetFloatingBallEnabled: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = rememberMainUiTokens()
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
                text = "手势：长按悬浮球开菜单 · 长按贴图编辑 · 双击贴图关闭",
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
