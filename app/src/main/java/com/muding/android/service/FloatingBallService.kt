package com.muding.android.service

import android.animation.ValueAnimator
import android.app.Activity
import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.Point
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.Toast
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.core.animation.doOnEnd
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.muding.android.MainActivity
import com.muding.android.R
import com.muding.android.app.AppGraph
import com.muding.android.core.model.PinSourceType
import com.muding.android.data.repository.RecentPinRepository
import com.muding.android.data.settings.AppSettingsRepository
import com.muding.android.data.settings.OnboardingGuideProgress
import com.muding.android.domain.usecase.CaptureResultAction
import com.muding.android.domain.usecase.DiagnosticEventLogger
import com.muding.android.domain.usecase.FloatingBallAppearanceMode
import com.muding.android.domain.usecase.FloatingBallClickAction
import com.muding.android.domain.usecase.FloatingBallTheme
import com.muding.android.domain.usecase.ScreenshotManager
import com.muding.android.feature.capture.BitmapCropper
import com.muding.android.feature.capture.CaptureDispatchRequest
import com.muding.android.feature.capture.CaptureFlowCoordinator
import com.muding.android.feature.onboarding.OnboardingGuideState
import com.muding.android.feature.ocr.OcrFlowCoordinator
import com.muding.android.presentation.bridge.ForegroundLaunchBridgeActivity
import com.muding.android.presentation.crop.CaptureCropOverlay
import com.muding.android.presentation.crop.CropOverlayAction
import com.muding.android.presentation.ocr.OcrResultActivity
import com.muding.android.presentation.source.ClipboardTextPinActivity
import com.muding.android.presentation.source.GalleryOcrActivity
import com.muding.android.presentation.source.GalleryPinActivity
import com.muding.android.presentation.theme.MudingTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class CaptureEntryMode {
    PIN,
    OCR,
    TRANSLATE
}

class FloatingBallService : Service(), LifecycleOwner, SavedStateRegistryOwner {

    private lateinit var windowManager: WindowManager
    private var floatingView: ComposeView? = null
    private var floatingBallParams: WindowManager.LayoutParams? = null
    private var floatingHintView: ComposeView? = null
    private var floatingHintParams: WindowManager.LayoutParams? = null
    private var floatingMenuView: ComposeView? = null
    private var floatingMenuParams: WindowManager.LayoutParams? = null
    private var floatingMenuDismissView: View? = null
    private var cropOverlayView: ComposeView? = null
    private var cropOverlayBitmap: Bitmap? = null
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val lifecycleRegistry = LifecycleRegistry(this)

    private lateinit var screenshotManager: ScreenshotManager
    private lateinit var settingsRepository: AppSettingsRepository
    private lateinit var recentPinRepository: RecentPinRepository
    private lateinit var captureFlowCoordinator: CaptureFlowCoordinator
    private lateinit var ocrFlowCoordinator: OcrFlowCoordinator

    private var snapAnimator: ValueAnimator? = null
    private var snapRunnable: Runnable? = null
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val projectionSessionTimeoutController = ProjectionSessionTimeoutController(
        timeoutMs = PROJECTION_IDLE_TIMEOUT_MS,
        scheduler = ProjectionSessionTimeoutController.Scheduler { delayMs, action ->
            val runnable = Runnable(action)
            mainHandler.postDelayed(runnable, delayMs)
            ProjectionSessionTimeoutController.Cancellable {
                mainHandler.removeCallbacks(runnable)
            }
        },
        onTimeout = {
            if (screenshotManager.hasActiveProjection()) {
                releaseProjectionSession()
            }
        }
    )
    private val floatingMenuExpanded = mutableStateOf(false)
    private val floatingBallHalfHidden = mutableStateOf(false)
    private val floatingBallX = mutableIntStateOf(0)
    private val floatingBallY = mutableIntStateOf(0)
    private val captureLaunchController = FloatingBallCaptureLaunchController()
    private var pendingCaptureMode: CaptureEntryMode = CaptureEntryMode.PIN
    private var projectionForegroundActive: Boolean = false
    private var activePermissionLaunchToken: Long = 0L
    private var permissionLaunchWatchdog: Runnable? = null
    private var onboardingGuideState = OnboardingGuideState.fromProgress(
        OnboardingGuideProgress(
            hasSeenHomeGuide = false,
            hasSeenFloatingBallHint = false,
            hasSeenPinOverlayHint = false,
            hasSeenEditorHint = false
        )
    )

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    override val savedStateRegistry = savedStateRegistryController.savedStateRegistry

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED

        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        screenshotManager = ScreenshotManager(this)
        settingsRepository = AppGraph.appSettingsRepository(this)
        recentPinRepository = AppGraph.recentPinRepository(this)
        captureFlowCoordinator = AppGraph.captureFlowCoordinator(this)
        ocrFlowCoordinator = AppGraph.ocrFlowCoordinator(this)
        onboardingGuideState = OnboardingGuideState.fromProgress(settingsRepository.getOnboardingGuideProgress())

        if (settingsRepository.isFloatingBallEnabled()) {
            showFloatingBall()
        }
        ShizukuScreenshotController.ensureListenersRegistered()
        activeInstance = this
        _isRunningFlow.value = floatingView != null
        DiagnosticEventLogger.record(DIAG_TAG, "onCreate: floatingViewAttached=${floatingView != null}")

        lifecycleRegistry.currentState = Lifecycle.State.STARTED
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_REFRESH_FLOATING_BALL_APPEARANCE -> {
                if (settingsRepository.isFloatingBallEnabled()) {
                    recreateFloatingBall()
                }
            }

            ACTION_RESTORE_FLOATING_BALL_VISIBILITY -> {
                restoreFloatingBall()
            }

            ACTION_TRIGGER_QUICK_TILE_CAPTURE -> {
                val delayMs = intent.getLongExtra(EXTRA_CAPTURE_DELAY_MS, 360L).coerceIn(0L, 1_500L)
                DiagnosticEventLogger.record(DIAG_TAG, "quickTile capture requested (delayMs=$delayMs, hasBall=${floatingView != null})")
                mainHandler.postDelayed({ startStandardScreenshot() }, delayMs)
            }

            ACTION_START_SCREENSHOT -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val resultData = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }
                val captureAfterPermission =
                    intent.getBooleanExtra(EXTRA_CAPTURE_AFTER_PERMISSION, false)
                handleScreenshotPermissionResult(
                    resultCode = resultCode,
                    resultData = resultData,
                    captureAfterPermission = captureAfterPermission
                )
            }

            null -> {
                if (floatingView == null && settingsRepository.isFloatingBallEnabled()) {
                    showFloatingBall()
                    _isRunningFlow.value = floatingView != null
                }
            }
        }
        return START_STICKY
    }

    internal fun handleScreenshotPermissionResult(
        resultCode: Int,
        resultData: Intent?,
        captureAfterPermission: Boolean
    ) {
        cancelPermissionLaunchWatchdog()
        DiagnosticEventLogger.record(
            DIAG_TAG,
            "handlePermissionResult: resultCode=$resultCode, hasData=${resultData != null}, captureAfterPermission=$captureAfterPermission"
        )
        if (resultCode == Activity.RESULT_OK && resultData != null) {
            val captureDecision = if (captureAfterPermission) {
                when (val decision = captureLaunchController.onPermissionGranted()) {
                    is FloatingBallCaptureLaunchController.Decision.StartCapture -> decision
                    else -> FloatingBallCaptureLaunchController.Decision.StartCapture(
                        startDelayMs = 550L,
                        dropFirstFrame = false
                    )
                }
            } else {
                FloatingBallCaptureLaunchController.Decision.StartCapture(
                    startDelayMs = 0L,
                    dropFirstFrame = false
                )
            }
            floatingView?.visibility = View.GONE
            createNotificationChannel()
            try {
                startForeground(
                    NOTIFICATION_ID,
                    createNotification(),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                )
                projectionForegroundActive = true
                screenshotManager.initMediaProjection(resultCode, resultData)
                projectionSessionTimeoutController.startSession()
                DiagnosticEventLogger.record(DIAG_TAG, "MediaProjection initialized, starting capture")
                captureAndShowCropOverlay(
                    startDelayMs = captureDecision.startDelayMs,
                    dropFirstFrame = captureDecision.dropFirstFrame
                )
            } catch (e: Exception) {
                e.printStackTrace()
                DiagnosticEventLogger.record(
                    DIAG_TAG,
                    "initMediaProjection failed: ${e.javaClass.simpleName}: ${e.message}"
                )
                pendingCaptureMode = CaptureEntryMode.PIN
                captureLaunchController.onCaptureFailed()
                releaseProjectionSession()
                restoreFloatingBall()
            }
        } else {
            pendingCaptureMode = CaptureEntryMode.PIN
            captureLaunchController.onPermissionDenied()
            floatingView?.visibility = View.VISIBLE
            DiagnosticEventLogger.record(DIAG_TAG, "Permission denied/canceled -> unlocked controller")
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun showFloatingBall() {
        val appearance = loadFloatingBallAppearance()
        floatingMenuExpanded.value = false
        val shouldResolveInitialPosition = floatingBallParams == null
        val params = floatingBallParams ?: WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
        if (shouldResolveInitialPosition) {
            val screenSize = currentScreenSize()
            val startPoint = FloatingBallInitialPositioning.resolve(
                screenWidth = screenSize.x,
                screenHeight = screenSize.y,
                ballSizePx = appearance.dragBoundPx,
                savedPosition = settingsRepository.getFloatingBallSettings().lastPosition
            )
            floatingBallX.intValue = startPoint.x
            floatingBallY.intValue = startPoint.y
            params.x = startPoint.x
            params.y = startPoint.y
        } else {
            params.x = floatingBallX.intValue
            params.y = floatingBallY.intValue
        }
        floatingBallParams = params

        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@FloatingBallService)
            setViewTreeSavedStateRegistryOwner(this@FloatingBallService)
            setContent {
                MudingTheme {
                    FloatingBallContent(
                        appearance = appearance,
                        isExpanded = floatingMenuExpanded.value,
                        isHalfHidden = floatingBallHalfHidden.value,
                        onExpandedChange = { setFloatingMenuExpanded(it) },
                        onClickAction = { startConfiguredClickAction() },
                        onInteraction = { markFloatingBallHintSeen() },
                        onPositionChange = { dx, dy ->
                            cancelSnap()
                            floatingBallHalfHidden.value = false
                            val size = currentScreenSize()

                            val nextX = (floatingBallX.intValue + dx.roundToInt())
                                .coerceIn(0, (size.x - appearance.dragBoundPx).coerceAtLeast(0))
                            val nextY = (floatingBallY.intValue + dy.roundToInt())
                                .coerceIn(0, (size.y - appearance.dragBoundPx).coerceAtLeast(0))
                            floatingBallX.intValue = nextX
                            floatingBallY.intValue = nextY
                            updateFloatingHintPosition()

                            if (floatingMenuExpanded.value) {
                                return@FloatingBallContent
                            }

                            params.x = nextX
                            params.y = nextY

                            try {
                                windowManager.updateViewLayout(this, params)
                            } catch (_: Exception) {
                            }
                        },
                        onDragEnd = {
                            persistFloatingBallPosition()
                            scheduleSnapToEdge(params)
                        }
                    )
                }
            }
        }
        floatingView = view

        try {
            windowManager.addView(view, params)
            view.post {
                showFloatingHintIfNeeded()
                scheduleSnapToEdge(params)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun recreateFloatingBall() {
        cancelSnap()
        setFloatingMenuExpanded(false)
        floatingView?.let {
            try {
                windowManager.removeViewImmediate(it)
            } catch (_: Exception) {
                try {
                    windowManager.removeView(it)
                } catch (_: Exception) {
                }
            }
        }
        floatingView = null
        dismissFloatingHint()
        showFloatingBall()
    }

    private fun loadFloatingBallAppearance(): FloatingBallAppearance {
        val density = resources.displayMetrics.density
        val floatingBallSettings = settingsRepository.getFloatingBallSettings()
        val sizeDp = floatingBallSettings.sizeDp
        return FloatingBallAppearance(
            sizeDp = sizeDp,
            opacity = floatingBallSettings.opacity,
            iconSizeDp = (sizeDp * 0.52f).roundToInt().coerceIn(24, 42),
            dragBoundPx = (sizeDp * density).roundToInt(),
            theme = floatingBallSettings.theme,
            appearanceMode = floatingBallSettings.appearanceMode,
            customImageUri = floatingBallSettings.customImageUri
        )
    }

    private fun handleScreenshot() {
        setFloatingMenuExpanded(false)
        val engine = CaptureEngineSelector.resolve(
            sdkInt = Build.VERSION.SDK_INT,
            accessibilityServiceRunning = MudingAccessibilityService.isRunning,
            shizukuReady = ShizukuScreenshotController.isReady()
        )
        when (engine) {
            CaptureEngine.SHIZUKU -> handleShizukuScreenshot()
            CaptureEngine.ACCESSIBILITY -> handleAccessibilityScreenshot()
            CaptureEngine.MEDIA_PROJECTION -> handleMediaProjectionScreenshot()
        }
    }

    private fun handleShizukuScreenshot() {
        val decision = captureLaunchController.requestCapture(hasActiveProjection = true)
        if (decision is FloatingBallCaptureLaunchController.Decision.Ignore) {
            DiagnosticEventLogger.record(
                DIAG_TAG,
                "handleShizukuScreenshot IGNORED (pendingLaunch=true, mode=$pendingCaptureMode)"
            )
            return
        }
        DiagnosticEventLogger.record(
            DIAG_TAG,
            "starting shizuku capture (mode=$pendingCaptureMode)"
        )
        floatingView?.visibility = View.GONE
        lifecycleScope.launch {
            kotlinx.coroutines.delay(ACCESSIBILITY_HIDE_BALL_DELAY_MS)
            when (val result = ShizukuScreenshotController.captureScreen(this@FloatingBallService)) {
                is ShizukuCaptureResult.Success -> {
                    DiagnosticEventLogger.record(
                        DIAG_TAG,
                        "shizuku capture succeeded (${result.bitmap.width}x${result.bitmap.height})"
                    )
                    showCropOverlay(result.bitmap)
                    captureLaunchController.onCaptureUiShown()
                }

                ShizukuCaptureResult.Unavailable,
                is ShizukuCaptureResult.Failed -> {
                    val reason = (result as? ShizukuCaptureResult.Failed)?.message ?: "shizuku unavailable"
                    DiagnosticEventLogger.record(
                        DIAG_TAG,
                        "shizuku capture fallback: $reason"
                    )
                    captureLaunchController.onCaptureFailed()
                    if (MudingAccessibilityService.isRunning) {
                        handleAccessibilityScreenshot()
                    } else {
                        handleMediaProjectionScreenshot()
                    }
                }
            }
        }
    }

    private fun handleAccessibilityScreenshot() {
        val decision = captureLaunchController.requestCapture(hasActiveProjection = true)
        if (decision is FloatingBallCaptureLaunchController.Decision.Ignore) {
            DiagnosticEventLogger.record(
                DIAG_TAG,
                "handleAccessibilityScreenshot IGNORED (pendingLaunch=true, mode=$pendingCaptureMode)"
            )
            return
        }
        DiagnosticEventLogger.record(
            DIAG_TAG,
            "starting accessibility capture (mode=$pendingCaptureMode)"
        )
        floatingView?.visibility = View.GONE
        lifecycleScope.launch {
            kotlinx.coroutines.delay(ACCESSIBILITY_HIDE_BALL_DELAY_MS)
            when (val result = MudingAccessibilityService.captureScreen()) {
                is AccessibilityCaptureResult.Success -> {
                    DiagnosticEventLogger.record(
                        DIAG_TAG,
                        "accessibility capture succeeded (${result.bitmap.width}x${result.bitmap.height})"
                    )
                    showCropOverlay(result.bitmap)
                    captureLaunchController.onCaptureUiShown()
                }

                AccessibilityCaptureResult.RateLimited -> {
                    DiagnosticEventLogger.record(DIAG_TAG, "accessibility capture rate-limited")
                    pendingCaptureMode = CaptureEntryMode.PIN
                    captureLaunchController.onCaptureFailed()
                    restoreFloatingBall()
                    Toast.makeText(
                        this@FloatingBallService,
                        "截图太频繁，请稍等 1 秒",
                        Toast.LENGTH_SHORT
                    ).show()
                }

                AccessibilityCaptureResult.Unavailable,
                is AccessibilityCaptureResult.Failed -> {
                    val reason = (result as? AccessibilityCaptureResult.Failed)?.message ?: "service unavailable"
                    DiagnosticEventLogger.record(
                        DIAG_TAG,
                        "accessibility capture fallback to MediaProjection: $reason"
                    )
                    captureLaunchController.onCaptureFailed()
                    handleMediaProjectionScreenshot()
                }
            }
        }
    }

    private fun handleMediaProjectionScreenshot() {
        val hasProjection = screenshotManager.hasActiveProjection()
        val wasPending = captureLaunchController.hasPendingLaunch()
        when (val decision = captureLaunchController.requestCapture(hasProjection)) {
            FloatingBallCaptureLaunchController.Decision.Ignore -> {
                DiagnosticEventLogger.record(
                    DIAG_TAG,
                    "handleScreenshot IGNORED (wasPending=$wasPending, hasProjection=$hasProjection, mode=$pendingCaptureMode)"
                )
                return
            }

            FloatingBallCaptureLaunchController.Decision.RequestPermission -> {
                cancelPermissionLaunchWatchdog()
                val token = System.currentTimeMillis()
                activePermissionLaunchToken = token
                val intent = Intent(this, ScreenshotPermissionActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TASK or
                            Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS or
                            Intent.FLAG_ACTIVITY_NO_ANIMATION
                    )
                    putExtra(ScreenshotPermissionActivity.EXTRA_LAUNCH_TOKEN, token)
                }
                DiagnosticEventLogger.record(
                    DIAG_TAG,
                    "requesting permission activity (token=$token, mode=$pendingCaptureMode)"
                )
                val launched = launchActivityFromOverlay(
                    intent = intent,
                    requestCode = REQUEST_CODE_SCREENSHOT_PERMISSION,
                    label = "ScreenshotPermissionActivity"
                )
                if (!launched) {
                    activePermissionLaunchToken = 0L
                    pendingCaptureMode = CaptureEntryMode.PIN
                    captureLaunchController.onCaptureFailed()
                    restoreFloatingBall()
                    return
                }
                schedulePermissionLaunchWatchdog(token)
            }

            is FloatingBallCaptureLaunchController.Decision.StartCapture -> {
                DiagnosticEventLogger.record(
                    DIAG_TAG,
                    "starting direct capture with active projection (mode=$pendingCaptureMode, delay=${decision.startDelayMs})"
                )
                projectionSessionTimeoutController.recordActivity()
                floatingView?.visibility = View.GONE
                captureAndShowCropOverlay(
                    startDelayMs = decision.startDelayMs,
                    dropFirstFrame = decision.dropFirstFrame
                )
            }
        }
    }

    private fun launchActivityFromOverlay(
        intent: Intent,
        requestCode: Int,
        label: String
    ): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntentResult = runCatching {
                val options = ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    )
                    .toBundle()
                val pendingIntent = PendingIntent.getActivity(
                    this,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                pendingIntent.send(this, 0, null, null, null, null, options)
            }
            if (pendingIntentResult.isSuccess) {
                DiagnosticEventLogger.record(DIAG_TAG, "launched $label via API34+ BAL PendingIntent")
                return true
            }
            DiagnosticEventLogger.record(
                DIAG_TAG,
                "PendingIntent launch for $label failed (${pendingIntentResult.exceptionOrNull()?.message}), falling back to startActivity"
            )
        }
        return try {
            startActivity(intent)
            DiagnosticEventLogger.record(DIAG_TAG, "launched $label via startActivity")
            true
        } catch (e: Exception) {
            e.printStackTrace()
            DiagnosticEventLogger.record(
                DIAG_TAG,
                "startActivity($label) threw ${e.javaClass.simpleName}: ${e.message}"
            )
            false
        }
    }

    private fun schedulePermissionLaunchWatchdog(token: Long) {
        val watchdog = Runnable {
            if (activePermissionLaunchToken != token) {
                return@Runnable
            }
            activePermissionLaunchToken = 0L
            permissionLaunchWatchdog = null
            pendingCaptureMode = CaptureEntryMode.PIN
            captureLaunchController.onCaptureFailed()
            restoreFloatingBall()
            DiagnosticEventLogger.record(
                DIAG_TAG,
                "WATCHDOG_TIMEOUT: ScreenshotPermissionActivity did not reach onCreate within ${PERMISSION_LAUNCH_WATCHDOG_MS}ms (token=$token). Blocked by system/ROM background activity policy."
            )
            Toast.makeText(
                this,
                "截图授权弹窗被系统拦截，请在系统设置开启幕钉「后台弹出界面」权限",
                Toast.LENGTH_LONG
            ).show()
        }
        permissionLaunchWatchdog = watchdog
        mainHandler.postDelayed(watchdog, PERMISSION_LAUNCH_WATCHDOG_MS)
    }

    private fun cancelPermissionLaunchWatchdog() {
        activePermissionLaunchToken = 0L
        permissionLaunchWatchdog?.let { mainHandler.removeCallbacks(it) }
        permissionLaunchWatchdog = null
    }

    private fun onPermissionActivityCreatedInternal(token: Long) {
        if (token == 0L || activePermissionLaunchToken == token) {
            cancelPermissionLaunchWatchdog()
        }
        DiagnosticEventLogger.record(DIAG_TAG, "PermissionActivity onCreate confirmed (token=$token)")
    }

    private fun startStandardScreenshot() {
        pendingCaptureMode = CaptureEntryMode.PIN
        handleScreenshot()
    }

    private fun startScreenshotOcr() {
        pendingCaptureMode = CaptureEntryMode.OCR
        handleScreenshot()
    }

    private fun startScreenshotTranslation() {
        pendingCaptureMode = CaptureEntryMode.TRANSLATE
        handleScreenshot()
    }

    private fun startConfiguredClickAction() {
        val action = settingsRepository.getFloatingBallClickAction()
        DiagnosticEventLogger.record(DIAG_TAG, "ballClick -> action=$action")
        when (action) {
            FloatingBallClickAction.SCREENSHOT -> startStandardScreenshot()
            FloatingBallClickAction.OCR -> startScreenshotOcr()
            FloatingBallClickAction.TRANSLATE -> startScreenshotTranslation()
            FloatingBallClickAction.GALLERY_PIN -> openGalleryPicker()
            FloatingBallClickAction.CLIPBOARD_TEXT_PIN -> openClipboardTextPin()
        }
    }

    private fun openGalleryPicker() {
        setFloatingMenuExpanded(false)
        floatingView?.visibility = View.GONE
        startActivity(
            Intent(this, GalleryPinActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION
                )
                putExtra(GalleryPinActivity.EXTRA_FINISH_TO_BACKGROUND, true)
                putExtra(GalleryPinActivity.EXTRA_RESTORE_FLOATING_BALL, true)
            }
        )
    }

    private fun openGalleryOcr() {
        setFloatingMenuExpanded(false)
        floatingView?.visibility = View.GONE
        startActivity(
            Intent(this, GalleryOcrActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION
                )
                putExtra(GalleryOcrActivity.EXTRA_FINISH_TO_BACKGROUND, true)
                putExtra(GalleryOcrActivity.EXTRA_RESTORE_FLOATING_BALL, true)
            }
        )
    }

    private fun openClipboardTextPin() {
        setFloatingMenuExpanded(false)
        floatingView?.visibility = View.GONE
        startActivity(
            Intent(this, ClipboardTextPinActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION
                )
                putExtra(ClipboardTextPinActivity.EXTRA_FINISH_TO_BACKGROUND, true)
                putExtra(ClipboardTextPinActivity.EXTRA_RESTORE_FLOATING_BALL, true)
            }
        )
    }

    private fun captureAndShowCropOverlay(
        startDelayMs: Long,
        dropFirstFrame: Boolean
    ) {
        lifecycleScope.launch {
            try {
                val bitmap = screenshotManager.captureScreen(
                    startDelayMs = startDelayMs,
                    dropFirstFrame = dropFirstFrame
                )
                DiagnosticEventLogger.record(
                    DIAG_TAG,
                    "captureScreen succeeded (${bitmap.width}x${bitmap.height})"
                )
                showCropOverlay(bitmap)
                captureLaunchController.onCaptureUiShown()
                projectionSessionTimeoutController.recordActivity()
            } catch (e: Exception) {
                e.printStackTrace()
                DiagnosticEventLogger.record(
                    DIAG_TAG,
                    "captureScreen failed: ${e.javaClass.simpleName}: ${e.message}"
                )
                pendingCaptureMode = CaptureEntryMode.PIN
                captureLaunchController.onCaptureFailed()
                releaseProjectionSession()
                restoreFloatingBall()
            }
        }
    }

    private fun showCropOverlay(bitmap: Bitmap) {
        dismissCropOverlay(recycleBitmap = true, restoreFloatingBall = false)
        cropOverlayBitmap = bitmap
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
        }

        cropOverlayView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@FloatingBallService)
            setViewTreeSavedStateRegistryOwner(this@FloatingBallService)
            setContent {
                MudingTheme {
                    CaptureCropOverlay(
                        bitmap = bitmap,
                        onCancel = {
                            pendingCaptureMode = CaptureEntryMode.PIN
                            dismissCropOverlay(recycleBitmap = true, restoreFloatingBall = true)
                        },
                        onConfirm = { cropRect ->
                            completeCaptureSelection(cropRect)
                        },
                        showMultiActionBar = true,
                        onActionSelected = { action, cropRect ->
                            completeCaptureAction(action, cropRect)
                        }
                    )
                }
            }
        }

        try {
            windowManager.addView(cropOverlayView, params)
        } catch (e: Exception) {
            e.printStackTrace()
            dismissCropOverlay(recycleBitmap = true, restoreFloatingBall = true)
        }
    }

    private fun completeCaptureSelection(cropRectInBitmap: Rect) {
        when (pendingCaptureMode) {
            CaptureEntryMode.PIN -> cropAndContinue(cropRectInBitmap)
            CaptureEntryMode.OCR -> ocrAndContinue(cropRectInBitmap, autoTranslate = false)
            CaptureEntryMode.TRANSLATE -> ocrAndContinue(cropRectInBitmap, autoTranslate = true)
        }
    }

    private fun completeCaptureAction(action: CropOverlayAction, cropRectInBitmap: Rect) {
        when (action) {
            CropOverlayAction.PIN -> cropAndContinue(
                cropRectInBitmap = cropRectInBitmap,
                forcedResultAction = CaptureResultAction.PIN_DIRECTLY
            )
            CropOverlayAction.EDIT -> cropAndContinue(
                cropRectInBitmap = cropRectInBitmap,
                forcedResultAction = CaptureResultAction.OPEN_EDITOR
            )
            CropOverlayAction.OCR -> ocrAndContinue(
                cropRectInBitmap = cropRectInBitmap,
                autoTranslate = pendingCaptureMode == CaptureEntryMode.TRANSLATE
            )
            CropOverlayAction.SAVE -> saveCropToGallery(cropRectInBitmap)
        }
    }

    private fun saveCropToGallery(cropRectInBitmap: Rect) {
        val bitmap = cropOverlayBitmap ?: return
        lifecycleScope.launch {
            try {
                val cropped = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    BitmapCropper().crop(bitmap, cropRectInBitmap)
                }
                val saved = try {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        AppGraph.imageExportRepository(this@FloatingBallService).saveToGallery(cropped)
                    }
                } finally {
                    cropped.recycle()
                }
                Toast.makeText(
                    this@FloatingBallService,
                    if (saved != null) "已保存到相册" else "保存失败",
                    Toast.LENGTH_SHORT
                ).show()
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(
                    this@FloatingBallService,
                    "保存失败：${e.message ?: "请重试"}",
                    Toast.LENGTH_SHORT
                ).show()
            } finally {
                pendingCaptureMode = CaptureEntryMode.PIN
                dismissCropOverlay(recycleBitmap = true, restoreFloatingBall = true)
            }
        }
    }

    private fun cropAndContinue(
        cropRectInBitmap: Rect,
        forcedResultAction: CaptureResultAction? = null
    ) {
        val bitmap = cropOverlayBitmap ?: return
        lifecycleScope.launch {
            try {
                val preparedResult = captureFlowCoordinator.prepareCaptureResult(
                    bitmap = bitmap,
                    cropRectInBitmap = cropRectInBitmap,
                    request = CaptureDispatchRequest(
                        sourceType = PinSourceType.SCREENSHOT,
                        forcedResultAction = forcedResultAction,
                        launchEditorInNewTask = true
                    )
                )

                val launchBeforeDismiss =
                    preparedResult.resolvedAction == CaptureResultAction.OPEN_EDITOR
                if (launchBeforeDismiss) {
                    captureFlowCoordinator.dispatchPreparedResult(this@FloatingBallService, preparedResult)
                }
                dismissCropOverlay(recycleBitmap = true, restoreFloatingBall = false)
                if (!launchBeforeDismiss) {
                    captureFlowCoordinator.dispatchPreparedResult(this@FloatingBallService, preparedResult)
                }
                restoreFloatingBall()
            } catch (e: Exception) {
                e.printStackTrace()
                dismissCropOverlay(recycleBitmap = true, restoreFloatingBall = true)
            } finally {
                pendingCaptureMode = CaptureEntryMode.PIN
            }
        }
    }

    private fun ocrAndContinue(cropRectInBitmap: Rect, autoTranslate: Boolean) {
        val bitmap = cropOverlayBitmap ?: return
        lifecycleScope.launch {
            try {
                val preparedResult = ocrFlowCoordinator.prepareTextPin(
                    bitmap = bitmap,
                    cropRectInBitmap = cropRectInBitmap
                )
                startActivity(
                    ForegroundLaunchBridgeActivity.createIntent(
                        context = this@FloatingBallService,
                        targetIntent = Intent(this@FloatingBallService, OcrResultActivity::class.java).apply {
                            putExtra(OcrResultActivity.EXTRA_RECOGNIZED_TEXT, preparedResult.recognizedText)
                            putExtra(OcrResultActivity.EXTRA_FINISH_TO_BACKGROUND, true)
                            putExtra(OcrResultActivity.EXTRA_RESTORE_FLOATING_BALL, true)
                            putExtra(OcrResultActivity.EXTRA_AUTO_TRANSLATE, autoTranslate)
                        }
                    )
                )
                dismissCropOverlay(recycleBitmap = true, restoreFloatingBall = false)
            } catch (e: Exception) {
                Toast.makeText(
                    this@FloatingBallService,
                    "OCR failed: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
                dismissCropOverlay(recycleBitmap = true, restoreFloatingBall = true)
            } finally {
                pendingCaptureMode = CaptureEntryMode.PIN
            }
        }
    }

    private fun dismissCropOverlay(recycleBitmap: Boolean, restoreFloatingBall: Boolean) {
        cropOverlayView?.let {
            try {
                windowManager.removeViewImmediate(it)
            } catch (_: Exception) {
                try {
                    windowManager.removeView(it)
                } catch (_: Exception) {
                }
            }
        }
        cropOverlayView = null
        if (recycleBitmap) {
            cropOverlayBitmap?.recycle()
            cropOverlayBitmap = null
        }
        if (restoreFloatingBall) {
            restoreFloatingBall()
        }
    }

    private fun restoreFloatingBall() {
        mainHandler.post {
            if (screenshotManager.hasActiveProjection()) {
                projectionSessionTimeoutController.recordActivity()
            }
            setFloatingMenuExpanded(false)
            floatingBallHalfHidden.value = false
            val currentBallView = floatingView ?: return@post
            currentBallView.visibility = View.VISIBLE
            floatingBallParams?.let { params ->
                val size = currentScreenSize()
                val maxVisibleX = (size.x - loadFloatingBallAppearance().dragBoundPx).coerceAtLeast(0)
                val visibleX = floatingBallX.intValue.coerceIn(0, maxVisibleX)
                floatingBallX.intValue = visibleX
                params.x = visibleX
                params.y = floatingBallY.intValue
                try {
                    windowManager.updateViewLayout(currentBallView, params)
                } catch (_: Exception) {
                }
                scheduleSnapToEdge(params)
            }
        }
    }

    private fun releaseProjectionSession() {
        projectionSessionTimeoutController.clearSession()
        try {
            screenshotManager.release()
        } catch (_: Exception) {
        }
        if (projectionForegroundActive) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            projectionForegroundActive = false
        }
    }

    private fun openPinManager() {
        setFloatingMenuExpanded(false)
        startService(
            Intent(this, PinOverlayService::class.java).apply {
                action = PinOverlayService.ACTION_OPEN_MANAGER
            }
        )
    }

    private fun openSettings() {
        setFloatingMenuExpanded(false)
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        }
        launchActivityFromOverlay(
            intent = intent,
            requestCode = REQUEST_CODE_OPEN_MAIN,
            label = "MainActivity"
        )
    }

    private fun showFloatingHintIfNeeded() {
        if (!onboardingGuideState.shouldShowFloatingBallHint() || floatingHintView != null) {
            return
        }
        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@FloatingBallService)
            setViewTreeSavedStateRegistryOwner(this@FloatingBallService)
            setContent {
                MudingTheme {
                    UsageHintBubble(
                        headline = "悬浮球提示",
                        messages = listOf("长按这里，打开截图 / 识字 / 贴图管理"),
                        onDismiss = { markFloatingBallHintSeen() }
                    )
                }
            }
        }
        val params = createOverlayLayoutParams(
            width = WindowManager.LayoutParams.WRAP_CONTENT,
            height = WindowManager.LayoutParams.WRAP_CONTENT,
            flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        )
        floatingHintView = view
        floatingHintParams = params
        try {
            windowManager.addView(view, params)
            view.post { updateFloatingHintPosition() }
        } catch (_: Exception) {
            dismissFloatingHint()
        }
    }

    private fun updateFloatingHintPosition() {
        val view = floatingHintView ?: return
        val params = floatingHintParams ?: return
        val ballParams = floatingBallParams ?: return
        val screenSize = currentScreenSize()
        val hintWidth = view.width.takeIf { it > 0 } ?: view.measuredWidth
        val hintHeight = view.height.takeIf { it > 0 } ?: view.measuredHeight
        if (hintWidth <= 0 || hintHeight <= 0) {
            return
        }
        val anchorSize = floatingView?.width?.takeIf { it > 0 } ?: loadFloatingBallAppearance().dragBoundPx
        val position = UsageHintPositioning.place(
            screenWidth = screenSize.x,
            screenHeight = screenSize.y,
            anchor = UsageHintPositioning.AnchorBounds(
                left = ballParams.x,
                top = ballParams.y,
                right = ballParams.x + anchorSize,
                bottom = ballParams.y + anchorSize
            ),
            hintWidth = hintWidth,
            hintHeight = hintHeight,
            margin = (12 * resources.displayMetrics.density).roundToInt()
        )
        params.x = position.x
        params.y = position.y
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: Exception) {
        }
    }

    private fun markFloatingBallHintSeen() {
        if (onboardingGuideState.shouldShowFloatingBallHint()) {
            onboardingGuideState = onboardingGuideState.markFloatingBallHintSeen()
            settingsRepository.setFloatingBallHintSeen(true)
        }
        dismissFloatingHint()
    }

    private fun dismissFloatingHint() {
        floatingHintView?.let {
            try {
                windowManager.removeViewImmediate(it)
            } catch (_: Exception) {
                try {
                    windowManager.removeView(it)
                } catch (_: Exception) {
                }
            }
        }
        floatingHintView = null
        floatingHintParams = null
    }

    private fun setFloatingMenuExpanded(expanded: Boolean) {
        if (floatingMenuExpanded.value == expanded) {
            return
        }
        if (expanded) {
            cancelSnap()
            floatingBallHalfHidden.value = false
            floatingBallParams?.let { params ->
                val size = currentScreenSize()
                val maxVisibleX = (size.x - loadFloatingBallAppearance().dragBoundPx).coerceAtLeast(0)
                val clampedX = params.x.coerceIn(0, maxVisibleX)
                if (params.x != clampedX) {
                    params.x = clampedX
                    floatingBallX.intValue = clampedX
                    try {
                        floatingView?.let { view -> windowManager.updateViewLayout(view, params) }
                    } catch (_: Exception) {
                    }
                }
            }
        }
        floatingMenuExpanded.value = expanded
        if (expanded) {
            showFloatingMenuOverlay()
        } else {
            dismissFloatingMenuOverlay()
            if (floatingView?.visibility == View.VISIBLE) {
                floatingBallParams?.let { scheduleSnapToEdge(it) }
            }
        }
    }

    private fun showFloatingMenuOverlay() {
        if (floatingMenuView != null) {
            updateFloatingMenuPosition()
            return
        }

        dismissFloatingMenuOverlay()

        val dismissView = if (FloatingMenuOverlayPolicy.shouldCreateFullScreenDismissLayer()) {
            View(this).apply {
                isClickable = true
                setOnClickListener { setFloatingMenuExpanded(false) }
            }
        } else {
            null
        }
        val dismissParams = dismissView?.let {
            createOverlayLayoutParams(
                width = WindowManager.LayoutParams.MATCH_PARENT,
                height = WindowManager.LayoutParams.MATCH_PARENT,
                flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            )
        }

        val menuParams = createOverlayLayoutParams(
            width = WindowManager.LayoutParams.WRAP_CONTENT,
            height = WindowManager.LayoutParams.WRAP_CONTENT,
            flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        )

        val menuView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@FloatingBallService)
            setViewTreeSavedStateRegistryOwner(this@FloatingBallService)
            setContent {
                MudingTheme {
                    FloatingMenu(
                        activePinCount = PinOverlayService.activePinCount,
                        onScreenshot = { startStandardScreenshot() },
                        onManagePins = { openPinManager() },
                        onGallery = { openGalleryPicker() },
                        onClipboardText = { openClipboardTextPin() },
                        onOpenApp = { openSettings() },
                        onDismissMenu = { setFloatingMenuExpanded(false) }
                    )
                }
            }
        }

        val appearance = loadFloatingBallAppearance()
        val marginPx = (12 * resources.displayMetrics.density).roundToInt()
        menuParams.x = floatingBallX.intValue + appearance.dragBoundPx + marginPx
        menuParams.y = floatingBallY.intValue
        menuView.alpha = 0f

        try {
            if (dismissView != null && dismissParams != null) {
                windowManager.addView(dismissView, dismissParams)
                floatingMenuDismissView = dismissView
            }
            windowManager.addView(menuView, menuParams)
            floatingMenuView = menuView
            floatingMenuParams = menuParams
            menuView.post {
                updateFloatingMenuPosition()
                menuView.animate()
                    .alpha(1f)
                    .setDuration(120)
                    .start()
            }
        } catch (_: Exception) {
            dismissFloatingMenuOverlay()
            floatingMenuExpanded.value = false
        }
    }

    private fun dismissFloatingMenuOverlay() {
        floatingMenuView?.let {
            try {
                windowManager.removeViewImmediate(it)
            } catch (_: Exception) {
                try {
                    windowManager.removeView(it)
                } catch (_: Exception) {
                }
            }
        }
        floatingMenuView = null
        floatingMenuParams = null

        floatingMenuDismissView?.let {
            try {
                windowManager.removeViewImmediate(it)
            } catch (_: Exception) {
                try {
                    windowManager.removeView(it)
                } catch (_: Exception) {
                }
            }
        }
        floatingMenuDismissView = null
    }

    private fun updateFloatingMenuPosition() {
        val menuView = floatingMenuView ?: return
        val menuParams = floatingMenuParams ?: return
        val appearance = loadFloatingBallAppearance()
        val size = currentScreenSize()
        val screenWidth = size.x
        val screenHeight = size.y
        val menuWidth = menuView.width.takeIf { it > 0 } ?: menuView.measuredWidth
        val menuHeight = menuView.height.takeIf { it > 0 } ?: menuView.measuredHeight
        val targetPosition = computeFloatingMenuPosition(
            screenWidth = screenWidth,
            screenHeight = screenHeight,
            menuWidth = menuWidth,
            menuHeight = menuHeight,
            ballSizePx = appearance.dragBoundPx
        )

        menuParams.x = targetPosition.x
        menuParams.y = targetPosition.y
        try {
            windowManager.updateViewLayout(menuView, menuParams)
        } catch (_: Exception) {
        }
    }

    private fun computeFloatingMenuPosition(
        screenWidth: Int,
        screenHeight: Int,
        menuWidth: Int,
        menuHeight: Int,
        ballSizePx: Int
    ): Point {
        val marginPx = (12 * resources.displayMetrics.density).roundToInt()

        val preferredRightX = floatingBallX.intValue + ballSizePx + marginPx
        val preferredLeftX = floatingBallX.intValue - menuWidth - marginPx
        val targetX = if (menuWidth <= 0) {
            preferredRightX
        } else if (preferredRightX + menuWidth <= screenWidth - marginPx) {
            preferredRightX
        } else {
            preferredLeftX.coerceAtLeast(marginPx)
        }

        val centeredY = floatingBallY.intValue + (ballSizePx - menuHeight) / 2
        val targetY = if (menuHeight <= 0) {
            floatingBallY.intValue
        } else {
            centeredY.coerceIn(
                marginPx,
                (screenHeight - menuHeight - marginPx).coerceAtLeast(marginPx)
            )
        }
        return Point(targetX, targetY)
    }

    private fun createOverlayLayoutParams(
        width: Int,
        height: Int,
        flags: Int
    ): WindowManager.LayoutParams {
        return WindowManager.LayoutParams(
            width,
            height,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
        }
    }

    private fun currentScreenSize(): Point {
        val bounds = windowManager.currentWindowMetrics.bounds
        return Point(bounds.width(), bounds.height())
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "幕钉服务",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "幕钉悬浮截图服务"
        }
        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.createNotificationChannel(channel)
    }

    private fun createNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.floating_ball_notification_title))
            .setContentText(getString(R.string.floating_ball_notification_message))
            .setSmallIcon(R.drawable.ic_stat_muding)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun scheduleSnapToEdge(params: WindowManager.LayoutParams) {
        if (floatingMenuExpanded.value) {
            return
        }
        cancelSnap()
        val runnable = Runnable { animateToEdge(params) }
        snapRunnable = runnable
        mainHandler.postDelayed(runnable, FloatingBallInitialPositioning.IDLE_DOCK_DELAY_MS)
    }

    private fun cancelSnap() {
        snapRunnable?.let { mainHandler.removeCallbacks(it) }
        snapRunnable = null
        snapAnimator?.cancel()
        snapAnimator = null
    }

    private fun animateToEdge(params: WindowManager.LayoutParams) {
        if (floatingMenuExpanded.value) {
            return
        }
        val size = currentScreenSize()
        val screenWidth = size.x

        val viewWidth = (floatingView?.width?.takeIf { it > 0 }
            ?: params.width.takeIf { it > 0 }
            ?: loadFloatingBallAppearance().dragBoundPx)
        val currentX = params.x
        val targetX = FloatingBallInitialPositioning.resolveDockedHalfHiddenX(
            currentX = currentX,
            screenWidth = screenWidth,
            ballWidthPx = viewWidth
        )
        floatingBallHalfHidden.value = true

        snapAnimator = ValueAnimator.ofInt(currentX, targetX).apply {
            duration = 300
            interpolator = DecelerateInterpolator()
            addUpdateListener { animation ->
                params.x = animation.animatedValue as Int
                floatingBallX.intValue = params.x
                updateFloatingHintPosition()
                try {
                    windowManager.updateViewLayout(floatingView, params)
                } catch (_: Exception) {
                }
            }
            doOnEnd {
                snapAnimator = null
                persistFloatingBallPosition()
            }
        }
        snapAnimator?.start()
    }

    private fun persistFloatingBallPosition() {
        settingsRepository.setFloatingBallLastPosition(
            x = floatingBallX.intValue,
            y = floatingBallY.intValue
        )
    }

    override fun onDestroy() {
        DiagnosticEventLogger.record(DIAG_TAG, "onDestroy")
        cancelPermissionLaunchWatchdog()
        persistFloatingBallPosition()
        releaseProjectionSession()
        super.onDestroy()
        cancelSnap()
        setFloatingMenuExpanded(false)
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        dismissCropOverlay(recycleBitmap = true, restoreFloatingBall = false)
        dismissFloatingHint()
        floatingView?.let {
            try {
                windowManager.removeViewImmediate(it)
            } catch (e: Exception) {
                try {
                    windowManager.removeView(it)
                } catch (inner: Exception) {
                    inner.printStackTrace()
                }
            }
        }
        floatingView = null
        if (activeInstance === this) {
            activeInstance = null
        }
        _isRunningFlow.value = false
    }

    companion object {
        private const val DIAG_TAG = "FloatingBallService"
        private const val CHANNEL_ID = "floating_ball_service"
        private const val NOTIFICATION_ID = 1
        private const val REQUEST_CODE_SCREENSHOT_PERMISSION = 1001
        private const val REQUEST_CODE_OPEN_MAIN = 1002
        private const val PERMISSION_LAUNCH_WATCHDOG_MS = 1_500L

        @Volatile
        private var activeInstance: FloatingBallService? = null

        private val _isRunningFlow = MutableStateFlow(false)
        val isRunningFlow: StateFlow<Boolean> = _isRunningFlow.asStateFlow()

        internal fun notifyPermissionActivityCreated(token: Long) {
            val service = activeInstance ?: return
            if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
                service.onPermissionActivityCreatedInternal(token)
            } else {
                service.mainHandler.post {
                    service.onPermissionActivityCreatedInternal(token)
                }
            }
        }

        internal fun describeRuntimeState(): String {
            val service = activeInstance
                ?: return "activeInstance=null"
            return "ballAttached=${service.floatingView != null}, " +
                "ballVisibility=${service.floatingView?.visibility}, " +
                "menuExpanded=${service.floatingMenuExpanded.value}, " +
                "hasProjection=${service.screenshotManager.hasActiveProjection()}, " +
                "shizukuReady=${ShizukuScreenshotController.isReady()}, " +
                "accessibilityCaptureReady=${MudingAccessibilityService.isRunning}, " +
                "fgActive=${service.projectionForegroundActive}, " +
                "pendingLaunch=${service.captureLaunchController.hasPendingLaunch()}"
        }

        internal fun dispatchPermissionResult(
            resultCode: Int,
            resultData: Intent?,
            captureAfterPermission: Boolean
        ): Boolean {
            val service = activeInstance ?: return false
            if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
                service.handleScreenshotPermissionResult(
                    resultCode = resultCode,
                    resultData = resultData,
                    captureAfterPermission = captureAfterPermission
                )
            } else {
                service.mainHandler.post {
                    service.handleScreenshotPermissionResult(
                        resultCode = resultCode,
                        resultData = resultData,
                        captureAfterPermission = captureAfterPermission
                    )
                }
            }
            return true
        }

        const val ACTION_START_SCREENSHOT = "com.muding.android.action.START_SCREENSHOT"
        const val ACTION_TRIGGER_QUICK_TILE_CAPTURE =
            "com.muding.android.action.TRIGGER_QUICK_TILE_CAPTURE"
        const val ACTION_REFRESH_FLOATING_BALL_APPEARANCE =
            "com.muding.android.action.REFRESH_FLOATING_BALL_APPEARANCE"
        const val ACTION_RESTORE_FLOATING_BALL_VISIBILITY =
            "com.muding.android.action.RESTORE_FLOATING_BALL_VISIBILITY"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"
        const val EXTRA_CAPTURE_AFTER_PERMISSION = "extra_capture_after_permission"
        const val EXTRA_CAPTURE_DELAY_MS = "extra_capture_delay_ms"
        private const val PROJECTION_IDLE_TIMEOUT_MS = 2 * 60 * 1000L
        private const val ACCESSIBILITY_HIDE_BALL_DELAY_MS = 65L

        fun createRestoreVisibilityIntent(context: Context): Intent {
            return Intent(context, FloatingBallService::class.java).apply {
                action = ACTION_RESTORE_FLOATING_BALL_VISIBILITY
            }
        }
    }
}




