package com.muding.android

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.ActivityCompat
import androidx.lifecycle.lifecycleScope
import com.muding.android.app.AppGraph
import com.muding.android.core.model.PinSourceType
import com.muding.android.data.image.UriBitmapDecoder
import com.muding.android.data.repository.AnnotationSessionRepository
import com.muding.android.data.repository.PinHistoryRepository
import com.muding.android.data.repository.RecentPinRepository
import com.muding.android.data.repository.RuntimeStorageRepository
import com.muding.android.data.settings.AppSettingsRepository
import com.muding.android.data.settings.FloatingBallSettings
import com.muding.android.data.settings.OnboardingGuideProgress
import com.muding.android.domain.usecase.AccessibilityScreenshotStatus
import com.muding.android.domain.usecase.AppMaintenanceCoordinator
import com.muding.android.domain.usecase.DiagnosticLogExporter
import com.muding.android.domain.usecase.FloatingBallAppearanceMode
import com.muding.android.domain.usecase.FloatingBallTheme
import com.muding.android.domain.usecase.PermissionHandler
import com.muding.android.domain.usecase.PinHistoryMetadata
import com.muding.android.domain.usecase.PinHistoryRecord
import com.muding.android.domain.usecase.RecordImageExporter
import com.muding.android.feature.floatingball.FloatingBallImageProcessor
import com.muding.android.feature.pin.creation.EditorLaunchRequest
import com.muding.android.feature.pin.creation.PinCreationCoordinator
import com.muding.android.feature.update.AppUpdateDownloader
import com.muding.android.feature.update.AppUpdateInstaller
import com.muding.android.feature.update.GitHubReleaseUpdateChecker
import com.muding.android.presentation.main.MainScreen
import com.muding.android.presentation.main.MainScreenSnapshot
import com.muding.android.presentation.main.PermissionSupportUiState
import com.muding.android.presentation.main.UpdateCheckUiState
import com.muding.android.presentation.main.buildDiagnosticLogContent
import com.muding.android.presentation.ocr.OcrResultActivity
import com.muding.android.presentation.source.FloatingBallImagePickerActivity
import com.muding.android.presentation.theme.MudingTheme
import com.muding.android.service.FloatingBallService
import com.muding.android.service.MudingAccessibilityService
import com.muding.android.service.ShizukuScreenshotController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity() {

    private lateinit var permissionHandler: PermissionHandler
    private lateinit var settingsRepository: AppSettingsRepository
    private lateinit var annotationSessionRepository: AnnotationSessionRepository
    private lateinit var pinHistoryRepository: PinHistoryRepository
    private lateinit var recentPinRepository: RecentPinRepository
    private lateinit var runtimeStorageRepository: RuntimeStorageRepository
    private lateinit var pinCreationCoordinator: PinCreationCoordinator
    private lateinit var appMaintenanceCoordinator: AppMaintenanceCoordinator
    private lateinit var floatingBallImageProcessor: FloatingBallImageProcessor
    private lateinit var updateChecker: GitHubReleaseUpdateChecker
    private lateinit var updateDownloader: AppUpdateDownloader
    private lateinit var updateInstaller: AppUpdateInstaller
    private lateinit var diagnosticLogExporter: DiagnosticLogExporter
    private lateinit var recordImageExporter: RecordImageExporter
    private var pendingUpdateInstallPath: String? = null
    private var cachedRuntimeStorage = com.muding.android.domain.usecase.RuntimeStorageSnapshot(
        screenshotsCacheBytes = 0L,
        pinnedCacheBytes = 0L,
        shareCacheBytes = 0L,
        importCacheBytes = 0L,
        textPinCacheBytes = 0L,
        annotationSessionBytes = 0L,
        pinHistoryBytes = 0L
    )

    private var hasOverlayPermission by mutableStateOf(false)
    private var hasNotificationPermission by mutableStateOf(true)
    private var accessibilityScreenshotStatus by mutableStateOf(AccessibilityScreenshotStatus.DISABLED)
    private var projectMediaAppOpsAllowed by mutableStateOf(false)
    private var accessibilityPromptDismissed by mutableStateOf(false)
    private var hasRequestedNotificationPermission = false
    private var recordsRefreshTick by mutableIntStateOf(0)
    private var recognizingHistoryText by mutableStateOf(false)
    private var floatingBallSettings by mutableStateOf(defaultFloatingBallSettings())
    private var onboardingGuideProgress by mutableStateOf(defaultOnboardingGuideProgress())

    private val floatingBallImagePickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            floatingBallSettings = settingsRepository.getFloatingBallSettings()
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted || permissionHandler.hasNotificationPermission()
        if (!hasNotificationPermission &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !ActivityCompat.shouldShowRequestPermissionRationale(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            )
        ) {
            permissionHandler.openNotificationSettings(this)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        permissionHandler = PermissionHandler(this)
        settingsRepository = AppGraph.appSettingsRepository(this)
        annotationSessionRepository = AppGraph.annotationSessionRepository(this)
        pinHistoryRepository = AppGraph.pinHistoryRepository(this)
        recentPinRepository = AppGraph.recentPinRepository(this)
        runtimeStorageRepository = AppGraph.runtimeStorageRepository(this)
        pinCreationCoordinator = AppGraph.pinCreationCoordinator(this)
        floatingBallImageProcessor = AppGraph.floatingBallImageProcessor(this)
        updateChecker = GitHubReleaseUpdateChecker()
        updateDownloader = AppUpdateDownloader(this)
        updateInstaller = AppUpdateInstaller(this)
        diagnosticLogExporter = DiagnosticLogExporter(this)
        recordImageExporter = RecordImageExporter(
            context = this,
            imageExportRepository = AppGraph.imageExportRepository(this)
        )
        appMaintenanceCoordinator = AppMaintenanceCoordinator(
            annotationSessionRepository = annotationSessionRepository,
            pinHistoryRepository = pinHistoryRepository,
            recentPinRepository = recentPinRepository,
            runtimeStorageRepository = runtimeStorageRepository,
            settingsRepository = settingsRepository,
            localTranslationModelResetter = AppGraph.localTranslationModelResetter()
        )
        val projectRecordSettings = settingsRepository.getProjectRecordSettings()
        floatingBallSettings = settingsRepository.getFloatingBallSettings()
        onboardingGuideProgress = settingsRepository.getOnboardingGuideProgress()
        val pinHistorySettings = settingsRepository.getPinHistorySettings()
        accessibilityPromptDismissed = settingsRepository.isAccessibilityPromptDismissed()
        ShizukuScreenshotController.ensureListenersRegistered()
        syncPermissionStates()

        setContent {
            val floatingBallRunning by FloatingBallService.isRunningFlow.collectAsState()
            val accessibilityServiceRunning by MudingAccessibilityService.isRunningFlow.collectAsState()
            val shizukuStatus by ShizukuScreenshotController.statusFlow.collectAsState()
            val effectiveAccessibilityStatus = if (accessibilityServiceRunning) {
                AccessibilityScreenshotStatus.RUNNING
            } else {
                accessibilityScreenshotStatus
            }
            MudingTheme {
                MainScreen(
                    hasOverlayPermission = hasOverlayPermission,
                    hasNotificationPermission = hasNotificationPermission,
                    floatingBallRunning = floatingBallRunning,
                    accessibilityScreenshotSupported = permissionHandler.supportsAccessibilityScreenshot(),
                    accessibilityScreenshotStatus = effectiveAccessibilityStatus,
                    shizukuStatus = shizukuStatus,
                    projectMediaAppOpsAllowed = projectMediaAppOpsAllowed,
                    accessibilityPromptDismissed = accessibilityPromptDismissed,
                    recordsRefreshTick = recordsRefreshTick,
                    initialAction = settingsRepository.getCaptureResultAction(),
                    initialFloatingBallClickAction = settingsRepository.getFloatingBallClickAction(),
                    initialScaleMode = settingsRepository.getPinScaleMode(),
                    initialMaxSessionCount = projectRecordSettings.maxSessionCount,
                    initialRetainDays = projectRecordSettings.retainDays,
                    initialPinShadowEnabled = settingsRepository.isPinShadowEnabledByDefault(),
                    initialPinCornerRadiusDp = settingsRepository.getDefaultPinCornerRadiusDp(),
                    initialFloatingBallSizeDp = floatingBallSettings.sizeDp,
                    initialFloatingBallOpacity = floatingBallSettings.opacity,
                    initialFloatingBallTheme = floatingBallSettings.theme,
                    initialFloatingBallAppearanceMode = floatingBallSettings.appearanceMode,
                    initialFloatingBallCustomImageUri = floatingBallSettings.customImageUri,
                    initialOnboardingGuideProgress = onboardingGuideProgress,
                    initialPinHistoryEnabled = pinHistorySettings.enabled,
                    initialMaxPinHistoryCount = pinHistorySettings.maxCount,
                    initialPinHistoryRetainDays = pinHistorySettings.retainDays,
                    initialSnapshot = MainScreenSnapshot.empty(),
                    appVersionName = appVersionName(),
                    onActionChanged = { action -> settingsRepository.setCaptureResultAction(action) },
                    onFloatingBallClickActionChanged = { action ->
                        settingsRepository.setFloatingBallClickAction(action)
                    },
                    onScaleModeChanged = { mode -> settingsRepository.setPinScaleMode(mode) },
                    onProjectRecordRetentionChanged = { count, days ->
                        settingsRepository.setMaxSessionCount(count)
                        settingsRepository.setRetainDays(days)
                        pruneRecords()
                    },
                    onDefaultPinShadowChanged = { enabled ->
                        settingsRepository.setPinShadowEnabledByDefault(enabled)
                    },
                    onDefaultPinCornerRadiusChanged = { radiusDp ->
                        settingsRepository.setDefaultPinCornerRadiusDp(radiusDp)
                    },
                    onFloatingBallSizeChanged = { size ->
                        settingsRepository.setFloatingBallSizeDp(size)
                        floatingBallSettings = floatingBallSettings.copy(sizeDp = size)
                        refreshFloatingBallAppearance()
                    },
                    onFloatingBallOpacityChanged = { opacity ->
                        settingsRepository.setFloatingBallOpacity(opacity)
                        floatingBallSettings = floatingBallSettings.copy(opacity = opacity)
                        refreshFloatingBallAppearance()
                    },
                    onFloatingBallThemeChanged = { theme ->
                        settingsRepository.setFloatingBallTheme(theme)
                        floatingBallSettings = floatingBallSettings.copy(theme = theme)
                        refreshFloatingBallAppearance()
                    },
                    onFloatingBallAppearanceCommitted = { mode, customImageUri ->
                        settingsRepository.setFloatingBallAppearanceMode(mode)
                        settingsRepository.setFloatingBallCustomImageUri(customImageUri)
                        if (mode == FloatingBallAppearanceMode.THEME && customImageUri == null) {
                            floatingBallImageProcessor.clearCurrentImage()
                        }
                        floatingBallSettings = floatingBallSettings.copy(
                            appearanceMode = mode,
                            customImageUri = customImageUri
                        )
                        refreshFloatingBallAppearance()
                    },
                    onChooseFloatingBallCustomImage = {
                        openFloatingBallImagePicker()
                    },
                    onHomeOnboardingGuideSeen = {
                        settingsRepository.setHomeOnboardingGuideSeen(true)
                        onboardingGuideProgress = onboardingGuideProgress.copy(hasSeenHomeGuide = true)
                    },
                    onPinHistoryEnabledChanged = { enabled ->
                        settingsRepository.setPinHistoryEnabled(enabled)
                    },
                    onPinHistoryRetentionChanged = { count, days ->
                        settingsRepository.setMaxPinHistoryCount(count)
                        settingsRepository.setPinHistoryRetainDays(days)
                        pruneRecords()
                    },
                    onClearWorkRecords = {
                        appMaintenanceCoordinator.clearWorkRecords()
                    },
                    onResetApplication = {
                        lifecycleScope.launch {
                            appMaintenanceCoordinator.resetApplication()
                            recreate()
                        }
                    },
                    onDeleteHistory = { record ->
                        pinHistoryRepository.delete(record.id)
                    },
                    onDeleteHistories = { records ->
                        records.forEach { record ->
                            pinHistoryRepository.delete(record.id)
                        }
                    },
                    onToggleFavoriteHistory = { record ->
                        pinHistoryRepository.setFavorite(record.id, !record.favorite)
                    },
                    onRestoreHistory = { record ->
                        lifecycleScope.launch {
                            val request = pinCreationCoordinator.createRequest(
                                source = pinCreationCoordinator.createImageSource(
                                    sourceType = PinSourceType.HISTORY_RESTORE,
                                    uri = record.imageUri
                                ),
                                annotationSessionId = record.annotationSessionId,
                                preferredHistoryMetadata = PinHistoryMetadata(
                                    displayName = record.displayName,
                                    textPreview = record.textPreview,
                                    widthPx = record.widthPx,
                                    heightPx = record.heightPx
                                ),
                                historyRecordId = record.id
                            )
                            pinCreationCoordinator.startPinOverlay(this@MainActivity, request)
                        }
                    },
                    onEditHistory = { record ->
                        pinCreationCoordinator.startEditor(
                            this,
                            EditorLaunchRequest(
                                imageUri = record.imageUri,
                                annotationSessionId = record.annotationSessionId,
                                historyRecordId = record.id
                            )
                        )
                    },
                    recognizingHistoryText = recognizingHistoryText,
                    onRecognizeHistoryText = { record ->
                        recognizeHistoryRecordText(record)
                    },
                    onSaveHistoryToGallery = { record ->
                        lifecycleScope.launch {
                            recordImageExporter.saveToGallery(record.imageUri)
                                .onSuccess {
                                    Toast.makeText(this@MainActivity, "已保存到相册", Toast.LENGTH_SHORT).show()
                                }
                                .onFailure { error ->
                                    Toast.makeText(
                                        this@MainActivity,
                                        "保存失败：${error.message ?: "请稍后重试"}",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                        }
                    },
                    onShareHistory = { record ->
                        lifecycleScope.launch {
                            recordImageExporter.shareImage(record.imageUri)
                                .onFailure { error ->
                                    Toast.makeText(
                                        this@MainActivity,
                                        "分享失败：${error.message ?: "请稍后重试"}",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                        }
                    },
                    onRefreshRecords = { includeStorageScan ->
                        pruneRecords()
                        buildSnapshot(includeStorageScan = includeStorageScan)
                    },
                    onCheckForUpdates = {
                        updateChecker.check(appVersionName())
                    },
                    initialLastAutoUpdateCheckAtMs = settingsRepository.getLastAutoUpdateCheckAtMs(),
                    initialIgnoredUpdateVersionTag = settingsRepository.getIgnoredUpdateVersionTag(),
                    onRecordAutoUpdateCheck = { timestampMs ->
                        settingsRepository.setLastAutoUpdateCheckAtMs(timestampMs)
                    },
                    onIgnoreUpdateVersion = { versionTag ->
                        settingsRepository.setIgnoredUpdateVersionTag(versionTag)
                    },
                    onDownloadUpdate = { asset, onProgress ->
                        updateDownloader.download(asset, onProgress)
                    },
                    onInstallUpdate = { filePath ->
                        installDownloadedUpdate(filePath)
                    },
                    onOpenReleasePage = { releaseUrl ->
                        openReleasePage(releaseUrl)
                    },
                    onOpenProjectPage = {
                        openExternalUrl(GitHubReleaseUpdateChecker.PROJECT_PAGE_URL)
                    },
                    onExportDiagnostics = { snapshot, permissionState, updateState ->
                        exportDiagnostics(
                            snapshot = snapshot,
                            permissionState = permissionState,
                            updateState = updateState
                        )
                    },
                    onRequestPermission = {
                        permissionHandler.requestOverlayPermission(this)
                    },
                    onRequestNotificationPermission = {
                        requestNotificationPermission()
                    },
                    onSetFloatingBallEnabled = { enabled ->
                        setFloatingBallEnabled(enabled)
                    },
                    onOpenAccessibilitySettings = {
                        openAccessibilitySettings()
                    },
                    onOpenAppDetailsSettings = {
                        openAppDetailsSettings()
                    },
                    onRequestShizukuPermission = {
                        requestShizukuPermission()
                    },
                    onDismissAccessibilityPrompt = {
                        accessibilityPromptDismissed = true
                        settingsRepository.setAccessibilityPromptDismissed(true)
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        syncPermissionStates()
        recordsRefreshTick++
        if (shouldAutoStartFloatingBall(hasOverlayPermission, settingsRepository.isFloatingBallEnabled())) {
            startFloatingBallService()
        }
        resumePendingUpdateInstallIfReady()
    }

    private fun syncPermissionStates() {
        hasOverlayPermission = permissionHandler.hasOverlayPermission()
        hasNotificationPermission = permissionHandler.hasNotificationPermission()
        accessibilityScreenshotStatus = permissionHandler.getAccessibilityScreenshotStatus()
        projectMediaAppOpsAllowed = permissionHandler.hasProjectMediaAppOpsAllowed()
        ShizukuScreenshotController.refreshStatus()
    }

    private fun requestShizukuPermission() {
        val requested = ShizukuScreenshotController.requestPermission()
        if (!requested) {
            Toast.makeText(this, "请先安装并启动 Shizuku 服务", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openAccessibilitySettings() {
        try {
            permissionHandler.openAccessibilitySettings(this)
        } catch (_: Exception) {
            Toast.makeText(this, "无法打开无障碍设置页", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openAppDetailsSettings() {
        try {
            permissionHandler.openAppDetailsSettings(this)
        } catch (_: Exception) {
            Toast.makeText(this, "无法打开应用详情页", Toast.LENGTH_SHORT).show()
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            hasNotificationPermission = true
            return
        }
        if (permissionHandler.hasNotificationPermission()) {
            hasNotificationPermission = true
            return
        }
        if (hasRequestedNotificationPermission &&
            !ActivityCompat.shouldShowRequestPermissionRationale(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            )
        ) {
            permissionHandler.openNotificationSettings(this)
            return
        }
        hasRequestedNotificationPermission = true
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun setFloatingBallEnabled(enabled: Boolean) {
        if (enabled && !permissionHandler.hasOverlayPermission()) {
            permissionHandler.requestOverlayPermission(this)
            return
        }
        settingsRepository.setFloatingBallEnabled(enabled)
        if (enabled) {
            startFloatingBallService()
        } else {
            stopService(Intent(this, FloatingBallService::class.java))
        }
    }

    private fun pruneRecords() {
        val projectRecordSettings = settingsRepository.getProjectRecordSettings()
        val pinHistorySettings = settingsRepository.getPinHistorySettings()
        annotationSessionRepository.prune(
            maxCount = projectRecordSettings.maxSessionCount,
            maxDays = projectRecordSettings.retainDays
        )
        pinHistoryRepository.prune(
            maxCount = pinHistorySettings.maxCount,
            maxDays = pinHistorySettings.retainDays
        )
    }

    private fun buildSnapshot(includeStorageScan: Boolean = false): MainScreenSnapshot {
        val storage = if (includeStorageScan) {
            runtimeStorageRepository.snapshot().also { cachedRuntimeStorage = it }
        } else {
            cachedRuntimeStorage
        }
        return MainScreenSnapshot(
            sessionFileCount = annotationSessionRepository.count(),
            recentClosedPinCount = recentPinRepository.count(),
            pinHistoryRecords = pinHistoryRepository.list(),
            runtimeStorage = storage
        )
    }

    private fun startFloatingBallService() {
        val intent = Intent(this, FloatingBallService::class.java)
        startService(intent)
    }

    private fun recognizeHistoryRecordText(record: PinHistoryRecord) {
        if (recognizingHistoryText) return
        val rawUri = record.imageUri.trim()
        if (rawUri.isEmpty()) {
            Toast.makeText(this, "图片不可用", Toast.LENGTH_SHORT).show()
            return
        }
        recognizingHistoryText = true
        lifecycleScope.launch {
            try {
                val bitmap = withContext(Dispatchers.IO) {
                    val parsed = Uri.parse(rawUri)
                    val uri = if (parsed.scheme.isNullOrBlank()) {
                        val file = File(rawUri)
                        if (file.exists()) Uri.fromFile(file) else null
                    } else {
                        parsed
                    } ?: return@withContext null
                    UriBitmapDecoder(contentResolver).decodeSampled(
                        uri = uri,
                        target = RecordImageExporter.exportDecodeTarget()
                    )
                }
                if (bitmap == null) {
                    Toast.makeText(this@MainActivity, "无法加载图片", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                val recognizedText = try {
                    AppGraph.ocrEngine().recognize(bitmap).normalizedText
                } finally {
                    if (!bitmap.isRecycled) {
                        bitmap.recycle()
                    }
                }
                if (recognizedText.isBlank()) {
                    Toast.makeText(this@MainActivity, "未识别到文字", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                startActivity(
                    Intent(this@MainActivity, OcrResultActivity::class.java).apply {
                        putExtra(OcrResultActivity.EXTRA_RECOGNIZED_TEXT, recognizedText)
                        putExtra(OcrResultActivity.EXTRA_FINISH_TO_BACKGROUND, false)
                        putExtra(OcrResultActivity.EXTRA_RESTORE_FLOATING_BALL, false)
                    }
                )
            } catch (e: Exception) {
                Toast.makeText(
                    this@MainActivity,
                    "识字失败：${e.message ?: "请稍后重试"}",
                    Toast.LENGTH_SHORT
                ).show()
            } finally {
                recognizingHistoryText = false
            }
        }
    }

    private fun openFloatingBallImagePicker() {
        floatingBallImagePickerLauncher.launch(
            Intent(this, FloatingBallImagePickerActivity::class.java)
        )
    }

    private fun openReleasePage(releaseUrl: String) {
        openExternalUrl(releaseUrl)
    }

    private fun openExternalUrl(url: String) {
        val normalizedUrl = url.trim()
        if (normalizedUrl.isBlank()) {
            Toast.makeText(this, "链接为空", Toast.LENGTH_SHORT).show()
            return
        }
        val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(normalizedUrl)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        try {
            startActivity(viewIntent)
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(Intent.createChooser(viewIntent, "打开链接"))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(this, "没有可打开链接的浏览器", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(this, "打开链接失败：${e.message ?: ""}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun installDownloadedUpdate(filePath: String) {
        val apkFile = File(filePath)
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            Toast.makeText(this, "安装包不可用，请重新下载", Toast.LENGTH_SHORT).show()
            return
        }
        if (!updateInstaller.canRequestPackageInstalls()) {
            pendingUpdateInstallPath = filePath
            Toast.makeText(this, "请允许幕钉安装未知应用，返回后会继续安装", Toast.LENGTH_LONG).show()
            try {
                startActivity(updateInstaller.createUnknownSourcesSettingsIntent())
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(this, "无法打开安装授权页面", Toast.LENGTH_SHORT).show()
            }
            return
        }
        try {
            startActivity(updateInstaller.createInstallIntent(apkFile))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "没有可处理 APK 安装的系统组件", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "打开安装包失败：${e.message ?: ""}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun resumePendingUpdateInstallIfReady() {
        val pendingPath = pendingUpdateInstallPath ?: return
        if (updateInstaller.canRequestPackageInstalls()) {
            pendingUpdateInstallPath = null
            installDownloadedUpdate(pendingPath)
        }
    }

    private fun exportDiagnostics(
        snapshot: MainScreenSnapshot,
        permissionState: PermissionSupportUiState,
        updateState: UpdateCheckUiState
    ) {
        try {
            val latestStorage = runtimeStorageRepository.snapshot().also { cachedRuntimeStorage = it }
            val content = buildDiagnosticLogContent(
                appVersionName = appVersionName(),
                permissionState = permissionState,
                updateState = updateState,
                snapshot = snapshot.copy(runtimeStorage = latestStorage),
                floatingBallRunning = FloatingBallService.isRunningFlow.value,
                floatingBallRuntimeSummary = FloatingBallService.describeRuntimeState()
            )
            diagnosticLogExporter.share(content)
        } catch (e: Exception) {
            Toast.makeText(this, "导出诊断日志失败：${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun appVersionName(): String {
        return runCatching {
            packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        }.getOrDefault("1.0.0").ifBlank { "1.0.0" }
    }

    private fun refreshFloatingBallAppearance() {
        if (!permissionHandler.hasOverlayPermission() || !FloatingBallService.isRunningFlow.value) {
            return
        }
        startService(
            Intent(this, FloatingBallService::class.java).apply {
                action = FloatingBallService.ACTION_REFRESH_FLOATING_BALL_APPEARANCE
            }
        )
    }

    @Deprecated("Overlay permission flow still uses onActivityResult")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == PermissionHandler.REQUEST_CODE_OVERLAY_PERMISSION) {
            syncPermissionStates()
            if (hasOverlayPermission) {
                settingsRepository.setFloatingBallEnabled(true)
                startFloatingBallService()
            }
        }
    }

    private companion object {
        fun defaultFloatingBallSettings(): FloatingBallSettings {
            return FloatingBallSettings(
                sizeDp = 46,
                opacity = 0.92f,
                theme = FloatingBallTheme.BLUE_PURPLE,
                lastPosition = null,
                appearanceMode = FloatingBallAppearanceMode.THEME,
                customImageUri = null
            )
        }

        fun defaultOnboardingGuideProgress(): OnboardingGuideProgress {
            return OnboardingGuideProgress(
                hasSeenHomeGuide = false,
                hasSeenFloatingBallHint = false,
                hasSeenPinOverlayHint = false,
                hasSeenEditorHint = false
            )
        }
    }
}

internal fun shouldAutoStartFloatingBall(
    hasOverlayPermission: Boolean,
    floatingBallEnabled: Boolean
): Boolean {
    return hasOverlayPermission && floatingBallEnabled
}
