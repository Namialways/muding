package com.muding.android.presentation.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.muding.android.domain.usecase.AccessibilityScreenshotStatus
import com.muding.android.domain.usecase.PinHistoryRecord
import com.muding.android.domain.usecase.PinHistorySourceType
import com.muding.android.service.ShizukuStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun RecordsScreen(
    modifier: Modifier = Modifier,
    permissionGranted: Boolean,
    notificationPermissionGranted: Boolean,
    floatingBallRunning: Boolean,
    accessibilityScreenshotSupported: Boolean = false,
    accessibilityScreenshotStatus: AccessibilityScreenshotStatus = AccessibilityScreenshotStatus.DISABLED,
    shizukuStatus: ShizukuStatus = ShizukuStatus.NOT_RUNNING,
    projectMediaAppOpsAllowed: Boolean = false,
    accessibilityPromptDismissed: Boolean = false,
    showFirstRunGuide: Boolean,
    searchQuery: String,
    snapshot: MainScreenSnapshot,
    recordsLoading: Boolean,
    onRequestPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onSetFloatingBallEnabled: (Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit = {},
    onOpenAppDetailsSettings: () -> Unit = {},
    onDismissAccessibilityPrompt: () -> Unit = {},
    onDismissFirstRunGuide: () -> Unit,
    onDeleteHistory: (PinHistoryRecord) -> Unit,
    onToggleFavoriteHistory: (PinHistoryRecord) -> Unit = {},
    onRestoreHistory: (PinHistoryRecord) -> Unit,
    onEditHistory: (PinHistoryRecord) -> Unit,
    onSaveHistoryToGallery: (PinHistoryRecord) -> Unit,
    onShareHistory: (PinHistoryRecord) -> Unit,
    onOpenDetail: (PinHistoryRecord) -> Unit,
    selectionMode: Boolean = false,
    selectedRecordIds: Set<String> = emptySet(),
    onEnterSelectionMode: (PinHistoryRecord) -> Unit = {},
    onToggleSelectRecord: (PinHistoryRecord) -> Unit = {},
    onVisibleRecordIdsChanged: (List<String>) -> Unit = {},
    onRequestBatchDelete: () -> Unit = {}
) {
    var selectedFilter by rememberSaveable { mutableStateOf(RecordsFilter.ALL) }
    var selectedSort by rememberSaveable { mutableStateOf(RecordsSortOrder.NEWEST) }

    val recordsState by produceState(
        initialValue = buildRecordsComputedState(
            records = snapshot.pinHistoryRecords,
            selectedFilter = selectedFilter,
            selectedSort = selectedSort,
            searchQuery = searchQuery
        ),
        snapshot.pinHistoryRecords,
        selectedFilter,
        selectedSort,
        searchQuery
    ) {
        value = withContext(Dispatchers.Default) {
            buildRecordsComputedState(
                records = snapshot.pinHistoryRecords,
                selectedFilter = selectedFilter,
                selectedSort = selectedSort,
                searchQuery = searchQuery
            )
        }
    }

    val tokens = rememberMainUiTokens()
    val haptic = LocalHapticFeedback.current
    val useDateGrouping = selectedSort == RecordsSortOrder.NEWEST || selectedSort == RecordsSortOrder.OLDEST
    LaunchedEffect(recordsState.filteredRecords) {
        onVisibleRecordIdsChanged(recordsState.filteredRecords.map { it.id })
    }
    val dateSections = remember(recordsState.filteredRecords, useDateGrouping) {
        if (useDateGrouping) {
            groupRecordsByDate(recordsState.filteredRecords).map { section ->
                section.bucket to section.items.chunked(2)
            }
        } else {
            emptyList()
        }
    }
    val flatRows = remember(recordsState.filteredRecords, useDateGrouping) {
        if (!useDateGrouping) {
            recordsState.filteredRecords.chunked(2)
        } else {
            emptyList()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = tokens.spacing.pageGutter),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 4.dp, bottom = if (selectionMode) 92.dp else 24.dp)
        ) {
            if (!selectionMode) {
                item(key = "floating_ball_strip") {
                    FloatingBallStatusStrip(
                        permissionGranted = permissionGranted,
                        notificationPermissionGranted = notificationPermissionGranted,
                        floatingBallRunning = floatingBallRunning,
                        accessibilityScreenshotSupported = accessibilityScreenshotSupported,
                        accessibilityScreenshotStatus = accessibilityScreenshotStatus,
                        shizukuStatus = shizukuStatus,
                        projectMediaAppOpsAllowed = projectMediaAppOpsAllowed,
                        accessibilityPromptDismissed = accessibilityPromptDismissed,
                        onRequestPermission = onRequestPermission,
                        onRequestNotificationPermission = onRequestNotificationPermission,
                        onSetFloatingBallEnabled = onSetFloatingBallEnabled,
                        onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                        onOpenAppDetailsSettings = onOpenAppDetailsSettings,
                        onDismissAccessibilityPrompt = onDismissAccessibilityPrompt
                    )
                }

                if (showFirstRunGuide) {
                    item(key = "onboarding_banner") {
                        CompactOnboardingBanner(onDismiss = onDismissFirstRunGuide)
                    }
                }
            }

            item(key = "filter_sort_bar") {
                CompactFilterAndSortBar(
                    selectedFilter = selectedFilter,
                    selectedSort = selectedSort,
                    onSelectFilter = { selectedFilter = it },
                    onSelectSort = { selectedSort = it }
                )
            }

            if (recordsLoading && snapshot.pinHistoryRecords.isEmpty()) {
                item(key = "loading_indicator") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(strokeWidth = 2.5.dp)
                    }
                }
            } else if (snapshot.pinHistoryRecords.isEmpty()) {
                item(key = "empty_all") {
                    MinimalEmptyState(
                        title = "还没有贴图记录",
                        description = "点一下悬浮球截图贴图，历史会自动出现在这里"
                    )
                }
            } else if (recordsState.filteredRecords.isEmpty()) {
                item(key = "empty_filtered") {
                    MinimalEmptyState(
                        title = "没有匹配的记录",
                        description = "换个关键词，或切换上方分类看看"
                    )
                }
            } else if (useDateGrouping) {
                dateSections.forEach { (bucket, rows) ->
                    item(
                        key = "header_${bucket.name}",
                        contentType = "date_header"
                    ) {
                        Text(
                            text = bucket.label,
                            modifier = Modifier.padding(top = 4.dp, start = 2.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.palette.body
                        )
                    }
                    items(
                        items = rows,
                        key = { row -> "row_${bucket.name}_${row.joinToString("_") { it.id }}" },
                        contentType = { "record_row" }
                    ) { pair ->
                        RecordGridRow(
                            pair = pair,
                            dateBucket = bucket,
                            selectionMode = selectionMode,
                            selectedRecordIds = selectedRecordIds,
                            onOpenDetail = onOpenDetail,
                            onEnterSelectionMode = { record ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onEnterSelectionMode(record)
                            },
                            onToggleSelect = onToggleSelectRecord,
                            onToggleFavorite = onToggleFavoriteHistory,
                            onRestore = onRestoreHistory,
                            onEdit = onEditHistory,
                            onSaveToGallery = onSaveHistoryToGallery,
                            onShare = onShareHistory,
                            onDelete = onDeleteHistory
                        )
                    }
                }
            } else {
                items(
                    items = flatRows,
                    key = { row -> "flat_${row.joinToString("_") { it.id }}" },
                    contentType = { "record_row" }
                ) { pair ->
                    RecordGridRow(
                        pair = pair,
                        dateBucket = null,
                        selectionMode = selectionMode,
                        selectedRecordIds = selectedRecordIds,
                        onOpenDetail = onOpenDetail,
                        onEnterSelectionMode = { record ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onEnterSelectionMode(record)
                        },
                        onToggleSelect = onToggleSelectRecord,
                        onToggleFavorite = onToggleFavoriteHistory,
                        onRestore = onRestoreHistory,
                        onEdit = onEditHistory,
                        onSaveToGallery = onSaveHistoryToGallery,
                        onShare = onShareHistory,
                        onDelete = onDeleteHistory
                    )
                }
            }
        }

        if (selectionMode) {
            BatchDeleteFloatingBar(
                selectedCount = selectedRecordIds.size,
                onDelete = onRequestBatchDelete,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = tokens.spacing.pageGutter, vertical = 16.dp)
            )
        }
    }
}

@Composable
private fun BatchDeleteFloatingBar(
    selectedCount: Int,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = rememberMainUiTokens()
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(999.dp),
        color = tokens.palette.surfaceStrong,
        border = BorderStroke(1.dp, tokens.palette.outline),
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (selectedCount > 0) "已选 $selectedCount 张贴图" else "点击卡片选择要删除的贴图",
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.palette.title
            )
            Button(
                onClick = onDelete,
                enabled = selectedCount > 0,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (selectedCount > 0) "删除 ($selectedCount)" else "删除",
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

internal fun toggleRecordSelection(selectedIds: Set<String>, targetId: String): Set<String> {
    return if (targetId in selectedIds) {
        selectedIds - targetId
    } else {
        selectedIds + targetId
    }
}

@Composable
private fun CompactFilterAndSortBar(
    selectedFilter: RecordsFilter,
    selectedSort: RecordsSortOrder,
    onSelectFilter: (RecordsFilter) -> Unit,
    onSelectSort: (RecordsSortOrder) -> Unit
) {
    val tokens = rememberMainUiTokens()
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RecordsFilter.entries.forEach { filter ->
                val selected = filter == selectedFilter
                Surface(
                    modifier = Modifier.clickable { onSelectFilter(filter) },
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) tokens.palette.accent else tokens.palette.surfaceStrong,
                    border = if (selected) null else BorderStroke(1.dp, tokens.palette.outline)
                ) {
                    Text(
                        text = filter.title,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) Color.White else tokens.palette.body
                    )
                }
            }
        }

        Box {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { sortMenuExpanded = true }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = selectedSort.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.palette.accent
                )
                Icon(
                    imageVector = Icons.Default.SwapVert,
                    contentDescription = "切换排序",
                    tint = tokens.palette.accent,
                    modifier = Modifier.size(16.dp)
                )
            }
            DropdownMenu(
                expanded = sortMenuExpanded,
                onDismissRequest = { sortMenuExpanded = false }
            ) {
                RecordsSortOrder.entries.forEach { order ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = order.title,
                                color = if (order == selectedSort) {
                                    tokens.palette.accent
                                } else {
                                    tokens.palette.title
                                }
                            )
                        },
                        onClick = {
                            sortMenuExpanded = false
                            onSelectSort(order)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun RecordGridRow(
    pair: List<PinHistoryListItemUiModel>,
    dateBucket: RecordDateBucket?,
    selectionMode: Boolean,
    selectedRecordIds: Set<String>,
    onOpenDetail: (PinHistoryRecord) -> Unit,
    onEnterSelectionMode: (PinHistoryRecord) -> Unit,
    onToggleSelect: (PinHistoryRecord) -> Unit,
    onToggleFavorite: (PinHistoryRecord) -> Unit,
    onRestore: (PinHistoryRecord) -> Unit,
    onEdit: (PinHistoryRecord) -> Unit,
    onSaveToGallery: (PinHistoryRecord) -> Unit,
    onShare: (PinHistoryRecord) -> Unit,
    onDelete: (PinHistoryRecord) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        pair.forEach { item ->
            val bucket = dateBucket ?: resolveRecordDateBucket(item.rawRecord.createdAt)
            PinRecordGridCard(
                modifier = Modifier.weight(1f),
                item = item,
                compactTimeLabel = formatCompactRecordTime(item.rawRecord.createdAt, bucket),
                selectionMode = selectionMode,
                selected = item.id in selectedRecordIds,
                onOpenDetail = { onOpenDetail(item.rawRecord) },
                onEnterSelectionMode = { onEnterSelectionMode(item.rawRecord) },
                onToggleSelect = { onToggleSelect(item.rawRecord) },
                onToggleFavorite = { onToggleFavorite(item.rawRecord) },
                onRestore = { onRestore(item.rawRecord) },
                onEdit = { onEdit(item.rawRecord) },
                onSaveToGallery = { onSaveToGallery(item.rawRecord) },
                onShare = { onShare(item.rawRecord) },
                onDelete = { onDelete(item.rawRecord) }
            )
        }
        if (pair.size == 1) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PinRecordGridCard(
    modifier: Modifier = Modifier,
    item: PinHistoryListItemUiModel,
    compactTimeLabel: String,
    selectionMode: Boolean,
    selected: Boolean,
    onOpenDetail: () -> Unit,
    onEnterSelectionMode: () -> Unit,
    onToggleSelect: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRestore: () -> Unit,
    onEdit: () -> Unit,
    onSaveToGallery: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val tokens = rememberMainUiTokens()

    val badgeLabel = when {
        item.editable -> "已标注"
        item.rawRecord.sourceType == PinHistorySourceType.OCR_TEXT ||
            item.rawRecord.sourceType == PinHistorySourceType.CLIPBOARD_TEXT -> "文字"
        else -> null
    }

    Box(modifier = modifier) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .combinedClickable(
                    onClick = {
                        if (selectionMode) {
                            onToggleSelect()
                        } else {
                            onOpenDetail()
                        }
                    },
                    onLongClick = {
                        if (selectionMode) {
                            onToggleSelect()
                        } else {
                            onEnterSelectionMode()
                        }
                    }
                ),
            shape = RoundedCornerShape(16.dp),
            color = tokens.palette.surfaceStrong,
            border = if (selectionMode && selected) {
                BorderStroke(2.dp, tokens.palette.accent)
            } else {
                BorderStroke(1.dp, tokens.palette.outline)
            }
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(142.dp)
                        .background(tokens.palette.surfaceMuted),
                    contentAlignment = Alignment.Center
                ) {
                    if (item.imageUri.isBlank()) {
                        Icon(
                            imageVector = Icons.Default.BrokenImage,
                            contentDescription = null,
                            tint = tokens.palette.body
                        )
                    } else {
                        val thumbnailRequest = remember(item.imageUri) {
                            ImageRequest.Builder(context)
                                .data(item.imageUri)
                                .size(480, 480)
                                .precision(Precision.INEXACT)
                                .crossfade(false)
                                .build()
                        }
                        AsyncImage(
                            model = thumbnailRequest,
                            contentDescription = item.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            error = rememberVectorPainter(Icons.Default.BrokenImage),
                            fallback = rememberVectorPainter(Icons.Default.BrokenImage)
                        )
                    }

                    badgeLabel?.let { label ->
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp),
                            shape = RoundedCornerShape(999.dp),
                            color = tokens.palette.surfaceStrong.copy(alpha = 0.88f)
                        ) {
                            Text(
                                text = label,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.palette.title
                            )
                        }
                    }

                    if (selectionMode) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    if (selected) tokens.palette.accent.copy(alpha = 0.16f) else Color.Transparent
                                )
                        )
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .size(24.dp),
                            shape = CircleShape,
                            color = if (selected) {
                                tokens.palette.accent
                            } else {
                                Color.Black.copy(alpha = 0.32f)
                            },
                            border = BorderStroke(1.5.dp, Color.White)
                        ) {
                            if (selected) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "已选中",
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                item.previewText?.let { preview ->
                    Text(
                        text = preview,
                        modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 8.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.palette.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = compactTimeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.palette.body,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!selectionMode) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val favoriteGold = Color(0xFFE6A23C)
                            Surface(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onToggleFavorite),
                                shape = CircleShape,
                                color = if (item.favorite) {
                                    favoriteGold.copy(alpha = 0.16f)
                                } else {
                                    tokens.palette.surfaceMuted
                                }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (item.favorite) {
                                            Icons.Default.Star
                                        } else {
                                            Icons.Default.StarBorder
                                        },
                                        contentDescription = if (item.favorite) "取消收藏" else "收藏贴图",
                                        tint = if (item.favorite) favoriteGold else tokens.palette.body,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onRestore),
                                shape = CircleShape,
                                color = tokens.palette.surfaceAccent
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.PushPin,
                                        contentDescription = "恢复贴图",
                                        tint = tokens.palette.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MinimalEmptyState(
    title: String,
    description: String
) {
    val tokens = rememberMainUiTokens()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            modifier = Modifier.size(48.dp),
            shape = RoundedCornerShape(16.dp),
            color = tokens.palette.surfaceMuted
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.PushPin,
                    contentDescription = null,
                    tint = tokens.palette.body,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = tokens.palette.title
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = tokens.palette.body,
            textAlign = TextAlign.Center
        )
    }
}
