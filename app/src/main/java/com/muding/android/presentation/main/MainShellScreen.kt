package com.muding.android.presentation.main

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import com.muding.android.data.settings.OnboardingGuideProgress
import com.muding.android.domain.usecase.AccessibilityScreenshotStatus
import com.muding.android.domain.usecase.CaptureResultAction
import com.muding.android.domain.usecase.FloatingBallAppearanceMode
import com.muding.android.domain.usecase.FloatingBallClickAction
import com.muding.android.domain.usecase.FloatingBallTheme
import com.muding.android.domain.usecase.PinHistoryRecord
import com.muding.android.domain.usecase.PinScaleMode
import com.muding.android.feature.onboarding.OnboardingGuideState
import com.muding.android.feature.update.AppUpdateDownloadProgress
import com.muding.android.feature.update.AppUpdateDownloadResult
import com.muding.android.feature.update.AppUpdateResult
import com.muding.android.feature.update.GitHubReleaseAsset
import com.muding.android.service.ShizukuStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    hasOverlayPermission: Boolean,
    hasNotificationPermission: Boolean,
    floatingBallRunning: Boolean,
    accessibilityScreenshotSupported: Boolean = false,
    accessibilityScreenshotStatus: AccessibilityScreenshotStatus = AccessibilityScreenshotStatus.DISABLED,
    shizukuStatus: ShizukuStatus = ShizukuStatus.NOT_RUNNING,
    projectMediaAppOpsAllowed: Boolean = false,
    accessibilityPromptDismissed: Boolean = false,
    recordsRefreshTick: Int,
    initialAction: CaptureResultAction,
    initialFloatingBallClickAction: FloatingBallClickAction,
    initialScaleMode: PinScaleMode,
    initialMaxSessionCount: Int,
    initialRetainDays: Int,
    initialPinShadowEnabled: Boolean,
    initialPinCornerRadiusDp: Float,
    initialFloatingBallSizeDp: Int,
    initialFloatingBallOpacity: Float,
    initialFloatingBallTheme: FloatingBallTheme,
    initialFloatingBallAppearanceMode: FloatingBallAppearanceMode,
    initialFloatingBallCustomImageUri: String?,
    initialOnboardingGuideProgress: OnboardingGuideProgress,
    initialPinHistoryEnabled: Boolean,
    initialMaxPinHistoryCount: Int,
    initialPinHistoryRetainDays: Int,
    initialSnapshot: MainScreenSnapshot,
    appVersionName: String,
    onActionChanged: (CaptureResultAction) -> Unit,
    onFloatingBallClickActionChanged: (FloatingBallClickAction) -> Unit,
    onScaleModeChanged: (PinScaleMode) -> Unit,
    onProjectRecordRetentionChanged: (Int, Int) -> Unit,
    onDefaultPinShadowChanged: (Boolean) -> Unit,
    onDefaultPinCornerRadiusChanged: (Float) -> Unit,
    onFloatingBallSizeChanged: (Int) -> Unit,
    onFloatingBallOpacityChanged: (Float) -> Unit,
    onFloatingBallThemeChanged: (FloatingBallTheme) -> Unit,
    onFloatingBallAppearanceCommitted: (FloatingBallAppearanceMode, String?) -> Unit,
    onChooseFloatingBallCustomImage: () -> Unit,
    onHomeOnboardingGuideSeen: () -> Unit,
    onPinHistoryEnabledChanged: (Boolean) -> Unit,
    onPinHistoryRetentionChanged: (Int, Int) -> Unit,
    onClearWorkRecords: () -> Unit,
    onResetApplication: () -> Unit,
    onDeleteHistory: (PinHistoryRecord) -> Unit,
    onDeleteHistories: (List<PinHistoryRecord>) -> Unit = { records -> records.forEach(onDeleteHistory) },
    onToggleFavoriteHistory: (PinHistoryRecord) -> Unit = {},
    onRestoreHistory: (PinHistoryRecord) -> Unit,
    onEditHistory: (PinHistoryRecord) -> Unit,
    recognizingHistoryText: Boolean = false,
    onRecognizeHistoryText: (PinHistoryRecord) -> Unit = {},
    onSaveHistoryToGallery: (PinHistoryRecord) -> Unit,
    onShareHistory: (PinHistoryRecord) -> Unit,
    onRefreshRecords: (includeStorageScan: Boolean) -> MainScreenSnapshot,
    onCheckForUpdates: suspend () -> AppUpdateResult,
    initialLastAutoUpdateCheckAtMs: Long = 0L,
    initialIgnoredUpdateVersionTag: String? = null,
    onRecordAutoUpdateCheck: (Long) -> Unit = {},
    onIgnoreUpdateVersion: (String) -> Unit = {},
    onDownloadUpdate: suspend (GitHubReleaseAsset, suspend (AppUpdateDownloadProgress) -> Unit) -> AppUpdateDownloadResult,
    onInstallUpdate: (String) -> Unit,
    onOpenReleasePage: (String) -> Unit,
    onOpenProjectPage: () -> Unit,
    onExportDiagnostics: (MainScreenSnapshot, PermissionSupportUiState, UpdateCheckUiState) -> Unit,
    onRequestPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onSetFloatingBallEnabled: (Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit = {},
    onOpenAppDetailsSettings: () -> Unit = {},
    onRequestShizukuPermission: () -> Unit = {},
    onDismissAccessibilityPrompt: () -> Unit = {}
) {
    var currentDestination by remember { mutableStateOf(MainDestination.RECORDS) }
    var currentSettingsSection by remember { mutableStateOf<SettingsSection?>(null) }
    var selectedRecordId by rememberSaveable { mutableStateOf<String?>(null) }
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedRecordIds by remember { mutableStateOf(emptySet<String>()) }
    var visibleFilteredRecordIds by remember { mutableStateOf(emptyList<String>()) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var permissionGranted by remember { mutableStateOf(hasOverlayPermission) }
    var selectedAction by remember { mutableStateOf(initialAction) }
    var selectedFloatingBallClickAction by remember { mutableStateOf(initialFloatingBallClickAction) }
    var selectedScaleMode by remember { mutableStateOf(initialScaleMode) }
    var maxSessionCount by remember { mutableIntStateOf(initialMaxSessionCount) }
    var retainDays by remember { mutableIntStateOf(initialRetainDays) }
    var defaultPinShadowEnabled by remember { mutableStateOf(initialPinShadowEnabled) }
    var defaultPinCornerRadiusDp by remember { mutableStateOf(initialPinCornerRadiusDp) }
    var floatingBallSizeDp by remember { mutableIntStateOf(initialFloatingBallSizeDp) }
    var floatingBallOpacity by remember { mutableStateOf(initialFloatingBallOpacity) }
    var floatingBallTheme by remember { mutableStateOf(initialFloatingBallTheme) }
    var floatingBallAppearanceMode by remember(initialFloatingBallAppearanceMode) {
        mutableStateOf(initialFloatingBallAppearanceMode)
    }
    var floatingBallCustomImageUri by remember(initialFloatingBallCustomImageUri) {
        mutableStateOf(initialFloatingBallCustomImageUri)
    }
    var onboardingGuideState by remember(initialOnboardingGuideProgress) {
        mutableStateOf(OnboardingGuideState.fromProgress(initialOnboardingGuideProgress))
    }
    var pinHistoryEnabled by remember { mutableStateOf(initialPinHistoryEnabled) }
    var maxPinHistoryCount by remember { mutableIntStateOf(initialMaxPinHistoryCount) }
    var pinHistoryRetainDays by remember { mutableIntStateOf(initialPinHistoryRetainDays) }
    var snapshot by remember { mutableStateOf(initialSnapshot) }
    var recordsLoading by remember { mutableStateOf(false) }
    var updateCheckUiState by remember(appVersionName) {
        mutableStateOf(UpdateCheckUiState.idle(currentVersionName = appVersionName))
    }
    var updateDownloadUiState by remember { mutableStateOf<UpdateDownloadUiState?>(null) }
    var updateDownloadJob by remember { mutableStateOf<Job?>(null) }
    var startupUpdatePrompt by remember { mutableStateOf<AppUpdateResult.Available?>(null) }
    var ignoredUpdateVersionTag by remember(initialIgnoredUpdateVersionTag) {
        mutableStateOf(initialIgnoredUpdateVersionTag)
    }
    var lastAutoUpdateCheckAtMs by remember(initialLastAutoUpdateCheckAtMs) {
        mutableStateOf(initialLastAutoUpdateCheckAtMs)
    }
    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current
    val tokens = rememberMainUiTokens()

    fun refreshRecordsAsync(includeStorageScan: Boolean = false) {
        scope.launch {
            recordsLoading = true
            snapshot = withContext(Dispatchers.IO) { onRefreshRecords(includeStorageScan) }
            recordsLoading = false
        }
    }

    fun selectDestination(destination: MainDestination) {
        val selection = selectMainDestination(
            currentDestination = currentDestination,
            targetDestination = destination
        )
        currentDestination = selection.destination
        if (destination != MainDestination.SETTINGS) {
            currentSettingsSection = null
        } else {
            searchExpanded = false
            searchQuery = ""
            selectionMode = false
            selectedRecordIds = emptySet()
        }
        if (selection.refreshRecords && !isPreview) {
            refreshRecordsAsync()
        }
    }

    fun runRecordsMutation(includeStorageScan: Boolean = false, task: () -> Unit) {
        scope.launch {
            recordsLoading = true
            snapshot = withContext(Dispatchers.IO) {
                task()
                onRefreshRecords(includeStorageScan)
            }
            recordsLoading = false
        }
    }

    fun checkForUpdates() {
        scope.launch {
            updateCheckUiState = UpdateCheckUiState.checking()
            val result = onCheckForUpdates()
            updateCheckUiState = UpdateCheckUiState.fromResult(result)
        }
    }

    fun downloadAndInstallUpdate(asset: GitHubReleaseAsset) {
        if (updateDownloadJob?.isActive == true) {
            return
        }
        updateDownloadUiState = UpdateDownloadUiState(
            assetName = asset.name,
            bytesDownloaded = 0L,
            totalBytes = asset.sizeBytes
        )
        updateDownloadJob = scope.launch {
            val result = try {
                onDownloadUpdate(asset) { progress ->
                    updateDownloadUiState = UpdateDownloadUiState(
                        assetName = asset.name,
                        bytesDownloaded = progress.bytesDownloaded,
                        totalBytes = progress.totalBytes
                    )
                }
            } catch (_: CancellationException) {
                updateDownloadUiState = null
                updateDownloadJob = null
                return@launch
            }
            updateDownloadUiState = null
            updateDownloadJob = null
            when (result) {
                is AppUpdateDownloadResult.Success -> onInstallUpdate(result.filePath)
                is AppUpdateDownloadResult.Failed -> {
                    updateCheckUiState = updateCheckUiState.copy(message = result.message)
                }
            }
        }
    }

    fun cancelUpdateDownload() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        updateDownloadUiState = null
    }

    fun applyFloatingBallAppearanceTransition(
        transition: FloatingBallAppearanceSourceState.Transition
    ) {
        floatingBallAppearanceMode = transition.state.mode
        floatingBallCustomImageUri = transition.state.customImageUri
        when (val effect = transition.effect) {
            FloatingBallAppearanceSourceState.Effect.RequestImagePicker -> onChooseFloatingBallCustomImage()
            is FloatingBallAppearanceSourceState.Effect.CommitAppearance -> {
                onFloatingBallAppearanceCommitted(effect.mode, effect.customImageUri)
            }

            null -> Unit
        }
    }

    LaunchedEffect(Unit) {
        if (isPreview) return@LaunchedEffect
        val result = onCheckForUpdates()
        if (shouldRecordAutoUpdateCheck(result)) {
            val recordedAtMs = System.currentTimeMillis()
            lastAutoUpdateCheckAtMs = recordedAtMs
            onRecordAutoUpdateCheck(recordedAtMs)
        }
        if (result is AppUpdateResult.Available) {
            updateCheckUiState = UpdateCheckUiState.fromResult(result)
            if (shouldShowStartupUpdateDialog(result, ignoredUpdateVersionTag)) {
                startupUpdatePrompt = result
            }
        }
    }

    LaunchedEffect(hasOverlayPermission, recordsRefreshTick) {
        permissionGranted = hasOverlayPermission
        if (!isPreview) {
            refreshRecordsAsync(
                includeStorageScan = currentSettingsSection == SettingsSection.STORAGE_AND_RECORDS
            )
        }
    }

    LaunchedEffect(currentSettingsSection) {
        if (!isPreview && currentSettingsSection == SettingsSection.STORAGE_AND_RECORDS) {
            refreshRecordsAsync(includeStorageScan = true)
        }
    }

    val selectedRecord = snapshot.pinHistoryRecords.firstOrNull { it.id == selectedRecordId }
    LaunchedEffect(selectedRecordId, selectedRecord) {
        if (selectedRecordId != null && selectedRecord == null) {
            selectedRecordId = null
        }
    }

    val permissionSupportUiState = PermissionSupportUiState.from(
        overlayPermissionGranted = permissionGranted,
        notificationPermissionGranted = hasNotificationPermission
    )

    val isShowingDetail = currentDestination == MainDestination.RECORDS && selectedRecord != null
    val isInSettings = currentDestination == MainDestination.SETTINGS
    val isInSelectionMode = !isInSettings && !isShowingDetail && selectionMode

    LaunchedEffect(snapshot.pinHistoryRecords) {
        if (selectionMode) {
            val validIds = snapshot.pinHistoryRecords.mapTo(HashSet()) { it.id }
            val retained = selectedRecordIds.filterTo(LinkedHashSet()) { it in validIds }
            if (retained.size != selectedRecordIds.size) {
                selectedRecordIds = retained
            }
            if (validIds.isEmpty()) {
                selectionMode = false
            }
        }
    }

    BackHandler(enabled = isShowingDetail || isInSettings || isInSelectionMode || searchExpanded) {
        when {
            isInSelectionMode -> {
                selectionMode = false
                selectedRecordIds = emptySet()
            }
            isShowingDetail -> selectedRecordId = null
            isInSettings && currentSettingsSection != null -> currentSettingsSection = null
            isInSettings -> selectDestination(MainDestination.RECORDS)
            searchExpanded -> {
                searchExpanded = false
                searchQuery = ""
            }
        }
    }

    val topBarTitle = when {
        isShowingDetail -> "记录详情"
        isInSettings && currentSettingsSection != null -> currentSettingsSection?.title.orEmpty()
        isInSettings -> MainDestination.SETTINGS.title
        else -> MainDestination.RECORDS.title
    }

    Scaffold(
        containerColor = tokens.palette.pageBackground,
        topBar = {
            if (isInSelectionMode) {
                val allVisibleSelected = visibleFilteredRecordIds.isNotEmpty() &&
                    visibleFilteredRecordIds.all { it in selectedRecordIds }
                TopAppBar(
                    title = {
                        Text(
                            text = "已选 ${selectedRecordIds.size} 项",
                            color = tokens.palette.title
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                selectionMode = false
                                selectedRecordIds = emptySet()
                            }
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "退出多选")
                        }
                    },
                    actions = {
                        if (visibleFilteredRecordIds.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    selectedRecordIds = if (allVisibleSelected) {
                                        selectedRecordIds - visibleFilteredRecordIds.toSet()
                                    } else {
                                        selectedRecordIds + visibleFilteredRecordIds
                                    }
                                }
                            ) {
                                Text(if (allVisibleSelected) "取消全选" else "全选")
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = tokens.palette.pageBackground,
                        titleContentColor = tokens.palette.title,
                        navigationIconContentColor = tokens.palette.title,
                        actionIconContentColor = tokens.palette.title
                    )
                )
            } else if (!isInSettings && !isShowingDetail && searchExpanded) {
                TopAppBar(
                    title = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = RoundedCornerShape(999.dp),
                                textStyle = MaterialTheme.typography.bodyMedium,
                                placeholder = {
                                    Text(
                                        text = "搜索文字、来源或名称",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Search, contentDescription = null)
                                },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(Icons.Default.Close, contentDescription = "清空")
                                        }
                                    }
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = tokens.palette.surfaceStrong,
                                    unfocusedContainerColor = tokens.palette.surfaceStrong,
                                    focusedBorderColor = tokens.palette.accent,
                                    unfocusedBorderColor = tokens.palette.outline
                                )
                            )
                            TextButton(
                                onClick = {
                                    searchExpanded = false
                                    searchQuery = ""
                                }
                            ) {
                                Text("取消")
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = tokens.palette.pageBackground
                    )
                )
            } else {
                TopAppBar(
                    title = {
                        Text(
                            text = topBarTitle,
                            color = tokens.palette.title
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = tokens.palette.pageBackground,
                        titleContentColor = tokens.palette.title,
                        navigationIconContentColor = tokens.palette.title,
                        actionIconContentColor = tokens.palette.title
                    ),
                    navigationIcon = {
                        if (isShowingDetail || isInSettings) {
                            IconButton(
                                onClick = {
                                    when {
                                        isShowingDetail -> selectedRecordId = null
                                        currentSettingsSection != null -> currentSettingsSection = null
                                        else -> selectDestination(MainDestination.RECORDS)
                                    }
                                }
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                            }
                        }
                    },
                    actions = {
                        if (isShowingDetail && selectedRecord != null) {
                            val favoriteGold = Color(0xFFE6A23C)
                            IconButton(
                                onClick = {
                                    val willFavorite = !selectedRecord.favorite
                                    runRecordsMutation { onToggleFavoriteHistory(selectedRecord) }
                                    Toast.makeText(
                                        context,
                                        if (willFavorite) "已收藏，不会自动清理或被误删" else "已取消收藏",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            ) {
                                Icon(
                                    imageVector = if (selectedRecord.favorite) {
                                        Icons.Default.Star
                                    } else {
                                        Icons.Default.StarBorder
                                    },
                                    contentDescription = if (selectedRecord.favorite) "取消收藏" else "收藏贴图",
                                    tint = if (selectedRecord.favorite) favoriteGold else tokens.palette.title
                                )
                            }
                        } else if (!isInSettings && !isShowingDetail) {
                            IconButton(onClick = { searchExpanded = true }) {
                                Icon(Icons.Default.Search, contentDescription = "搜索记录")
                            }
                            IconButton(onClick = { selectDestination(MainDestination.SETTINGS) }) {
                                Icon(Icons.Default.Settings, contentDescription = "打开设置")
                            }
                        }
                    }
                )
            }
        }
    ) { paddingValues ->
        when {
            isShowingDetail && selectedRecord != null -> RecordDetailScreen(
                modifier = Modifier.padding(paddingValues),
                record = selectedRecord,
                recognizingText = recognizingHistoryText,
                onRestore = { onRestoreHistory(selectedRecord) },
                onEdit = { onEditHistory(selectedRecord) },
                onRecognizeText = { onRecognizeHistoryText(selectedRecord) },
                onSaveToGallery = { onSaveHistoryToGallery(selectedRecord) },
                onShare = { onShareHistory(selectedRecord) },
                onDelete = {
                    if (selectedRecord.favorite) {
                        Toast.makeText(context, "已收藏的贴图受保护，请先取消收藏后再删除", Toast.LENGTH_SHORT).show()
                    } else {
                        runRecordsMutation { onDeleteHistory(selectedRecord) }
                        selectedRecordId = null
                    }
                }
            )

            isInSettings -> SettingsScreen(
                modifier = Modifier.padding(paddingValues),
                selectedSection = currentSettingsSection,
                permissionGranted = permissionGranted,
                accessibilityScreenshotSupported = accessibilityScreenshotSupported,
                accessibilityScreenshotStatus = accessibilityScreenshotStatus,
                shizukuStatus = shizukuStatus,
                selectedAction = selectedAction,
                selectedFloatingBallClickAction = selectedFloatingBallClickAction,
                selectedScaleMode = selectedScaleMode,
                defaultPinShadowEnabled = defaultPinShadowEnabled,
                defaultPinCornerRadiusDp = defaultPinCornerRadiusDp,
                floatingBallSizeDp = floatingBallSizeDp,
                floatingBallOpacity = floatingBallOpacity,
                floatingBallTheme = floatingBallTheme,
                floatingBallAppearanceMode = floatingBallAppearanceMode,
                floatingBallCustomImageUri = floatingBallCustomImageUri,
                pinHistoryEnabled = pinHistoryEnabled,
                maxPinHistoryCount = maxPinHistoryCount,
                pinHistoryRetainDays = pinHistoryRetainDays,
                maxSessionCount = maxSessionCount,
                retainDays = retainDays,
                snapshot = snapshot,
                appVersionName = appVersionName,
                updateCheckUiState = updateCheckUiState,
                updateDownloadUiState = updateDownloadUiState,
                onOpenSection = { currentSettingsSection = it },
                onActionChanged = {
                    selectedAction = it
                    onActionChanged(it)
                },
                onFloatingBallClickActionChanged = {
                    selectedFloatingBallClickAction = it
                    onFloatingBallClickActionChanged(it)
                },
                onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                onOpenAppDetailsSettings = onOpenAppDetailsSettings,
                onRequestShizukuPermission = onRequestShizukuPermission,
                onScaleModeChanged = {
                    selectedScaleMode = it
                    onScaleModeChanged(it)
                },
                onDefaultPinShadowChanged = {
                    defaultPinShadowEnabled = it
                    onDefaultPinShadowChanged(it)
                },
                onDefaultPinCornerRadiusChanged = {
                    defaultPinCornerRadiusDp = it
                    onDefaultPinCornerRadiusChanged(it)
                },
                onFloatingBallSizeChanged = {
                    floatingBallSizeDp = it
                    onFloatingBallSizeChanged(it)
                },
                onFloatingBallOpacityChanged = {
                    floatingBallOpacity = it
                    onFloatingBallOpacityChanged(it)
                },
                onFloatingBallThemeChanged = {
                    floatingBallTheme = it
                    onFloatingBallThemeChanged(it)
                },
                onFloatingBallUseDefaultAppearance = {
                    applyFloatingBallAppearanceTransition(
                        FloatingBallAppearanceSourceState(
                            mode = floatingBallAppearanceMode,
                            customImageUri = floatingBallCustomImageUri
                        ).restoreDefault()
                    )
                },
                onFloatingBallCustomImageModeSelected = {
                    applyFloatingBallAppearanceTransition(
                        FloatingBallAppearanceSourceState(
                            mode = floatingBallAppearanceMode,
                            customImageUri = floatingBallCustomImageUri
                        ).selectCustomImageMode()
                    )
                },
                onChooseFloatingBallCustomImage = onChooseFloatingBallCustomImage,
                onPinHistoryEnabledChanged = {
                    pinHistoryEnabled = it
                    runRecordsMutation { onPinHistoryEnabledChanged(it) }
                },
                onPinHistoryRetentionChanged = { count, days ->
                    maxPinHistoryCount = count
                    pinHistoryRetainDays = days
                    runRecordsMutation(includeStorageScan = true) { onPinHistoryRetentionChanged(count, days) }
                },
                onProjectRecordRetentionChanged = { count, days ->
                    maxSessionCount = count
                    retainDays = days
                    runRecordsMutation(includeStorageScan = true) { onProjectRecordRetentionChanged(count, days) }
                },
                onCheckForUpdates = { checkForUpdates() },
                onDownloadUpdate = { asset -> downloadAndInstallUpdate(asset) },
                onOpenReleasePage = { releaseUrl ->
                    onOpenReleasePage(releaseUrl)
                },
                onOpenProjectPage = onOpenProjectPage,
                onExportDiagnostics = {
                    onExportDiagnostics(
                        snapshot,
                        permissionSupportUiState,
                        updateCheckUiState
                    )
                },
                onClearWorkRecords = { runRecordsMutation(includeStorageScan = true) { onClearWorkRecords() } },
                onResetApplication = {
                    recordsLoading = true
                    onResetApplication()
                }
            )

            else -> RecordsScreen(
                modifier = Modifier.padding(paddingValues),
                permissionGranted = permissionGranted,
                notificationPermissionGranted = hasNotificationPermission,
                floatingBallRunning = floatingBallRunning,
                accessibilityScreenshotSupported = accessibilityScreenshotSupported,
                accessibilityScreenshotStatus = accessibilityScreenshotStatus,
                shizukuStatus = shizukuStatus,
                projectMediaAppOpsAllowed = projectMediaAppOpsAllowed,
                accessibilityPromptDismissed = accessibilityPromptDismissed,
                showFirstRunGuide = onboardingGuideState.shouldShowHomeGuide(
                    isOnHomeDestination = currentDestination == MainDestination.RECORDS
                ),
                searchQuery = searchQuery,
                snapshot = snapshot,
                recordsLoading = recordsLoading,
                onRequestPermission = onRequestPermission,
                onRequestNotificationPermission = onRequestNotificationPermission,
                onSetFloatingBallEnabled = onSetFloatingBallEnabled,
                onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                onOpenAppDetailsSettings = onOpenAppDetailsSettings,
                onDismissAccessibilityPrompt = onDismissAccessibilityPrompt,
                onDismissFirstRunGuide = {
                    onboardingGuideState = onboardingGuideState.markHomeGuideSeen()
                    onHomeOnboardingGuideSeen()
                },
                onDeleteHistory = { runRecordsMutation { onDeleteHistory(it) } },
                onToggleFavoriteHistory = { record ->
                    val willFavorite = !record.favorite
                    runRecordsMutation { onToggleFavoriteHistory(record) }
                    Toast.makeText(
                        context,
                        if (willFavorite) "已收藏，不会自动清理或被误删" else "已取消收藏",
                        Toast.LENGTH_SHORT
                    ).show()
                },
                onRestoreHistory = onRestoreHistory,
                onEditHistory = onEditHistory,
                onSaveHistoryToGallery = onSaveHistoryToGallery,
                onShareHistory = onShareHistory,
                onOpenDetail = { record -> selectedRecordId = record.id },
                selectionMode = isInSelectionMode,
                selectedRecordIds = selectedRecordIds,
                onEnterSelectionMode = { record ->
                    searchExpanded = false
                    selectionMode = true
                    selectedRecordIds = setOf(record.id)
                },
                onToggleSelectRecord = { record ->
                    selectedRecordIds = toggleRecordSelection(selectedRecordIds, record.id)
                },
                onVisibleRecordIdsChanged = { ids ->
                    visibleFilteredRecordIds = ids
                },
                onRequestBatchDelete = {
                    if (selectedRecordIds.isNotEmpty()) {
                        showBatchDeleteConfirm = true
                    }
                }
            )
        }
    }

    if (showBatchDeleteConfirm) {
        val targetRecords = snapshot.pinHistoryRecords.filter { it.id in selectedRecordIds }
        val deletableRecords = targetRecords.filterNot { it.favorite }
        val protectedCount = targetRecords.size - deletableRecords.size
        AlertDialog(
            onDismissRequest = { showBatchDeleteConfirm = false },
            title = { Text(if (deletableRecords.isEmpty()) "无法删除已收藏记录" else "批量删除记录") },
            text = {
                Text(
                    when {
                        deletableRecords.isEmpty() ->
                            "选中的 ${targetRecords.size} 条记录均已收藏，请先取消收藏后再删除。"
                        protectedCount > 0 ->
                            "确定删除选中的 ${deletableRecords.size} 条普通记录吗？（已自动保护 $protectedCount 条收藏记录，不会被删除）"
                        else ->
                            "确定删除选中的 ${deletableRecords.size} 条贴图记录吗？删除后无法恢复。"
                    }
                )
            },
            confirmButton = {
                if (deletableRecords.isNotEmpty()) {
                    Button(
                        onClick = {
                            showBatchDeleteConfirm = false
                            selectionMode = false
                            selectedRecordIds = emptySet()
                            runRecordsMutation { onDeleteHistories(deletableRecords) }
                        }
                    ) {
                        Text("删除")
                    }
                } else {
                    Button(onClick = { showBatchDeleteConfirm = false }) {
                        Text("知道了")
                    }
                }
            },
            dismissButton = {
                if (deletableRecords.isNotEmpty()) {
                    OutlinedButton(onClick = { showBatchDeleteConfirm = false }) {
                        Text("取消")
                    }
                }
            }
        )
    }

    startupUpdatePrompt?.let { available ->
        StartupUpdateDialog(
            currentVersionName = appVersionName,
            update = available,
            onUpdateNow = {
                startupUpdatePrompt = null
                val asset = available.apkAsset
                if (asset != null) {
                    downloadAndInstallUpdate(asset)
                } else {
                    onOpenReleasePage(available.releaseUrl)
                }
            },
            onLater = {
                startupUpdatePrompt = null
            },
            onIgnoreVersion = {
                startupUpdatePrompt = null
                ignoredUpdateVersionTag = available.latestVersionName
                onIgnoreUpdateVersion(available.latestVersionName)
            }
        )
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
                            progress = { progress },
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
                OutlinedButton(onClick = { cancelUpdateDownload() }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun StartupUpdateDialog(
    currentVersionName: String,
    update: AppUpdateResult.Available,
    onUpdateNow: () -> Unit,
    onLater: () -> Unit,
    onIgnoreVersion: () -> Unit
) {
    val tokens = rememberMainUiTokens()
    val sizeLabel = update.apkAsset?.sizeBytes?.takeIf { it > 0L }?.let(::formatFileSize)
    val metaLine = buildString {
        append("当前 v${currentVersionName.removePrefix("v")}")
        if (sizeLabel != null) {
            append(" · 安装包约 $sizeLabel")
        }
    }
    val formattedNotes = remember(update.releaseNotes) {
        formatReleaseNotesForDialog(update.releaseNotes)
    }

    AlertDialog(
        onDismissRequest = onLater,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "发现新版本 ${update.latestVersionName}",
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.palette.title
                )
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.palette.body
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = tokens.palette.surfaceMuted
                ) {
                    Text(
                        text = formattedNotes,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.palette.title
                    )
                }
                TextButton(
                    onClick = onIgnoreVersion,
                    modifier = Modifier.align(Alignment.Start)
                ) {
                    Text(
                        text = "跳过此版本",
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.palette.body
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onUpdateNow) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (update.apkAsset != null) "立即更新" else "前往发布页")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onLater) {
                Text("稍后再说")
            }
        }
    )
}
