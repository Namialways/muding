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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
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
import com.muding.android.feature.capture.CaptureDispatchRequest
import com.muding.android.feature.capture.CaptureFlowCoordinator
import com.muding.android.feature.onboarding.OnboardingGuideState
import com.muding.android.feature.ocr.OcrFlowCoordinator
import com.muding.android.presentation.bridge.ForegroundLaunchBridgeActivity
import com.muding.android.presentation.crop.CaptureCropOverlay
import com.muding.android.presentation.ocr.OcrResultActivity
import com.muding.android.presentation.source.ClipboardTextPinActivity
import com.muding.android.presentation.source.GalleryOcrActivity
import com.muding.android.presentation.source.GalleryPinActivity
import com.muding.android.presentation.theme.floatingBallThemeColors
import com.muding.android.presentation.theme.MudingTheme
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class FloatingBallAppearance(
    val sizeDp: Int,
    val opacity: Float,
    val iconSizeDp: Int,
    val dragBoundPx: Int,
    val theme: FloatingBallTheme,
    val appearanceMode: FloatingBallAppearanceMode,
    val customImageUri: String?
)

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

        showFloatingBall()
        activeInstance = this
        _isRunningFlow.value = floatingView != null
        DiagnosticEventLogger.record(DIAG_TAG, "onCreate: floatingViewAttached=${floatingView != null}")

        lifecycleRegistry.currentState = Lifecycle.State.STARTED
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_REFRESH_FLOATING_BALL_APPEARANCE -> {
                recreateFloatingBall()
            }

            ACTION_RESTORE_FLOATING_BALL_VISIBILITY -> {
                restoreFloatingBall()
            }

            ACTION_START_SCREENSHOT -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val resultData = intent.getParcelableExtra<Intent>(EXTRA_RESULT_DATA)
                val captureAfterPermission =
                    intent.getBooleanExtra(EXTRA_CAPTURE_AFTER_PERMISSION, false)
                handleScreenshotPermissionResult(
                    resultCode = resultCode,
                    resultData = resultData,
                    captureAfterPermission = captureAfterPermission
                )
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
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        createNotification(),
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                    )
                } else {
                    startForeground(NOTIFICATION_ID, createNotification())
                }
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
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
        if (shouldResolveInitialPosition) {
            val display = windowManager.defaultDisplay
            val screenSize = Point()
            display.getRealSize(screenSize)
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
                            val display = windowManager.defaultDisplay
                            val size = Point()
                            display.getRealSize(size)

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
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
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

    private fun cropAndContinue(cropRectInBitmap: Rect) {
        val bitmap = cropOverlayBitmap ?: return
        lifecycleScope.launch {
            try {
                val preparedResult = captureFlowCoordinator.prepareCaptureResult(
                    bitmap = bitmap,
                    cropRectInBitmap = cropRectInBitmap,
                    request = CaptureDispatchRequest(
                        sourceType = PinSourceType.SCREENSHOT,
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
            floatingView?.visibility = View.VISIBLE
            floatingBallParams?.let { params ->
                val display = windowManager.defaultDisplay
                val size = Point()
                display.getRealSize(size)
                val maxVisibleX = (size.x - loadFloatingBallAppearance().dragBoundPx).coerceAtLeast(0)
                val visibleX = floatingBallX.intValue.coerceIn(0, maxVisibleX)
                floatingBallX.intValue = visibleX
                params.x = visibleX
                params.y = floatingBallY.intValue
                try {
                    floatingView?.let { view ->
                        windowManager.updateViewLayout(view, params)
                    }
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
            stopForegroundCompat()
            projectionForegroundActive = false
        }
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    private fun restoreLastClosedPin() {
        setFloatingMenuExpanded(false)
        if (!recentPinRepository.hasRecent()) {
            return
        }
        startService(
            Intent(this, PinOverlayService::class.java).apply {
                action = PinOverlayService.ACTION_RESTORE_LAST_CLOSED
            }
        )
    }

    private fun toggleAllPinsVisibility() {
        setFloatingMenuExpanded(false)
        startService(
            Intent(this, PinOverlayService::class.java).apply {
                action = PinOverlayService.ACTION_TOGGLE_ALL_VISIBILITY
            }
        )
    }

    private fun disableAndStopFloatingBall() {
        setFloatingMenuExpanded(false)
        settingsRepository.setFloatingBallEnabled(false)
        stopSelf()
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
        val display = windowManager.defaultDisplay
        val screenSize = Point()
        display.getRealSize(screenSize)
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
                val display = windowManager.defaultDisplay
                val size = Point()
                display.getRealSize(size)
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
                        onScreenshotOcr = { startScreenshotOcr() },
                        onManagePins = { openPinManager() },
                        onGallery = { openGalleryPicker() },
                        onClipboardText = { openClipboardTextPin() },
                        onOpenApp = { openSettings() },
                        onDisableFloatingBall = { disableAndStopFloatingBall() }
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
        val display = windowManager.defaultDisplay
        val size = Point()
        display.getRealSize(size)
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
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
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
        val display = windowManager.defaultDisplay
        val size = Point()
        display.getRealSize(size)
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
        const val ACTION_REFRESH_FLOATING_BALL_APPEARANCE =
            "com.muding.android.action.REFRESH_FLOATING_BALL_APPEARANCE"
        const val ACTION_RESTORE_FLOATING_BALL_VISIBILITY =
            "com.muding.android.action.RESTORE_FLOATING_BALL_VISIBILITY"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"
        const val EXTRA_CAPTURE_AFTER_PERMISSION = "extra_capture_after_permission"
        private const val PROJECTION_IDLE_TIMEOUT_MS = 2 * 60 * 1000L

        fun createRestoreVisibilityIntent(context: Context): Intent {
            return Intent(context, FloatingBallService::class.java).apply {
                action = ACTION_RESTORE_FLOATING_BALL_VISIBILITY
            }
        }
    }
}

@Composable
private fun FloatingBallContent(
    appearance: FloatingBallAppearance,
    isExpanded: Boolean,
    isHalfHidden: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onClickAction: () -> Unit,
    onInteraction: () -> Unit,
    onPositionChange: (Float, Float) -> Unit,
    onDragEnd: () -> Unit
) {
    Box(
        modifier = Modifier.pointerInput(Unit) {
            detectDragGestures(
                onDragStart = {
                    onInteraction()
                    onExpandedChange(false)
                },
                onDragEnd = { onDragEnd() },
                onDragCancel = { onDragEnd() },
                onDrag = { change, dragAmount ->
                    change.consume()
                    onPositionChange(dragAmount.x, dragAmount.y)
                }
            )
        }
    ) {
        FloatingBall(
            appearance = appearance,
            isHalfHidden = isHalfHidden,
            onLongClick = {
                onInteraction()
                onExpandedChange(!isExpanded)
            },
            onClick = {
                onInteraction()
                if (isExpanded) {
                    onExpandedChange(false)
                } else {
                    onClickAction()
                }
            }
        )
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun FloatingBall(
    appearance: FloatingBallAppearance,
    isHalfHidden: Boolean,
    onLongClick: () -> Unit,
    onClick: () -> Unit
) {
    val colors = floatingBallThemeColors(appearance.theme)
    val context = LocalContext.current
    var imageFailed by remember(appearance.appearanceMode, appearance.customImageUri) {
        mutableStateOf(false)
    }
    val showCustomImage = appearance.appearanceMode == FloatingBallAppearanceMode.CUSTOM_IMAGE &&
        !appearance.customImageUri.isNullOrBlank() &&
        !imageFailed
    val animatedAlpha by animateFloatAsState(
        targetValue = FloatingBallInitialPositioning.resolveDockedOpacity(
            baseOpacity = appearance.opacity,
            isHalfHidden = isHalfHidden
        ),
        animationSpec = tween(durationMillis = 260),
        label = "floating_ball_dock_alpha"
    )
    Surface(
        modifier = Modifier
            .size(appearance.sizeDp.dp)
            .clip(CircleShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = CircleShape,
        color = Color.Transparent,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .alpha(animatedAlpha),
            contentAlignment = Alignment.Center
        ) {
            if (showCustomImage) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(appearance.customImageUri)
                        .crossfade(false)
                        .build(),
                    contentDescription = "自定义悬浮球图片",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    onSuccess = { imageFailed = false },
                    onError = { imageFailed = true }
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(colors.start, colors.end)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Camera,
                        contentDescription = "截图",
                        tint = Color.White,
                        modifier = Modifier.size(appearance.iconSizeDp.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingMenu(
    modifier: Modifier = Modifier,
    activePinCount: Int = 0,
    onScreenshot: () -> Unit,
    onScreenshotOcr: () -> Unit,
    onManagePins: () -> Unit,
    onGallery: () -> Unit,
    onClipboardText: () -> Unit,
    onOpenApp: () -> Unit,
    onDisableFloatingBall: () -> Unit
) {
    Card(
        modifier = modifier
            .width(204.dp)
            .padding(8.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            MenuButton(
                icon = Icons.Default.Camera,
                text = "截图",
                onClick = onScreenshot
            )
            MenuButton(
                icon = Icons.Default.TextFields,
                text = "识字 / 翻译",
                onClick = onScreenshotOcr
            )
            Divider(modifier = Modifier.padding(vertical = 4.dp))
            MenuButton(
                icon = Icons.Default.ViewList,
                text = if (activePinCount > 0) "贴图管理 ($activePinCount)" else "贴图管理",
                onClick = onManagePins
            )
            MenuButton(
                icon = Icons.Default.PhotoLibrary,
                text = "相册贴图",
                onClick = onGallery
            )
            MenuButton(
                icon = Icons.Default.ContentPaste,
                text = "剪贴板贴图",
                onClick = onClipboardText
            )
            Divider(modifier = Modifier.padding(vertical = 4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TextButton(
                    onClick = onOpenApp,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "打开幕钉",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("幕钉")
                }
                TextButton(
                    onClick = onDisableFloatingBall,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "关闭悬浮球",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("关闭")
                }
            }
        }
    }
}

@Composable
private fun MenuButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    onClick: () -> Unit
) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = text, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Text(text)
        }
    }
}




