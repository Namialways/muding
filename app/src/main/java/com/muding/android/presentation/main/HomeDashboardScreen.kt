package com.muding.android.presentation.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowOutward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RadioButtonUnchecked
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
import androidx.compose.ui.unit.dp

@Composable
fun HomeDashboardScreen(
    modifier: Modifier = Modifier,
    permissionGranted: Boolean,
    notificationPermissionGranted: Boolean,
    floatingBallRunning: Boolean,
    showFirstRunGuide: Boolean,
    onOpenGalleryPin: () -> Unit,
    onOpenGalleryOcr: () -> Unit,
    onOpenClipboardTextPin: () -> Unit,
    onRequestPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onSetFloatingBallEnabled: (Boolean) -> Unit,
    onDismissFirstRunGuide: () -> Unit
) {
    val tokens = rememberMainUiTokens()
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = tokens.spacing.pageGutter),
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.sectionGap),
        contentPadding = PaddingValues(vertical = 20.dp)
    ) {
        item {
            FloatingBallControlCard(
                permissionGranted = permissionGranted,
                notificationPermissionGranted = notificationPermissionGranted,
                floatingBallRunning = floatingBallRunning,
                onRequestPermission = onRequestPermission,
                onRequestNotificationPermission = onRequestNotificationPermission,
                onSetFloatingBallEnabled = onSetFloatingBallEnabled
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "快捷工具",
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.palette.title
                )
                WideHomeActionCard(
                    icon = Icons.Default.PhotoLibrary,
                    title = "相册贴图",
                    description = "从相册选一张图片，直接贴到屏幕",
                    onClick = onOpenGalleryPin
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HomeActionTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.DocumentScanner,
                        title = "相册 OCR",
                        description = "识别图片里的文字",
                        onClick = onOpenGalleryOcr
                    )
                    HomeActionTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.ContentPaste,
                        title = "剪贴板贴图",
                        description = "文字直接生成贴图",
                        onClick = onOpenClipboardTextPin
                    )
                }
            }
        }

        if (showFirstRunGuide) {
            item {
                InlineOnboardingGuideCard(onDismiss = onDismissFirstRunGuide)
            }
        }
    }
}

@Composable
private fun FloatingBallControlCard(
    permissionGranted: Boolean,
    notificationPermissionGranted: Boolean,
    floatingBallRunning: Boolean,
    onRequestPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onSetFloatingBallEnabled: (Boolean) -> Unit
) {
    val tokens = rememberMainUiTokens()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = tokens.palette.surfaceAccent,
        border = BorderStroke(1.dp, tokens.palette.outline)
    ) {
        Column(
            modifier = Modifier.padding(tokens.spacing.contentPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier.size(48.dp),
                    shape = MaterialTheme.shapes.large,
                    color = tokens.palette.surface
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = when {
                                !permissionGranted -> Icons.Default.Settings
                                floatingBallRunning -> Icons.Default.Check
                                else -> Icons.Default.RadioButtonUnchecked
                            },
                            contentDescription = null,
                            tint = if (permissionGranted && floatingBallRunning) {
                                tokens.palette.accent
                            } else {
                                tokens.palette.body
                            }
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = when {
                            !permissionGranted -> "还差一步开启悬浮窗"
                            floatingBallRunning -> "悬浮球运行中"
                            else -> "悬浮球已暂停"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.palette.title
                    )
                    Text(
                        text = when {
                            !permissionGranted -> "授权后即可在任意应用内截图和贴图"
                            floatingBallRunning -> "点一下截图 · 长按展开更多功能"
                            else -> "打开右侧开关，随时在屏幕上恢复悬浮球"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.palette.body
                    )
                }
                if (permissionGranted) {
                    Switch(
                        checked = floatingBallRunning,
                        onCheckedChange = onSetFloatingBallEnabled
                    )
                }
            }

            if (!permissionGranted) {
                Button(
                    onClick = onRequestPermission,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("立即授权悬浮窗")
                }
            } else if (!notificationPermissionGranted) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(tokens.corners.card),
                    color = tokens.palette.surface,
                    border = BorderStroke(1.dp, tokens.palette.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = null,
                            tint = tokens.palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "建议开启通知权限，避免截图服务在后台被中断",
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
}

@Composable
private fun WideHomeActionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    val tokens = rememberMainUiTokens()
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(tokens.corners.tile),
        color = tokens.palette.surfaceStrong,
        border = BorderStroke(1.dp, tokens.palette.outline),
        tonalElevation = tokens.elevations.lifted
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(tokens.spacing.contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(14.dp),
                color = tokens.palette.surfaceAccent
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tokens.palette.accent
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.palette.title
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.palette.body
                )
            }
            Icon(
                imageVector = Icons.Default.ArrowOutward,
                contentDescription = null,
                tint = tokens.palette.body
            )
        }
    }
}

@Composable
private fun InlineOnboardingGuideCard(
    onDismiss: () -> Unit
) {
    val tokens = rememberMainUiTokens()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.corners.group),
        color = tokens.palette.surfaceStrong,
        border = BorderStroke(1.dp, tokens.palette.outline)
    ) {
        Column(
            modifier = Modifier.padding(tokens.spacing.contentPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "3 个手势快速上手",
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.palette.title
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "收起提示",
                        tint = tokens.palette.body
                    )
                }
            }
            GuideActionRow(
                icon = Icons.Default.Settings,
                title = "长按悬浮球",
                description = "打开截图翻译、一键隐/显贴图、管理等菜单"
            )
            GuideActionRow(
                icon = Icons.Default.PushPin,
                title = "长按贴图",
                description = "进入编辑页做标注或二次处理"
            )
            GuideActionRow(
                icon = Icons.Default.Close,
                title = "双击贴图",
                description = "快速关闭当前贴图（可在记录中随时恢复）"
            )
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.End)
            ) {
                Text("知道了")
            }
        }
    }
}

@Composable
private fun GuideActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String
) {
    val tokens = rememberMainUiTokens()
    Surface(
        shape = MaterialTheme.shapes.large,
        color = tokens.palette.surfaceMuted
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(32.dp),
                shape = MaterialTheme.shapes.medium,
                color = tokens.palette.surfaceAccent
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tokens.palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = tokens.palette.title
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.palette.body
                )
            }
        }
    }
}
