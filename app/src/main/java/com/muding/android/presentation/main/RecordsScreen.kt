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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.muding.android.domain.usecase.PinHistoryRecord
import com.muding.android.domain.usecase.PinHistorySourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun RecordsScreen(
    modifier: Modifier = Modifier,
    permissionGranted: Boolean,
    notificationPermissionGranted: Boolean,
    floatingBallRunning: Boolean,
    showFirstRunGuide: Boolean,
    searchQuery: String,
    snapshot: MainScreenSnapshot,
    recordsLoading: Boolean,
    onRequestPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onSetFloatingBallEnabled: (Boolean) -> Unit,
    onDismissFirstRunGuide: () -> Unit,
    onDeleteHistory: (PinHistoryRecord) -> Unit,
    onRestoreHistory: (PinHistoryRecord) -> Unit,
    onEditHistory: (PinHistoryRecord) -> Unit,
    onSaveHistoryToGallery: (PinHistoryRecord) -> Unit,
    onShareHistory: (PinHistoryRecord) -> Unit,
    onOpenDetail: (PinHistoryRecord) -> Unit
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
    val useDateGrouping = selectedSort == RecordsSortOrder.NEWEST || selectedSort == RecordsSortOrder.OLDEST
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

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = tokens.spacing.pageGutter),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp)
    ) {
        item(key = "floating_ball_strip") {
            FloatingBallStatusStrip(
                permissionGranted = permissionGranted,
                notificationPermissionGranted = notificationPermissionGranted,
                floatingBallRunning = floatingBallRunning,
                onRequestPermission = onRequestPermission,
                onRequestNotificationPermission = onRequestNotificationPermission,
                onSetFloatingBallEnabled = onSetFloatingBallEnabled
            )
        }

        if (showFirstRunGuide) {
            item(key = "onboarding_banner") {
                CompactOnboardingBanner(onDismiss = onDismissFirstRunGuide)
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
                        onOpenDetail = onOpenDetail,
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
                    onOpenDetail = onOpenDetail,
                    onRestore = onRestoreHistory,
                    onEdit = onEditHistory,
                    onSaveToGallery = onSaveHistoryToGallery,
                    onShare = onShareHistory,
                    onDelete = onDeleteHistory
                )
            }
        }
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
    onOpenDetail: (PinHistoryRecord) -> Unit,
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
                onOpenDetail = { onOpenDetail(item.rawRecord) },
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
    onOpenDetail: () -> Unit,
    onRestore: () -> Unit,
    onEdit: () -> Unit,
    onSaveToGallery: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val tokens = rememberMainUiTokens()
    var menuExpanded by remember { mutableStateOf(false) }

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
                    onClick = onOpenDetail,
                    onLongClick = { menuExpanded = true }
                ),
            shape = RoundedCornerShape(16.dp),
            color = tokens.palette.surfaceStrong,
            border = BorderStroke(1.dp, tokens.palette.outline)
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

        if (menuExpanded) {
            DropdownMenu(
                expanded = true,
                onDismissRequest = { menuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("恢复贴图") },
                    leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onRestore()
                    }
                )
                DropdownMenuItem(
                    text = { Text("保存到相册") },
                    leadingIcon = { Icon(Icons.Default.Download, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onSaveToGallery()
                    }
                )
                DropdownMenuItem(
                    text = { Text("分享图片") },
                    leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onShare()
                    }
                )
                DropdownMenuItem(
                    text = { Text(if (item.editable) "修改标注" else "标注编辑") },
                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onEdit()
                    }
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "删除记录",
                            color = MaterialTheme.colorScheme.error
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onDelete()
                    }
                )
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
