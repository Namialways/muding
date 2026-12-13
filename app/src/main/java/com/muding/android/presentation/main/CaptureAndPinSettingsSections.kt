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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.muding.android.domain.usecase.AccessibilityScreenshotStatus
import com.muding.android.domain.usecase.CaptureResultAction
import com.muding.android.domain.usecase.FloatingBallAppearanceMode
import com.muding.android.domain.usecase.FloatingBallClickAction
import com.muding.android.domain.usecase.FloatingBallTheme
import com.muding.android.domain.usecase.PinScaleMode
import com.muding.android.feature.update.GitHubReleaseAsset
import com.muding.android.presentation.theme.floatingBallThemeColors
import com.muding.android.presentation.translation.TranslationSettingsPage
import com.muding.android.service.ShizukuStatus
import kotlin.math.roundToInt


@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun CaptureAndFloatingSettingsSection(
    modifier: Modifier = Modifier,
    accessibilityScreenshotSupported: Boolean = false,
    accessibilityScreenshotStatus: AccessibilityScreenshotStatus = AccessibilityScreenshotStatus.DISABLED,
    shizukuStatus: ShizukuStatus = ShizukuStatus.NOT_RUNNING,
    selectedAction: CaptureResultAction,
    selectedFloatingBallClickAction: FloatingBallClickAction,
    floatingBallSizeDp: Int,
    floatingBallOpacity: Float,
    floatingBallTheme: FloatingBallTheme,
    floatingBallAppearanceMode: FloatingBallAppearanceMode,
    floatingBallCustomImageUri: String?,
    onActionChanged: (CaptureResultAction) -> Unit,
    onFloatingBallClickActionChanged: (FloatingBallClickAction) -> Unit,
    onOpenAccessibilitySettings: () -> Unit = {},
    onOpenAppDetailsSettings: () -> Unit = {},
    onRequestShizukuPermission: () -> Unit = {},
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
    var accessibilityGuideVisible by remember { mutableStateOf(false) }
    var shizukuGuideVisible by remember { mutableStateOf(false) }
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
                        title = "Shizuku 极速截屏",
                        subtitle = "无需无障碍，清理后台不掉线（优先使用）",
                        value = when (shizukuStatus) {
                            ShizukuStatus.GRANTED -> "已授权"
                            ShizukuStatus.NEED_PERMISSION -> "去授权"
                            ShizukuStatus.NOT_RUNNING -> "未运行"
                        },
                        onClick = {
                            if (shizukuStatus == ShizukuStatus.NEED_PERMISSION) {
                                onRequestShizukuPermission()
                            } else {
                                shizukuGuideVisible = true
                            }
                        }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = tokens.palette.outline.copy(alpha = 0.55f)
                    )
                    if (accessibilityScreenshotSupported) {
                        SettingsInlineActionRow(
                            title = "免授权极速截屏",
                            subtitle = "通过无障碍截屏，告别每次录屏授权",
                            value = when (accessibilityScreenshotStatus) {
                                AccessibilityScreenshotStatus.RUNNING -> "已开启"
                                AccessibilityScreenshotStatus.KILLED_BY_SYSTEM -> "已掉线"
                                AccessibilityScreenshotStatus.DISABLED -> "未开启"
                            },
                            onClick = { accessibilityGuideVisible = true }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = tokens.palette.outline.copy(alpha = 0.55f)
                        )
                    }
                    SettingsInlineActionRow(
                        title = "截图后动作",
                        value = captureActionLabel(selectedAction),
                        onClick = { captureActionSheetVisible = true }
                    )
                    HorizontalDivider(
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

                HorizontalDivider(color = tokens.palette.outline.copy(alpha = 0.45f))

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

    if (accessibilityGuideVisible) {
        AccessibilityScreenshotGuideDialog(
            status = accessibilityScreenshotStatus,
            onDismiss = { accessibilityGuideVisible = false },
            onOpenAccessibilitySettings = {
                accessibilityGuideVisible = false
                onOpenAccessibilitySettings()
            },
            onOpenAppDetailsSettings = {
                accessibilityGuideVisible = false
                onOpenAppDetailsSettings()
            }
        )
    }

    if (shizukuGuideVisible) {
        ShizukuScreenshotGuideDialog(
            status = shizukuStatus,
            onDismiss = { shizukuGuideVisible = false },
            onRequestPermission = {
                shizukuGuideVisible = false
                onRequestShizukuPermission()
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
    val tokens = rememberMainUiTokens()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = tokens.palette.pageBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionHeader(
                title = "截图后动作",
                description = "选择单击截图完成选区后的默认去向。"
            )
            Spacer(modifier = Modifier.height(2.dp))
            SettingsSheetOptionCard(
                title = "截图后直接贴图到屏幕",
                subtitle = "最快速度悬浮展示截图内容",
                selected = selectedAction == CaptureResultAction.PIN_DIRECTLY,
                onClick = { onSelect(CaptureResultAction.PIN_DIRECTLY) }
            )
            SettingsSheetOptionCard(
                title = "截图后进入编辑器",
                subtitle = "先涂鸦、打码或加标注再贴图",
                selected = selectedAction == CaptureResultAction.OPEN_EDITOR,
                onClick = { onSelect(CaptureResultAction.OPEN_EDITOR) }
            )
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
    val tokens = rememberMainUiTokens()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = tokens.palette.pageBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SectionHeader(
                title = "悬浮球点击动作",
                description = "长按悬浮球仍会打开完整快捷菜单。"
            )
            Spacer(modifier = Modifier.height(2.dp))
            FloatingBallClickAction.entries.forEach { action ->
                SettingsSheetOptionCard(
                    title = floatingBallClickActionLabel(action),
                    selected = selectedAction == action,
                    onClick = { onSelect(action) }
                )
            }
        }
    }
}

@Composable
private fun SettingsSheetOptionCard(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    subtitle: String? = null
) {
    val tokens = rememberMainUiTokens()
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            tokens.palette.surfaceAccent.copy(alpha = 0.72f)
        } else {
            tokens.palette.surfaceStrong
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) tokens.palette.accent else tokens.palette.outline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) tokens.palette.accent else tokens.palette.title
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.palette.body
                    )
                }
            }
            if (selected) {
                Surface(
                    modifier = Modifier.size(22.dp),
                    shape = CircleShape,
                    color = tokens.palette.accent
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "已选中",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PinAndInteractionSettingsSection(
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

                HorizontalDivider(color = tokens.palette.outline.copy(alpha = 0.45f))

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
