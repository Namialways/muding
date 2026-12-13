package com.muding.android.feature.pin.runtime

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muding.android.presentation.main.rememberMainUiTokens
import kotlin.math.roundToInt

@Composable
fun PinManagerContent(
    refreshToken: Int,
    overlays: List<PinOverlaySnapshot>,
    hasRecentClosedPin: Boolean = false,
    onShowAll: () -> Unit,
    onHideAll: () -> Unit,
    onCloseAll: () -> Unit,
    onRestoreLastClosed: () -> Unit = {},
    onCloseManager: () -> Unit,
    onToggleVisible: (String) -> Unit,
    onToggleLocked: (String) -> Unit = {},
    onOpacityChange: (String, Float) -> Unit = { _, _ -> },
    onSaveOne: (String) -> Unit,
    onCloseOne: (String) -> Unit,
    onFocusOne: (String) -> Unit
) {
    val tokens = rememberMainUiTokens()
    val hasAnyVisible = overlays.any { it.visible }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.34f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onCloseManager
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {}
                ),
            shape = RoundedCornerShape(24.dp),
            color = tokens.palette.pageBackground,
            border = BorderStroke(1.dp, tokens.palette.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 顶部柔和握把指示条
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(tokens.palette.outline)
                    )
                }

                // 标题与全局操作行
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "贴图管理",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.palette.title
                        )
                        if (overlays.isNotEmpty()) {
                            Surface(
                                shape = CircleShape,
                                color = tokens.palette.surfaceAccent
                            ) {
                                Text(
                                    text = "${overlays.size}",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tokens.palette.accent
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (overlays.isNotEmpty()) {
                            ManagerHeaderPill(
                                label = if (hasAnyVisible) "全部隐藏" else "全部显示",
                                onClick = { if (hasAnyVisible) onHideAll() else onShowAll() }
                            )
                            ManagerHeaderPill(
                                label = "全关",
                                danger = true,
                                onClick = onCloseAll
                            )
                        }
                        Surface(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onCloseManager),
                            shape = CircleShape,
                            color = tokens.palette.surfaceMuted
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "关闭管理面板",
                                    tint = tokens.palette.body,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                if (overlays.isEmpty()) {
                    ManagerEmptyState(
                        hasRecentClosedPin = hasRecentClosedPin,
                        onRestoreLastClosed = onRestoreLastClosed
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(items = overlays, key = { overlay -> overlay.id }) { overlay ->
                            @Suppress("UNUSED_VARIABLE")
                            val token = refreshToken
                            PinManagerItemCard(
                                overlay = overlay,
                                onFocus = { onFocusOne(overlay.id) },
                                onToggleLocked = { onToggleLocked(overlay.id) },
                                onToggleVisible = { onToggleVisible(overlay.id) },
                                onSave = { onSaveOne(overlay.id) },
                                onClose = { onCloseOne(overlay.id) },
                                onOpacityChange = { onOpacityChange(overlay.id, it) }
                            )
                        }
                    }

                    if (hasRecentClosedPin) {
                        OutlinedButton(
                            onClick = onRestoreLastClosed,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(999.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("恢复上次关闭的贴图")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ManagerHeaderPill(
    label: String,
    onClick: () -> Unit,
    danger: Boolean = false
) {
    val tokens = rememberMainUiTokens()
    val container = if (danger) {
        MaterialTheme.colorScheme.error.copy(alpha = 0.10f)
    } else {
        tokens.palette.surfaceStrong
    }
    val content = if (danger) {
        MaterialTheme.colorScheme.error
    } else {
        tokens.palette.title
    }
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = container,
        border = if (danger) null else BorderStroke(1.dp, tokens.palette.outline)
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium,
            color = content
        )
    }
}

@Composable
private fun ManagerEmptyState(
    hasRecentClosedPin: Boolean,
    onRestoreLastClosed: () -> Unit
) {
    val tokens = rememberMainUiTokens()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = tokens.palette.surfaceStrong,
        border = BorderStroke(1.dp, tokens.palette.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(14.dp),
                color = tokens.palette.surfaceMuted
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.PushPin,
                        contentDescription = null,
                        tint = tokens.palette.body,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = "屏幕上暂无贴图",
                style = MaterialTheme.typography.titleSmall,
                color = tokens.palette.title
            )
            Text(
                text = "截图或从相册贴图后，可在这里统一调节显示、锁定与透明度",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.palette.body,
                textAlign = TextAlign.Center
            )
            if (hasRecentClosedPin) {
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onRestoreLastClosed,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("恢复上次关闭的贴图")
                }
            }
        }
    }
}

@Composable
private fun PinManagerItemCard(
    overlay: PinOverlaySnapshot,
    onFocus: () -> Unit,
    onToggleLocked: () -> Unit,
    onToggleVisible: () -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
    onOpacityChange: (Float) -> Unit
) {
    val tokens = rememberMainUiTokens()
    val statusLabel = when {
        !overlay.visible -> "已隐藏"
        overlay.locked -> "已锁定"
        else -> "显示中"
    }
    val statusBg = when {
        !overlay.visible -> tokens.palette.surfaceMuted
        overlay.locked -> tokens.palette.surfaceAccent
        else -> Color(0xFF4E7A5B).copy(alpha = 0.14f)
    }
    val statusFg = when {
        !overlay.visible -> tokens.palette.body
        overlay.locked -> tokens.palette.accent
        else -> Color(0xFF3E6B4B)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = tokens.palette.surfaceStrong,
        border = BorderStroke(1.dp, tokens.palette.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 缩略图 + 标题区：整块点击即置顶
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onFocus)
                        .padding(end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(tokens.palette.surfaceMuted),
                        contentAlignment = Alignment.Center
                    ) {
                        val thumbnailBitmap = remember(overlay.bitmap) {
                            overlay.bitmap.asImageBitmap()
                        }
                        Image(
                            bitmap = thumbnailBitmap,
                            contentDescription = overlay.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(if (overlay.visible) 1f else 0.42f)
                        )
                        if (!overlay.visible) {
                            Icon(
                                imageVector = Icons.Default.VisibilityOff,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        } else if (overlay.locked) {
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(3.dp)
                                    .size(18.dp),
                                shape = CircleShape,
                                color = tokens.palette.accent
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = overlay.title,
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.palette.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = statusBg
                            ) {
                                Text(
                                    text = statusLabel,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusFg
                                )
                            }
                            Text(
                                text = "点此置顶",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.palette.body.copy(alpha = 0.72f)
                            )
                        }
                    }
                }

                // 4 个宽松防误触图标按钮
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ManagerCardActionIcon(
                        icon = if (overlay.locked) Icons.Default.Lock else Icons.Default.LockOpen,
                        contentDescription = if (overlay.locked) "解锁贴图" else "锁定防误触",
                        active = overlay.locked,
                        onClick = onToggleLocked
                    )
                    ManagerCardActionIcon(
                        icon = if (overlay.visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (overlay.visible) "隐藏贴图" else "显示贴图",
                        active = !overlay.visible,
                        onClick = onToggleVisible
                    )
                    ManagerCardActionIcon(
                        icon = Icons.Default.Download,
                        contentDescription = "保存到相册",
                        onClick = onSave
                    )
                    ManagerCardActionIcon(
                        icon = Icons.Default.Close,
                        contentDescription = "关闭贴图",
                        danger = true,
                        onClick = onClose
                    )
                }
            }

            HorizontalDivider(color = tokens.palette.outline.copy(alpha = 0.45f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "透明度",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.palette.body
                )
                Slider(
                    value = overlay.opacity,
                    onValueChange = onOpacityChange,
                    valueRange = PinOverlayRuntimeState.MIN_OPACITY..PinOverlayRuntimeState.MAX_OPACITY,
                    modifier = Modifier
                        .weight(1f)
                        .height(24.dp)
                )
                Text(
                    text = "${(overlay.opacity * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.palette.title,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(34.dp)
                )
            }
        }
    }
}

@Composable
private fun ManagerCardActionIcon(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    active: Boolean = false,
    danger: Boolean = false
) {
    val tokens = rememberMainUiTokens()
    val containerColor = when {
        danger -> MaterialTheme.colorScheme.error.copy(alpha = 0.10f)
        active -> tokens.palette.surfaceAccent
        else -> tokens.palette.surfaceMuted
    }
    val tintColor = when {
        danger -> MaterialTheme.colorScheme.error
        active -> tokens.palette.accent
        else -> tokens.palette.title
    }
    Surface(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = containerColor
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tintColor,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
