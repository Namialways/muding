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

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    selectedSection: SettingsSection?,
    permissionGranted: Boolean,
    accessibilityScreenshotSupported: Boolean = false,
    accessibilityScreenshotStatus: AccessibilityScreenshotStatus = AccessibilityScreenshotStatus.DISABLED,
    shizukuStatus: ShizukuStatus = ShizukuStatus.NOT_RUNNING,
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
    updateCheckUiState: UpdateCheckUiState,
    updateDownloadUiState: UpdateDownloadUiState?,
    onOpenSection: (SettingsSection) -> Unit,
    onActionChanged: (CaptureResultAction) -> Unit,
    onFloatingBallClickActionChanged: (FloatingBallClickAction) -> Unit,
    onOpenAccessibilitySettings: () -> Unit = {},
    onOpenAppDetailsSettings: () -> Unit = {},
    onRequestShizukuPermission: () -> Unit = {},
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
    onOpenReleasePage: (String) -> Unit,
    onOpenProjectPage: () -> Unit,
    onExportDiagnostics: () -> Unit,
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
            accessibilityScreenshotSupported = accessibilityScreenshotSupported,
            accessibilityScreenshotStatus = accessibilityScreenshotStatus,
            shizukuStatus = shizukuStatus,
            selectedAction = selectedAction,
            selectedFloatingBallClickAction = selectedFloatingBallClickAction,
            floatingBallSizeDp = floatingBallSizeDp,
            floatingBallOpacity = floatingBallOpacity,
            floatingBallTheme = floatingBallTheme,
            floatingBallAppearanceMode = floatingBallAppearanceMode,
            floatingBallCustomImageUri = floatingBallCustomImageUri,
            onActionChanged = onActionChanged,
            onFloatingBallClickActionChanged = onFloatingBallClickActionChanged,
            onOpenAccessibilitySettings = onOpenAccessibilitySettings,
            onOpenAppDetailsSettings = onOpenAppDetailsSettings,
            onRequestShizukuPermission = onRequestShizukuPermission,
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
                            HorizontalDivider(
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
internal fun SettingsInlineActionRow(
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
internal fun SettingsSegmentedTab(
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

