package com.muding.android.presentation.main

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.muding.android.domain.usecase.PinHistoryRecord
import com.muding.android.domain.usecase.PinHistorySourceType

@Composable
fun RecordDetailScreen(
    modifier: Modifier = Modifier,
    record: PinHistoryRecord,
    recognizingText: Boolean = false,
    onRestore: () -> Unit,
    onEdit: () -> Unit,
    onRecognizeText: () -> Unit = {},
    onSaveToGallery: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val tokens = rememberMainUiTokens()
    val context = LocalContext.current
    val hasAnnotations = !record.annotationSessionId.isNullOrBlank()
    val textContent = record.textPreview?.trim()?.takeIf { it.isNotBlank() }
    val showDistinctFileName = shouldShowDistinctDisplayName(record, textContent)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = tokens.spacing.pageGutter),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp)
    ) {
        // 1. 完整无裁切的图片展示舞台
        item {
            DetailImageStage(
                imageUri = record.imageUri,
                hasAnnotations = hasAnnotations
            )
        }

        // 2. 紧凑操作区：主按钮「恢复贴图」+ 统一四格轻动作条（编辑 / 保存 / 分享 / 删除）
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onRestore,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PushPin,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("恢复贴图", fontWeight = FontWeight.SemiBold)
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = tokens.palette.surfaceStrong,
                    border = BorderStroke(1.dp, tokens.palette.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DetailQuickActionItem(
                            icon = Icons.Default.Edit,
                            label = if (hasAnnotations) "改标注" else "标注",
                            onClick = onEdit,
                            modifier = Modifier.weight(1f)
                        )
                        DetailQuickActionItem(
                            icon = Icons.Default.TextFields,
                            label = if (recognizingText) "识别中" else "识字",
                            onClick = onRecognizeText,
                            enabled = !recognizingText,
                            loading = recognizingText,
                            modifier = Modifier.weight(1f)
                        )
                        DetailQuickActionItem(
                            icon = Icons.Default.Download,
                            label = "保存",
                            onClick = onSaveToGallery,
                            modifier = Modifier.weight(1f)
                        )
                        DetailQuickActionItem(
                            icon = Icons.Default.Share,
                            label = "分享",
                            onClick = onShare,
                            modifier = Modifier.weight(1f)
                        )
                        DetailQuickActionItem(
                            icon = Icons.Default.Delete,
                            label = "删除",
                            tint = MaterialTheme.colorScheme.error,
                            onClick = onDelete,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 3. 文字内容卡片（支持一键复制 + 长按自由划选复制）
        textContent?.let { content ->
            item {
                DetailTextContentCard(
                    text = content,
                    onCopy = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("muding_pin_text", content))
                        Toast.makeText(context, "已复制文字", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }

        // 4. 精简元信息卡片（去重、不展示「无标注」废信息）
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = tokens.palette.surfaceStrong,
                border = BorderStroke(1.dp, tokens.palette.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (showDistinctFileName) {
                        Text(
                            text = record.displayName.orEmpty(),
                            style = MaterialTheme.typography.titleSmall,
                            color = tokens.palette.title,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        HorizontalDivider(color = tokens.palette.outline.copy(alpha = 0.45f))
                    }
                    InlineValueRow(label = "来源", value = historySourceLabel(record.sourceType))
                    InlineValueRow(label = "时间", value = formatTimestamp(record.createdAt))
                    record.widthPx?.let { width ->
                        val height = record.heightPx ?: return@let
                        InlineValueRow(label = "尺寸", value = "$width × $height")
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailImageStage(
    imageUri: String,
    hasAnnotations: Boolean
) {
    val context = LocalContext.current
    val tokens = rememberMainUiTokens()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = tokens.palette.surfaceMuted.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, tokens.palette.outline)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 160.dp, max = 320.dp)
                .padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            if (imageUri.isBlank()) {
                Icon(
                    imageVector = Icons.Default.BrokenImage,
                    contentDescription = null,
                    tint = tokens.palette.body,
                    modifier = Modifier.size(36.dp)
                )
            } else {
                val request = remember(imageUri) {
                    ImageRequest.Builder(context)
                        .data(imageUri)
                        .crossfade(false)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 296.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Fit,
                    error = rememberVectorPainter(Icons.Default.BrokenImage),
                    fallback = rememberVectorPainter(Icons.Default.BrokenImage)
                )
            }

            if (hasAnnotations) {
                Surface(
                    modifier = Modifier.align(Alignment.TopStart),
                    shape = RoundedCornerShape(999.dp),
                    color = tokens.palette.surfaceStrong.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, tokens.palette.outline.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "已标注",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.palette.accent,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailQuickActionItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    enabled: Boolean = true,
    loading: Boolean = false
) {
    val tokens = rememberMainUiTokens()
    val resolvedTint = (tint ?: tokens.palette.title).copy(alpha = if (enabled) 1f else 0.5f)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = tokens.palette.accent
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = resolvedTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = resolvedTint,
            maxLines = 1
        )
    }
}

@Composable
private fun DetailTextContentCard(
    text: String,
    onCopy: () -> Unit
) {
    val tokens = rememberMainUiTokens()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = tokens.palette.surfaceStrong,
        border = BorderStroke(1.dp, tokens.palette.outline)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "文字内容",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = tokens.palette.body
                )
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onCopy),
                    shape = RoundedCornerShape(999.dp),
                    color = tokens.palette.surfaceAccent
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "复制文字",
                            tint = tokens.palette.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "复制",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.palette.accent
                        )
                    }
                }
            }
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 14.dp),
                color = tokens.palette.outline.copy(alpha = 0.45f)
            )
            SelectionContainer {
                Text(
                    text = text,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = tokens.palette.title
                )
            }
        }
    }
}

private fun shouldShowDistinctDisplayName(
    record: PinHistoryRecord,
    textContent: String?
): Boolean {
    val name = record.displayName?.trim().orEmpty()
    if (name.isBlank()) return false
    // 文字贴图的默认标题往往是「剪贴板: xxx」或「OCR: xxx」，与上方文字内容重复，直接隐藏
    if (textContent != null && (
            record.sourceType == PinHistorySourceType.CLIPBOARD_TEXT ||
                record.sourceType == PinHistorySourceType.OCR_TEXT
            )
    ) {
        return false
    }
    // 默认通用标题（如「截图贴图」）与「来源」行重复，不单独展示
    if (name == "截图贴图" || name == historySourceLabel(record.sourceType)) {
        return false
    }
    return true
}
