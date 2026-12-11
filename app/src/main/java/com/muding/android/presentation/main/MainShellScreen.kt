package com.muding.android.presentation.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import com.muding.android.data.settings.OnboardingGuideProgress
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
    onRestoreHistory: (PinHistoryRecord) -> Unit,
    onEditHistory: (PinHistoryRecord) -> Unit,
    onSaveHistoryToGallery: (PinHistoryRecord) -> Unit,
    onShareHistory: (PinHistoryRecord) -> Unit,
    onRefreshRecords: () -> MainScreenSnapshot,
    onCheckForUpdates: suspend () -> AppUpdateResult,
    onDownloadUpdate: suspend (GitHubReleaseAsset, suspend (AppUpdateDownloadProgress) -> Unit) -> AppUpdateDownloadResult,
    onInstallUpdate: (String) -> Unit,
    onOpenReleasePage: (String) -> Unit,
    onOpenProjectPage: () -> Unit,
    onExportDiagnostics: (MainScreenSnapshot, PermissionSupportUiState, UpdateCheckUiState) -> Unit,
    onRequestPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onSetFloatingBallEnabled: (Boolean) -> Unit
) {
    var currentDestination by remember { mutableStateOf(MainDestination.RECORDS) }
    var currentSettingsSection by remember { mutableStateOf<SettingsSection?>(null) }
    var selectedRecordId by rememberSaveable { mutableStateOf<String?>(null) }
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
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
    val isPreview = LocalInspectionMode.current
    val tokens = rememberMainUiTokens()

    fun refreshRecordsAsync() {
        scope.launch {
            recordsLoading = true
            snapshot = withContext(Dispatchers.IO) { onRefreshRecords() }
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
        }
        if (selection.refreshRecords && !isPreview) {
            refreshRecordsAsync()
        }
    }

    fun runRecordsMutation(task: () -> Unit) {
        scope.launch {
            recordsLoading = true
            snapshot = withContext(Dispatchers.IO) {
                task()
                onRefreshRecords()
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

    LaunchedEffect(hasOverlayPermission, recordsRefreshTick) {
        permissionGranted = hasOverlayPermission
        if (!isPreview) {
            refreshRecordsAsync()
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

    BackHandler(enabled = isShowingDetail || isInSettings || searchExpanded) {
        when {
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
            if (!isInSettings && !isShowingDetail && searchExpanded) {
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
                                Icon(Icons.Default.ArrowBack, contentDescription = "返回")
                            }
                        }
                    },
                    actions = {
                        if (!isInSettings && !isShowingDetail) {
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
                onRestore = { onRestoreHistory(selectedRecord) },
                onEdit = { onEditHistory(selectedRecord) },
                onSaveToGallery = { onSaveHistoryToGallery(selectedRecord) },
                onShare = { onShareHistory(selectedRecord) },
                onDelete = {
                    runRecordsMutation { onDeleteHistory(selectedRecord) }
                    selectedRecordId = null
                }
            )

            isInSettings -> SettingsScreen(
                modifier = Modifier.padding(paddingValues),
                selectedSection = currentSettingsSection,
                permissionGranted = permissionGranted,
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
                permissionSupportUiState = permissionSupportUiState,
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
                    runRecordsMutation { onPinHistoryRetentionChanged(count, days) }
                },
                onProjectRecordRetentionChanged = { count, days ->
                    maxSessionCount = count
                    retainDays = days
                    runRecordsMutation { onProjectRecordRetentionChanged(count, days) }
                },
                onCheckForUpdates = { checkForUpdates() },
                onDownloadUpdate = { asset -> downloadAndInstallUpdate(asset) },
                onCancelUpdateDownload = { cancelUpdateDownload() },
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
                onRequestPermission = onRequestPermission,
                onClearWorkRecords = { runRecordsMutation { onClearWorkRecords() } },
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
                showFirstRunGuide = onboardingGuideState.shouldShowHomeGuide(
                    isOnHomeDestination = currentDestination == MainDestination.RECORDS
                ),
                searchQuery = searchQuery,
                snapshot = snapshot,
                recordsLoading = recordsLoading,
                onRequestPermission = onRequestPermission,
                onRequestNotificationPermission = onRequestNotificationPermission,
                onSetFloatingBallEnabled = onSetFloatingBallEnabled,
                onDismissFirstRunGuide = {
                    onboardingGuideState = onboardingGuideState.markHomeGuideSeen()
                    onHomeOnboardingGuideSeen()
                },
                onDeleteHistory = { runRecordsMutation { onDeleteHistory(it) } },
                onRestoreHistory = onRestoreHistory,
                onEditHistory = onEditHistory,
                onSaveHistoryToGallery = onSaveHistoryToGallery,
                onShareHistory = onShareHistory,
                onOpenDetail = { record -> selectedRecordId = record.id }
            )
        }
    }
}
