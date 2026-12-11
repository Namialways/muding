package com.muding.android.presentation.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muding.android.domain.usecase.CaptureResultAction
import com.muding.android.domain.usecase.FloatingBallAppearanceMode
import com.muding.android.domain.usecase.FloatingBallClickAction
import com.muding.android.domain.usecase.FloatingBallTheme
import com.muding.android.domain.usecase.PinScaleMode
import com.muding.android.feature.update.GitHubReleaseAsset
import com.muding.android.presentation.theme.floatingBallThemeColors
import com.muding.android.presentation.translation.TranslationSettingsPage
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    selectedSection: SettingsSection?,
    permissionGranted: Boolean,
    selectedAction: CaptureResultAction,
    selectedFloatingBallClickAction: FloatingBallClickAction,
    selectedScaleMode: PinScaleMode,
    defaultPinShadowEnabled: Boolean,
    defaultPinCornerRadiusDp: Float,
    floatingBallSizeDp: Int,
    floatingBallOpacity: Float,
    floatingBallTheme: FloatingBallTheme,
    floatingBallAppearanceMode: FloatingBallAppearanceMode,
    floatingBallCustomImageUri: String?,
    pinHistoryEnabled: Boolean,
    maxPinHistoryCount: Int,
    pinHistoryRetainDays: Int,
    maxSessionCount: Int,
    retainDays: Int,
    snapshot: MainScreenSnapshot,
    appVersionName: String,
    permissionSupportUiState: PermissionSupportUiState,
    updateCheckUiState: UpdateCheckUiState,
    updateDownloadUiState: UpdateDownloadUiState?,
    onOpenSection: (SettingsSection) -> Unit,
    onActionChanged: (CaptureResultAction) -> Unit,
    onFloatingBallClickActionChanged: (FloatingBallClickAction) -> Unit,
    onScaleModeChanged: (PinScaleMode) -> Unit,
    onDefaultPinShadowChanged: (Boolean) -> Unit,
    onDefaultPinCornerRadiusChanged: (Float) -> Unit,
    onFloatingBallSizeChanged: (Int) -> Unit,
    onFloatingBallOpacityChanged: (Float) -> Unit,
    onFloatingBallThemeChanged: (FloatingBallTheme) -> Unit,
    onFloatingBallUseDefaultAppearance: () -> Unit,
    onFloatingBallCustomImageModeSelected: () -> Unit,
    onChooseFloatingBallCustomImage: () -> Unit,
    onPinHistoryEnabledChanged: (Boolean) -> Unit,
    onPinHistoryRetentionChanged: (Int, Int) -> Unit,
    onProjectRecordRetentionChanged: (Int, Int) -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: (GitHubReleaseAsset) -> Unit,
    onCancelUpdateDownload: () -> Unit,
    onOpenReleasePage: (String) -> Unit,
    onOpenProjectPage: () -> Unit,
    onExportDiagnostics: () -> Unit,
    onRequestPermission: () -> Unit,
    onClearWorkRecords: () -> Unit,
    onResetApplication: () -> Unit
) {
    when (selectedSection) {
        null -> SettingsOverviewScreen(
            modifier = modifier,
            permissionGranted = permissionGranted,
            selectedAction = selectedAction,
            selectedScaleMode = selectedScaleMode,
            pinHistoryEnabled = pinHistoryEnabled,
            onOpenSection = onOpenSection
        )

        SettingsSection.CAPTURE_AND_FLOATING -> CaptureAndFloatingSettingsSection(
            modifier = modifier,
            selectedAction = selectedAction,
            selectedFloatingBallClickAction = selectedFloatingBallClickAction,
            floatingBallSizeDp = floatingBallSizeDp,
            floatingBallOpacity = floatingBallOpacity,
            floatingBallTheme = floatingBallTheme,
            floatingBallAppearanceMode = floatingBallAppearanceMode,
            floatingBallCustomImageUri = floatingBallCustomImageUri,
            onActionChanged = onActionChanged,
            onFloatingBallClickActionChanged = onFloatingBallClickActionChanged,
            onFloatingBallSizeChanged = onFloatingBallSizeChanged,
            onFloatingBallOpacityChanged = onFloatingBallOpacityChanged,
            onFloatingBallThemeChanged = onFloatingBallThemeChanged,
            onFloatingBallUseDefaultAppearance = onFloatingBallUseDefaultAppearance,
            onFloatingBallCustomImageModeSelected = onFloatingBallCustomImageModeSelected,
            onChooseFloatingBallCustomImage = onChooseFloatingBallCustomImage
        )

        SettingsSection.PIN_AND_INTERACTION -> PinAndInteractionSettingsSection(
            modifier = modifier,
            selectedScaleMode = selectedScaleMode,
            defaultPinShadowEnabled = defaultPinShadowEnabled,
            defaultPinCornerRadiusDp = defaultPinCornerRadiusDp,
            onScaleModeChanged = onScaleModeChanged,
            onDefaultPinShadowChanged = onDefaultPinShadowChanged,
            onDefaultPinCornerRadiusChanged = onDefaultPinCornerRadiusChanged
        )

        SettingsSection.OCR_AND_TRANSLATION -> OcrAndTranslationSettingsSection(
            modifier = modifier
        )

        SettingsSection.STORAGE_AND_RECORDS -> StorageAndRecordsSettingsSection(
            modifier = modifier,
            pinHistoryEnabled = pinHistoryEnabled,
            maxPinHistoryCount = maxPinHistoryCount,
            pinHistoryRetainDays = pinHistoryRetainDays,
            maxSessionCount = maxSessionCount,
            retainDays = retainDays,
            snapshot = snapshot,
            onPinHistoryEnabledChanged = onPinHistoryEnabledChanged,
            onPinHistoryRetentionChanged = onPinHistoryRetentionChanged,
            onProjectRecordRetentionChanged = onProjectRecordRetentionChanged,
            onClearWorkRecords = onClearWorkRecords,
            onResetApplication = onResetApplication
        )

        SettingsSection.ABOUT -> AboutSettingsSection(
            modifier = modifier,
            appVersionName = appVersionName,
            updateCheckUiState = updateCheckUiState,
            updateDownloadUiState = updateDownloadUiState,
            onCheckForUpdates = onCheckForUpdates,
            onDownloadUpdate = onDownloadUpdate,
            onCancelUpdateDownload = onCancelUpdateDownload,
            onOpenReleasePage = onOpenReleasePage,
            onOpenProjectPage = onOpenProjectPage,
            onExportDiagnostics = onExportDiagnostics
        )
    }
}

@Composable
private fun SettingsOverviewScreen(
    modifier: Modifier = Modifier,
    permissionGranted: Boolean,
    selectedAction: CaptureResultAction,
    selectedScaleMode: PinScaleMode,
    pinHistoryEnabled: Boolean,
    onOpenSection: (SettingsSection) -> Unit
) {
    val tokens = rememberMainUiTokens()
    val entries = listOf(
        Triple(
            Icons.Default.Camera,
            SettingsSection.CAPTURE_AND_FLOATING,
            captureSettingsSummary(action = selectedAction, permissionGranted = permissionGranted)
        ),
        Triple(
            Icons.Default.Tune,
            SettingsSection.PIN_AND_INTERACTION,
            pinInteractionSettingsSummary(selectedScaleMode)
        ),
        Triple(
            Icons.Default.Translate,
            SettingsSection.OCR_AND_TRANSLATION,
            "本地与云翻译"
        ),
        Triple(
            Icons.Default.Storage,
            SettingsSection.STORAGE_AND_RECORDS,
            storageSettingsSummary(pinHistoryEnabled)
        ),
        Triple(
            Icons.Default.Info,
            SettingsSection.ABOUT,
            "版本、更新与隐私"
        )
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = tokens.spacing.pageGutter),
        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp)
    ) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(tokens.corners.group),
                color = tokens.palette.surfaceStrong,
                border = BorderStroke(1.dp, tokens.palette.outline)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    entries.forEachIndexed { index, (icon, section, summary) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenSection(section) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                modifier = Modifier.size(36.dp),
                                shape = CircleShape,
                                color = tokens.palette.surfaceAccent
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = tokens.palette.accent,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                            Text(
                                text = section.title,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyLarge,
                                color = tokens.palette.title
                            )
                            Text(
                                text = summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.palette.body,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = tokens.palette.body.copy(alpha = 0.65f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        if (index < entries.lastIndex) {
                            Divider(
                                modifier = Modifier.padding(start = 64.dp, end = 16.dp),
                                color = tokens.palette.outline.copy(alpha = 0.5f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CaptureAndFloatingSettingsSection(
    modifier: Modifier = Modifier,
    selectedAction: CaptureResultAction,
    selectedFloatingBallClickAction: FloatingBallClickAction,
    floatingBallSizeDp: Int,
    floatingBallOpacity: Float,
    floatingBallTheme: FloatingBallTheme,
    floatingBallAppearanceMode: FloatingBallAppearanceMode,
    floatingBallCustomImageUri: String?,
    onActionChanged: (CaptureResultAction) -> Unit,
    onFloatingBallClickActionChanged: (FloatingBallClickAction) -> Unit,
    onFloatingBallSizeChanged: (Int) -> Unit,
    onFloatingBallOpacityChanged: (Float) -> Unit,
    onFloatingBallThemeChanged: (FloatingBallTheme) -> Unit,
    onFloatingBallUseDefaultAppearance: () -> Unit,
    onFloatingBallCustomImageModeSelected: () -> Unit,
    onChooseFloatingBallCustomImage: () -> Unit
) {
    val tokens = rememberMainUiTokens()
    var captureActionSheetVisible by remember { mutableStateOf(false) }
    var floatingBallClickActionSheetVisible by remember { mutableStateOf(false) }
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = tokens.spacing.pageGutter),
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.sectionGap),
        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp)
    ) {
        item {
            // 合并为一张无套娃的「快捷行为」分组卡片
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(tokens.corners.group),
                color = tokens.palette.surfaceStrong,
                border = BorderStroke(1.dp, tokens.palette.outline)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsInlineActionRow(
                        title = "截图后动作",
                        value = captureActionLabel(selectedAction),
                        onClick = { captureActionSheetVisible = true }
                    )
                    Divider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = tokens.palette.outline.copy(alpha = 0.55f)
                    )
                    SettingsInlineActionRow(
                        title = "单击悬浮球",
                        subtitle = "长按打开快捷菜单",
                        value = floatingBallClickActionLabel(selectedFloatingBallClickAction),
                        onClick = { floatingBallClickActionSheetVisible = true }
                    )
                }
            }
        }

        item {
            var appearanceDraft by remember(floatingBallSizeDp, floatingBallOpacity) {
                mutableStateOf(
                    FloatingBallAppearanceDraft.fromCommitted(
                        sizeDp = floatingBallSizeDp,
                        opacity = floatingBallOpacity
                    )
                )
            }

            SettingGroup(title = "悬浮球外观") {
                // 固定高度柔和预览舞台，拖动大小滑块时下方控件不上下跳动
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = tokens.palette.surfaceMuted.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, tokens.palette.outline.copy(alpha = 0.45f))
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        FloatingBallAppearancePreview(
                            sizeDp = appearanceDraft.previewSizeDp,
                            opacity = appearanceDraft.previewOpacity,
                            theme = floatingBallTheme,
                            appearanceMode = floatingBallAppearanceMode,
                            customImageUri = floatingBallCustomImageUri
                        )
                    }
                }

                // 全宽分段切换条
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(999.dp),
                    color = tokens.palette.surfaceMuted,
                    border = BorderStroke(1.dp, tokens.palette.outline.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SettingsSegmentedTab(
                            label = "默认样式",
                            selected = floatingBallAppearanceMode == FloatingBallAppearanceMode.THEME,
                            onClick = onFloatingBallUseDefaultAppearance,
                            modifier = Modifier.weight(1f)
                        )
                        SettingsSegmentedTab(
                            label = "自定义图片",
                            selected = floatingBallAppearanceMode == FloatingBallAppearanceMode.CUSTOM_IMAGE,
                            onClick = onFloatingBallCustomImageModeSelected,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (floatingBallAppearanceMode == FloatingBallAppearanceMode.CUSTOM_IMAGE) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onChooseFloatingBallCustomImage,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("选择图片")
                        }
                        OutlinedButton(
                            onClick = onFloatingBallUseDefaultAppearance,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("恢复默认")
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FloatingBallTheme.entries.forEach { theme ->
                            FloatingBallThemeChip(
                                theme = theme,
                                selected = floatingBallTheme == theme,
                                onClick = { onFloatingBallThemeChanged(theme) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Divider(color = tokens.palette.outline.copy(alpha = 0.45f))

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "大小",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.palette.title
                        )
                        Text(
                            text = "${appearanceDraft.sizeProgress}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.palette.body
                        )
                    }
                    Slider(
                        value = appearanceDraft.sizeProgress.toFloat(),
                        onValueChange = { progress ->
                            appearanceDraft = appearanceDraft.updateSizeProgress(progress.roundToInt())
                        },
                        onValueChangeFinished = {
                            appearanceDraft.sizeCommitOrNull(floatingBallSizeDp)
                                ?.let(onFloatingBallSizeChanged)
                        },
                        valueRange = 0f..100f,
                        steps = 99
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "透明度",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.palette.title
                        )
                        Text(
                            text = "${appearanceDraft.opacityPercent}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.palette.body
                        )
                    }
                    Slider(
                        value = appearanceDraft.opacityPercent.toFloat(),
                        onValueChange = { percent ->
                            appearanceDraft = appearanceDraft.updateOpacityPercent(percent.roundToInt())
                        },
                        onValueChangeFinished = {
                            appearanceDraft.opacityCommitOrNull(floatingBallOpacity)
                                ?.let(onFloatingBallOpacityChanged)
                        },
                        valueRange = 1f..100f,
                        steps = 98
                    )
                }
            }
        }
    }

    if (captureActionSheetVisible) {
        CaptureActionBottomSheet(
            selectedAction = selectedAction,
            onDismiss = { captureActionSheetVisible = false },
            onSelect = { action ->
                onActionChanged(action)
                captureActionSheetVisible = false
            }
        )
    }

    if (floatingBallClickActionSheetVisible) {
        FloatingBallClickActionBottomSheet(
            selectedAction = selectedFloatingBallClickAction,
            onDismiss = { floatingBallClickActionSheetVisible = false },
            onSelect = { action ->
                onFloatingBallClickActionChanged(action)
                floatingBallClickActionSheetVisible = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CaptureActionBottomSheet(
    selectedAction: CaptureResultAction,
    onDismiss: () -> Unit,
    onSelect: (CaptureResultAction) -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionHeader(
                title = "截图结果",
                description = "选择完成截图选区后的默认去向。"
            )
            CaptureOptionRow(
                title = "截图后直接贴图到屏幕",
                selected = selectedAction == CaptureResultAction.PIN_DIRECTLY,
                onSelect = { onSelect(CaptureResultAction.PIN_DIRECTLY) }
            )
            CaptureOptionRow(
                title = "截图后进入编辑器",
                selected = selectedAction == CaptureResultAction.OPEN_EDITOR,
                onSelect = { onSelect(CaptureResultAction.OPEN_EDITOR) }
            )
            Spacer(modifier = Modifier.padding(bottom = 4.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FloatingBallClickActionBottomSheet(
    selectedAction: FloatingBallClickAction,
    onDismiss: () -> Unit,
    onSelect: (FloatingBallClickAction) -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionHeader(
                title = "悬浮球点击动作",
                description = "长按悬浮球仍会打开完整快捷菜单。"
            )
            FloatingBallClickAction.entries.forEach { action ->
                CaptureOptionRow(
                    title = floatingBallClickActionLabel(action),
                    selected = selectedAction == action,
                    onSelect = { onSelect(action) }
                )
            }
            Spacer(modifier = Modifier.padding(bottom = 4.dp))
        }
    }
}

@Composable
private fun PinAndInteractionSettingsSection(
    modifier: Modifier = Modifier,
    selectedScaleMode: PinScaleMode,
    defaultPinShadowEnabled: Boolean,
    defaultPinCornerRadiusDp: Float,
    onScaleModeChanged: (PinScaleMode) -> Unit,
    onDefaultPinShadowChanged: (Boolean) -> Unit,
    onDefaultPinCornerRadiusChanged: (Float) -> Unit
) {
    val tokens = rememberMainUiTokens()
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = tokens.spacing.pageGutter),
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.sectionGap),
        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp)
    ) {
        item {
            SettingGroup(title = "缩放方式") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(999.dp),
                    color = tokens.palette.surfaceMuted,
                    border = BorderStroke(1.dp, tokens.palette.outline.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SettingsSegmentedTab(
                            label = "等比缩放",
                            selected = selectedScaleMode == PinScaleMode.LOCK_ASPECT,
                            onClick = { onScaleModeChanged(PinScaleMode.LOCK_ASPECT) },
                            modifier = Modifier.weight(1f)
                        )
                        SettingsSegmentedTab(
                            label = "自由缩放",
                            selected = selectedScaleMode == PinScaleMode.FREE_SCALE,
                            onClick = { onScaleModeChanged(PinScaleMode.FREE_SCALE) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Text(
                    text = if (selectedScaleMode == PinScaleMode.LOCK_ASPECT) {
                        "双指或拖拽缩放时保持原始宽高比例"
                    } else {
                        "可沿横向与纵向独立调整贴图尺寸"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.palette.body
                )
            }
        }

        item {
            var cornerRadiusDraft by remember(defaultPinCornerRadiusDp) {
                mutableStateOf(DeferredFloatSettingDraft.fromCommitted(defaultPinCornerRadiusDp))
            }
            val previewRadius = cornerRadiusDraft.previewValue.coerceIn(0f, 24f).dp

            SettingGroup(title = "默认外观") {
                // 实时圆角与外发光预览舞台
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(86.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = tokens.palette.surfaceMuted.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, tokens.palette.outline.copy(alpha = 0.45f))
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            modifier = Modifier
                                .width(136.dp)
                                .height(48.dp),
                            shape = RoundedCornerShape(previewRadius),
                            color = tokens.palette.surfaceStrong,
                            border = BorderStroke(
                                width = if (defaultPinShadowEnabled) 2.dp else 1.dp,
                                color = if (defaultPinShadowEnabled) {
                                    Color(0xFF6FD0FF)
                                } else {
                                    tokens.palette.outline
                                }
                            ),
                            shadowElevation = if (defaultPinShadowEnabled) 8.dp else 0.dp
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "贴图效果预览",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.palette.body
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "外发光边框",
                            style = MaterialTheme.typography.bodyLarge,
                            color = tokens.palette.title
                        )
                        Text(
                            text = "贴图边缘显示柔和蓝色高亮",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.palette.body
                        )
                    }
                    Switch(
                        checked = defaultPinShadowEnabled,
                        onCheckedChange = onDefaultPinShadowChanged
                    )
                }

                Divider(color = tokens.palette.outline.copy(alpha = 0.45f))

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "圆角",
                            style = MaterialTheme.typography.bodyLarge,
                            color = tokens.palette.title
                        )
                        Text(
                            text = "${cornerRadiusDraft.previewValue.roundToInt()} dp",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.palette.body
                        )
                    }
                    Slider(
                        value = cornerRadiusDraft.previewValue,
                        onValueChange = {
                            cornerRadiusDraft = cornerRadiusDraft.update(it)
                        },
                        onValueChangeFinished = {
                            cornerRadiusDraft.commitOrNull(defaultPinCornerRadiusDp)
                                ?.let(onDefaultPinCornerRadiusChanged)
                        },
                        valueRange = 0f..48f
                    )
                }
            }
        }
    }
}

@Composable
private fun OcrAndTranslationSettingsSection(
    modifier: Modifier = Modifier
) {
    TranslationSettingsPage(
        modifier = modifier,
        title = "",
        description = ""
    )
}

@Composable
private fun StorageAndRecordsSettingsSection(
    modifier: Modifier = Modifier,
    pinHistoryEnabled: Boolean,
    maxPinHistoryCount: Int,
    pinHistoryRetainDays: Int,
    maxSessionCount: Int,
    retainDays: Int,
    snapshot: MainScreenSnapshot,
    onPinHistoryEnabledChanged: (Boolean) -> Unit,
    onPinHistoryRetentionChanged: (Int, Int) -> Unit,
    onProjectRecordRetentionChanged: (Int, Int) -> Unit,
    onClearWorkRecords: () -> Unit,
    onResetApplication: () -> Unit
) {
    val tokens = rememberMainUiTokens()
    val dialogState = remember { StorageMaintenanceDialogState() }
    var retentionSheet by remember { mutableStateOf<RecordRetentionSheetModel?>(null) }
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = tokens.spacing.pageGutter),
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.sectionGap),
        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp)
    ) {
        item {
            SettingGroup(title = "存储占用") {
                InlineValueRow("图片缓存", formatFileSize(snapshot.runtimeStorage.imageCacheBytes))
                InlineValueRow("工作记录", formatFileSize(snapshot.runtimeStorage.recordBytes))
                Divider(color = tokens.palette.outline.copy(alpha = 0.45f))
                InlineValueRow("总占用", formatFileSize(snapshot.runtimeStorage.totalBytes))
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(tokens.corners.group),
                color = tokens.palette.surfaceStrong,
                border = BorderStroke(1.dp, tokens.palette.outline)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "写入贴图历史",
                                style = MaterialTheme.typography.bodyLarge,
                                color = tokens.palette.title
                            )
                            Text(
                                text = "关闭后新贴图不再写入主屏历史",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.palette.body
                            )
                        }
                        Switch(
                            checked = pinHistoryEnabled,
                            onCheckedChange = onPinHistoryEnabledChanged
                        )
                    }
                    Divider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = tokens.palette.outline.copy(alpha = 0.5f)
                    )
                    SettingsInlineActionRow(
                        title = "贴图历史保留",
                        value = formatRecordRetentionSummary(
                            count = maxPinHistoryCount,
                            days = pinHistoryRetainDays,
                            itemUnit = RecordRetentionTarget.PIN_HISTORY.itemUnit
                        ),
                        onClick = {
                            retentionSheet = buildRecordRetentionSheetModel(
                                target = RecordRetentionTarget.PIN_HISTORY,
                                count = maxPinHistoryCount,
                                days = pinHistoryRetainDays
                            )
                        }
                    )
                    Divider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = tokens.palette.outline.copy(alpha = 0.5f)
                    )
                    SettingsInlineActionRow(
                        title = "标注工程保留",
                        value = formatRecordRetentionSummary(
                            count = maxSessionCount,
                            days = retainDays,
                            itemUnit = RecordRetentionTarget.WORK_RECORDS.itemUnit
                        ),
                        onClick = {
                            retentionSheet = buildRecordRetentionSheetModel(
                                target = RecordRetentionTarget.WORK_RECORDS,
                                count = maxSessionCount,
                                days = retainDays
                            )
                        }
                    )
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(tokens.corners.group),
                color = tokens.palette.surfaceStrong,
                border = BorderStroke(1.dp, tokens.palette.outline)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsInlineActionRow(
                        title = "清空工作记录",
                        subtitle = "删除贴图历史、标注工程与图片缓存",
                        value = "",
                        onClick = { dialogState.request(StorageMaintenanceAction.CLEAR_WORK_RECORDS) }
                    )
                    Divider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = tokens.palette.outline.copy(alpha = 0.5f)
                    )
                    SettingsInlineActionRow(
                        title = "恢复初始状态",
                        subtitle = "清空记录并重置全部设置与离线翻译模型",
                        value = "",
                        danger = true,
                        onClick = { dialogState.request(StorageMaintenanceAction.RESET_APPLICATION) }
                    )
                }
            }
        }
    }

    retentionSheet?.let { sheetModel ->
        RecordRetentionBottomSheet(
            model = sheetModel,
            onDismiss = { retentionSheet = null },
            onApply = { count, days ->
                when (sheetModel.target) {
                    RecordRetentionTarget.PIN_HISTORY -> onPinHistoryRetentionChanged(count, days)
                    RecordRetentionTarget.WORK_RECORDS -> onProjectRecordRetentionChanged(count, days)
                }
                retentionSheet = null
            }
        )
    }

    if (dialogState.pendingAction != null) {
        AlertDialog(
            onDismissRequest = dialogState::dismiss,
            title = { Text(dialogState.dialogTitle.orEmpty()) },
            text = { Text(dialogState.dialogMessage.orEmpty()) },
            confirmButton = {
                Button(
                    onClick = {
                        dialogState.confirm { action ->
                            when (action) {
                                StorageMaintenanceAction.CLEAR_WORK_RECORDS -> onClearWorkRecords()
                                StorageMaintenanceAction.RESET_APPLICATION -> onResetApplication()
                            }
                        }
                    }
                ) {
                    Text(dialogState.confirmLabel.orEmpty())
                }
            },
            dismissButton = {
                OutlinedButton(onClick = dialogState::dismiss) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun AboutSettingsSection(
    modifier: Modifier = Modifier,
    appVersionName: String,
    updateCheckUiState: UpdateCheckUiState,
    updateDownloadUiState: UpdateDownloadUiState?,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: (GitHubReleaseAsset) -> Unit,
    onCancelUpdateDownload: () -> Unit,
    onOpenReleasePage: (String) -> Unit,
    onOpenProjectPage: () -> Unit,
    onExportDiagnostics: () -> Unit
) {
    val tokens = rememberMainUiTokens()
    var showingPrivacyDetail by remember { mutableStateOf(false) }
    BackHandler(enabled = showingPrivacyDetail) {
        showingPrivacyDetail = false
    }
    if (showingPrivacyDetail) {
        AboutPrivacyDetailPage(
            modifier = modifier,
            onBack = { showingPrivacyDetail = false }
        )
    } else {
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = tokens.spacing.pageGutter),
            verticalArrangement = Arrangement.spacedBy(tokens.spacing.sectionGap),
            contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)
        ) {
        item {
            AboutHeroPanel(
                appVersionName = appVersionName,
                onOpenProjectPage = onOpenProjectPage
            )
        }

        item {
            SettingGroup(
                title = "版本与更新",
                description = "通过 GitHub Release 获取最新安装包。"
            ) {
                Text(
                    text = updateCheckUiState.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.palette.body
                )
                updateCheckUiState.apkSizeLabel?.let { sizeLabel ->
                    InlineValueRow("安装包大小", sizeLabel)
                }
                if (updateCheckUiState.canOpenReleasePage && !updateCheckUiState.canDownloadApk) {
                    Text(
                        text = "未找到适合当前设备的 APK，可打开发布页手动查看。",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.palette.body
                    )
                }
                updateCheckUiState.apkAsset?.let { asset ->
                    Button(
                        onClick = { onDownloadUpdate(asset) },
                        enabled = updateDownloadUiState == null,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("下载并安装")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onCheckForUpdates,
                        enabled = !updateCheckUiState.checking,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (updateCheckUiState.checking) "检查中..." else "检查更新")
                    }
                    if (updateCheckUiState.canOpenReleasePage) {
                        OutlinedButton(
                            onClick = {
                                updateCheckUiState.openReleasePageUrl?.let(onOpenReleasePage)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("发布页")
                        }
                    }
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(tokens.corners.group),
                color = tokens.palette.surfaceStrong,
                border = BorderStroke(1.dp, tokens.palette.outline)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsInlineActionRow(
                        title = "隐私说明",
                        subtitle = "截图、贴图与 OCR 默认仅留在本机",
                        value = "",
                        onClick = { showingPrivacyDetail = true }
                    )
                    Divider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = tokens.palette.outline.copy(alpha = 0.5f)
                    )
                    SettingsInlineActionRow(
                        title = "导出诊断日志",
                        subtitle = "仅导出运行摘要与事件，不含图片或原文",
                        value = "",
                        onClick = onExportDiagnostics
                    )
                }
            }
        }
    }
    }

    updateDownloadUiState?.let { state ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text("正在下载更新") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = state.assetName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.palette.title
                    )
                    val progress = state.progress
                    if (progress == null) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(
                            progress = progress,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Text(
                        text = state.progressLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.palette.body
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                OutlinedButton(onClick = onCancelUpdateDownload) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun AboutPrivacyDetailPage(
    modifier: Modifier = Modifier,
    onBack: () -> Unit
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
            SectionHeader(
                title = "隐私说明",
                description = "幕钉优先在本机完成截图、贴图、OCR 与记录管理。"
            )
        }

        item {
            SettingGroup(
                title = "默认本机处理",
                description = "截图、贴图、OCR 结果和历史记录默认保存在设备本地。"
            ) {
                Text(
                    text = "应用不会自动上传截图图片、贴图图片或 OCR 原文；这些内容只用于你在本机查看、贴图、复制和管理历史记录。",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.palette.body
                )
            }
        }

        item {
            SettingGroup(
                title = "会联网的场景",
                description = "联网动作由你主动触发，或用于检查软件更新。"
            ) {
                Text(
                    text = "检查更新和下载新版安装包会访问 GitHub Release。只有主动使用云翻译时，待翻译文本才会发送到已配置的翻译服务；本地翻译模型下载仅用于离线翻译能力。",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.palette.body
                )
            }
        }

        item {
            SettingGroup(
                title = "诊断日志",
                description = "用于定位问题，不作为隐私数据收集入口。"
            ) {
                Text(
                    text = "诊断日志包含版本、存储统计和运行状态摘要，方便排查崩溃、授权或存储问题；不会包含截图图片、贴图图片或 OCR 原文。",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.palette.body
                )
            }
        }

        item {
            SettingGroup(
                title = "你可以控制",
                description = "历史记录和外部服务都可以按需关闭或清理。"
            ) {
                Text(
                    text = "你可以在存储与记录中清理历史或限制保留时间；不使用云翻译时，翻译文本不会发送给云端服务；诊断日志也只会在你主动导出时生成。",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.palette.body
                )
                OutlinedButton(
                    onClick = onBack,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("返回关于")
                }
            }
        }
    }
}

@Composable
private fun AboutHeroPanel(
    appVersionName: String,
    onOpenProjectPage: () -> Unit
) {
    val tokens = rememberMainUiTokens()
    val displayVersion = if (appVersionName.startsWith("v", ignoreCase = true)) {
        appVersionName
    } else {
        "v$appVersionName"
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(tokens.corners.group),
        color = tokens.palette.surfaceStrong,
        border = BorderStroke(1.dp, tokens.palette.outline),
        tonalElevation = tokens.elevations.flat
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(tokens.spacing.contentPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "幕钉 Muding",
                        style = MaterialTheme.typography.headlineSmall,
                        color = tokens.palette.title
                    )
                    Text(
                        text = "轻量截图、贴图、OCR 与翻译工具。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.palette.body
                    )
                }
                Surface(
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(999.dp),
                    color = tokens.palette.surfaceAccent
                ) {
                    Text(
                        text = displayVersion,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.palette.accent
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenProjectPage)
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "github.com/Namialways/muding",
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.palette.accent
                )
                Icon(
                    imageVector = Icons.Default.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = tokens.palette.accent
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RecordRetentionBottomSheet(
    model: RecordRetentionSheetModel,
    onDismiss: () -> Unit,
    onApply: (Int, Int) -> Unit
) {
    var pendingCount by remember(model) { mutableStateOf(model.count) }
    var pendingDays by remember(model) { mutableStateOf(model.days) }
    var editingCustomCount by remember(model) { mutableStateOf(model.count !in model.countOptions) }
    var editingCustomDays by remember(model) { mutableStateOf(model.days !in model.dayOptions) }
    val countConfig = remember(model.target) {
        buildRetentionCustomEditorConfig(
            target = model.target,
            field = RetentionCustomField.COUNT
        )
    }
    val dayConfig = remember(model.target) {
        buildRetentionCustomEditorConfig(
            target = model.target,
            field = RetentionCustomField.DAYS
        )
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            SectionHeader(
                title = model.target.title,
                description = "选择更合适的保留数量和保留天数。"
            )
            RetentionOptionSection(
                title = "保留数量",
                options = model.countOptions,
                selectedValue = pendingCount,
                suffix = model.target.itemUnit,
                isCustomSelected = editingCustomCount,
                onSelectPreset = {
                    pendingCount = it
                    editingCustomCount = false
                },
                onSelectCustom = { editingCustomCount = true }
            )
            if (editingCustomCount) {
                RetentionCustomEditor(
                    title = "自定义数量",
                    value = pendingCount,
                    config = countConfig,
                    onValueChange = { pendingCount = it }
                )
            }
            RetentionOptionSection(
                title = "保留天数",
                options = model.dayOptions,
                selectedValue = pendingDays,
                suffix = "天",
                isCustomSelected = editingCustomDays,
                onSelectPreset = {
                    pendingDays = it
                    editingCustomDays = false
                },
                onSelectCustom = { editingCustomDays = true }
            )
            if (editingCustomDays) {
                RetentionCustomEditor(
                    title = "自定义天数",
                    value = pendingDays,
                    config = dayConfig,
                    onValueChange = { pendingDays = it }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("取消")
                }
                Button(
                    onClick = { onApply(pendingCount, pendingDays) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("完成")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun RetentionOptionSection(
    title: String,
    options: List<Int>,
    selectedValue: Int,
    suffix: String,
    isCustomSelected: Boolean,
    onSelectPreset: (Int) -> Unit,
    onSelectCustom: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = rememberMainUiTokens().palette.title
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            options.forEach { option ->
                FilterChip(
                    selected = !isCustomSelected && option == selectedValue,
                    onClick = { onSelectPreset(option) },
                    label = { Text("$option$suffix") }
                )
            }
            FilterChip(
                selected = isCustomSelected,
                onClick = onSelectCustom,
                label = { Text("自定义") }
            )
        }
    }
}

@Composable
private fun RetentionCustomEditor(
    title: String,
    value: Int,
    config: RetentionCustomEditorConfig,
    onValueChange: (Int) -> Unit
) {
    val tokens = rememberMainUiTokens()
    Card(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(tokens.corners.card),
        border = BorderStroke(1.dp, tokens.palette.outline),
        colors = CardDefaults.cardColors(containerColor = tokens.palette.surfaceMuted)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.palette.title
                )
                Card(
                    colors = CardDefaults.cardColors(containerColor = tokens.palette.surfaceAccent)
                ) {
                    Text(
                        text = "$value${config.suffix}",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.palette.accent
                    )
                }
                RetentionAdjustButton(
                    label = "-",
                    onClick = {
                        onValueChange((value - 1).coerceAtLeast(config.valueRange.first))
                    }
                )
                RetentionAdjustButton(
                    label = "+",
                    onClick = {
                        onValueChange((value + 1).coerceAtMost(config.valueRange.last))
                    }
                )
            }
            Slider(
                value = value.toFloat(),
                onValueChange = {
                    onValueChange(snapRetentionSliderValue(it, config.valueRange))
                },
                valueRange = config.valueRange.first.toFloat()..config.valueRange.last.toFloat(),
                steps = config.sliderSteps
            )
        }
    }
}

@Composable
private fun RetentionAdjustButton(
    label: String,
    onClick: () -> Unit
) {
    val tokens = rememberMainUiTokens()
    Card(
        modifier = Modifier.clickable(onClick = onClick),
        shape = androidx.compose.foundation.shape.CircleShape,
        border = BorderStroke(1.dp, tokens.palette.outline),
        colors = CardDefaults.cardColors(containerColor = tokens.palette.surfaceStrong)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = tokens.palette.body
            )
        }
    }
}

@Composable
private fun StorageActionCard(
    modifier: Modifier = Modifier,
    title: String,
    description: String,
    onClick: () -> Unit,
    danger: Boolean = false
) {
    val tokens = rememberMainUiTokens()
    Card(
        modifier = modifier.clickable(onClick = onClick),
        border = BorderStroke(1.dp, tokens.palette.outline),
        colors = CardDefaults.cardColors(
            containerColor = if (danger) {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.70f)
            } else {
                tokens.palette.surfaceMuted
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(tokens.spacing.contentPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteSweep,
                    contentDescription = null,
                    tint = if (danger) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        tokens.palette.accent
                    }
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (danger) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        tokens.palette.title
                    }
                )
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = if (danger) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    tokens.palette.body
                }
            )
        }
    }
}

@Composable
private fun SettingsInlineActionRow(
    title: String,
    value: String,
    onClick: () -> Unit,
    subtitle: String? = null,
    danger: Boolean = false
) {
    val tokens = rememberMainUiTokens()
    val titleColor = if (danger) MaterialTheme.colorScheme.error else tokens.palette.title
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = titleColor
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.palette.body
                )
            }
        }
        if (value.isNotBlank()) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.palette.body,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = if (danger) MaterialTheme.colorScheme.error.copy(alpha = 0.72f) else tokens.palette.body.copy(alpha = 0.65f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SettingsSegmentedTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = rememberMainUiTokens()
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = if (selected) tokens.palette.accent else Color.Transparent
    ) {
        Box(
            modifier = Modifier.padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else tokens.palette.body
            )
        }
    }
}

@Composable
private fun FloatingBallThemeChip(
    theme: FloatingBallTheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = rememberMainUiTokens()
    val colors = floatingBallThemeColors(theme)
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) tokens.palette.surfaceAccent.copy(alpha = 0.72f) else tokens.palette.surfaceMuted,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) tokens.palette.accent else tokens.palette.outline.copy(alpha = 0.7f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(colors.start, colors.end)))
            )
            Text(
                text = floatingBallThemeLabel(theme),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) tokens.palette.accent else tokens.palette.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
