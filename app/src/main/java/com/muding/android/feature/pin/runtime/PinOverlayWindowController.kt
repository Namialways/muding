package com.muding.android.feature.pin.runtime

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.core.animation.doOnEnd
import com.muding.android.domain.usecase.ClosedPinRecord
import com.muding.android.domain.usecase.PinScaleMode
import com.muding.android.service.PinnedImageRenderView
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

class PinOverlayWindowController(
    private val context: Context,
    private val windowManager: WindowManager,
    val id: String,
    val title: String,
    val bitmap: Bitmap,
    val imageUri: String,
    val annotationSessionId: String?,
    scaleMode: PinScaleMode,
    defaultShadowEnabled: Boolean,
    defaultCornerRadiusDp: Float,
    initialContentWidthPx: Int?,
    initialContentHeightPx: Int?,
    initialX: Int? = null,
    initialY: Int? = null,
    cascadeIndex: Int = 0,
    private val onInteracted: () -> Unit,
    private val onFocusRequested: () -> Unit,
    private val onEditRequested: () -> Unit,
    private val onCloseRequested: () -> Unit
) {

    private val density = context.resources.displayMetrics.density
    private val scaleMode = scaleMode
    private val requestedInitialContentWidthPx = initialContentWidthPx
    private val requestedInitialContentHeightPx = initialContentHeightPx
    private val baseContentSize = calculateBaseContentSize()
    private val runtimeState = PinOverlayRuntimeState(
        scaleMode = scaleMode,
        shadowEnabled = defaultShadowEnabled,
        cornerRadiusDp = defaultCornerRadiusDp
    )

    private var attached = false
    private var overlayWidth: Int = 0
        private set
    private var overlayHeight: Int = 0
        private set
    private var layoutUpdateScheduled = false
    private var shakeAnimator: ValueAnimator? = null
    private val retiringViews = mutableListOf<View>()
    private var scaleAnchorActive = false
    private var scaleAnchorRawFocusX = 0f
    private var scaleAnchorRawFocusY = 0f
    private var scaleAnchorRatioX = 0.5f
    private var scaleAnchorRatioY = 0.5f
    private var maxScaleToastShownInGesture = false
    private var lastMaxScaleToastAtMs = 0L

    val overlayParams = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = initialX ?: 0
        y = initialY ?: 0
    }

    var overlayView: PinnedImageRenderView = createOverlayView()
        private set

    private fun createOverlayView(): PinnedImageRenderView {
        return PinnedImageRenderView(context).apply {
            this.bitmap = this@PinOverlayWindowController.bitmap
            this.scaleMode = this@PinOverlayWindowController.scaleMode
            this.shadowEnabled = runtimeState.shadowEnabled
            this.cornerRadiusPx = runtimeState.cornerRadiusDp * density
            this.alpha = runtimeState.opacity
            onFocusRequested = {
                onInteracted()
                onFocusRequested()
            }
            onMoveWindow = { dx, dy ->
                onInteracted()
                moveBy(dx, dy)
            }
            onScaleGestureStart = { focusX, focusY ->
                onInteracted()
                beginScaleGesture(focusX, focusY)
            }
            onScaleGesture = { scaleFactorX, scaleFactorY, focusX, focusY ->
                onInteracted()
                applyScaleGesture(scaleFactorX, scaleFactorY, focusX, focusY)
            }
            onScaleGestureEnd = {
                endScaleGesture()
            }
            onDragResize = { mode, dx, dy ->
                onInteracted()
                applyDragResize(mode, dx, dy)
            }
            onLongPress = {
                onInteracted()
                onEditRequested()
            }
            onDoubleTap = {
                onInteracted()
                onCloseRequested()
            }
        }
    }

    private val layoutUpdateRunnable = Runnable {
        layoutUpdateScheduled = false
        if (!attached || !overlayView.isAttachedToWindow) {
            return@Runnable
        }
        try {
            windowManager.updateViewLayout(overlayView, overlayParams)
        } catch (_: Exception) {
        }
    }

    var visible: Boolean = true
        private set

    val opacity: Float
        get() = runtimeState.opacity

    val locked: Boolean
        get() = runtimeState.locked

    init {
        val initialSize = calculateOverlaySize()
        if (initialX == null || initialY == null) {
            val screen = getScreenBounds()
            val cascadeOffset = (cascadeIndex % 5) * (16f * density).roundToInt()
            overlayParams.x = initialX ?: (screen.left + (screen.width() - initialSize.viewWidth) / 2 + cascadeOffset)
            overlayParams.y = initialY ?: (screen.top + (screen.height() - initialSize.viewHeight) / 2 + cascadeOffset)
        }
        applyOverlaySize(initialSize)
    }

    fun attach(): Boolean {
        return try {
            windowManager.addView(overlayView, overlayParams)
            attached = true
            true
        } catch (_: Exception) {
            detachWithoutRecycle()
            bitmap.recycle()
            false
        }
    }

    fun remove() {
        attached = false
        shakeAnimator?.cancel()
        shakeAnimator = null
        layoutUpdateScheduled = false
        overlayView.removeCallbacks(layoutUpdateRunnable)
        detachAllRetiringViews()
        detachWithoutRecycle()
        bitmap.recycle()
    }

    fun toClosedPinRecord(): ClosedPinRecord {
        return ClosedPinRecord(
            imageUri = imageUri,
            annotationSessionId = annotationSessionId
        )
    }

    fun snapshot(): PinOverlaySnapshot {
        return PinOverlaySnapshot(
            id = id,
            title = title,
            bitmap = bitmap,
            visible = visible,
            opacity = runtimeState.opacity,
            locked = runtimeState.locked
        )
    }

    fun setVisible(visible: Boolean) {
        this.visible = visible
        overlayView.visibility = if (visible) View.VISIBLE else View.GONE
    }

    fun setOpacity(opacity: Float) {
        runtimeState.updateOpacity(opacity)
        overlayView.alpha = runtimeState.opacity
    }

    fun setLocked(locked: Boolean) {
        val wasLocked = runtimeState.locked
        runtimeState.updateLocked(locked)
        overlayParams.flags = if (locked) {
            overlayParams.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        } else {
            overlayParams.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        }
        if (attached && overlayView.isAttachedToWindow) {
            try {
                windowManager.updateViewLayout(overlayView, overlayParams)
            } catch (_: Exception) {
            }
        }
        if (locked && !wasLocked) {
            Toast.makeText(context, "已锁定防误触，可在贴图管理中解锁", Toast.LENGTH_SHORT).show()
        }
    }

    fun bringToFront() {
        if (bitmap.isRecycled) {
            return
        }
        val oldView = overlayView
        oldView.removeCallbacks(layoutUpdateRunnable)
        layoutUpdateScheduled = false
        visible = true

        if (!attached || !oldView.isAttachedToWindow) {
            oldView.visibility = View.VISIBLE
            try {
                windowManager.addView(oldView, overlayParams)
                attached = true
            } catch (_: Exception) {
            }
            return
        }

        // 双缓冲无缝换窗：先在最顶层挂载共享同一 Bitmap 的新窗口，
        // 待新窗口完成首帧绘制提交后再静默摘掉底层旧窗口，彻底消除置顶闪烁。
        val nextView = createOverlayView().apply {
            visibility = View.VISIBLE
        }
        try {
            windowManager.addView(nextView, overlayParams)
            overlayView = nextView
            attached = true
            retiringViews.add(oldView)
            nextView.postOnAnimation {
                nextView.postOnAnimation {
                    removeRetiringView(oldView)
                }
            }
        } catch (_: Exception) {
            oldView.visibility = View.VISIBLE
        }
    }

    private fun removeRetiringView(view: View) {
        if (!retiringViews.remove(view)) {
            return
        }
        try {
            if (view.isAttachedToWindow) {
                windowManager.removeViewImmediate(view)
            }
        } catch (_: Exception) {
            try {
                windowManager.removeView(view)
            } catch (_: Exception) {
            }
        }
    }

    private fun detachAllRetiringViews() {
        val snapshot = retiringViews.toList()
        retiringViews.clear()
        snapshot.forEach { view ->
            try {
                if (view.isAttachedToWindow) {
                    windowManager.removeViewImmediate(view)
                }
            } catch (_: Exception) {
                try {
                    windowManager.removeView(view)
                } catch (_: Exception) {
                }
            }
        }
    }

    fun matches(imageUri: String, annotationSessionId: String?): Boolean {
        return this.imageUri == imageUri && this.annotationSessionId == annotationSessionId
    }

    fun shakeToHintRestore() {
        if (!attached || !overlayView.isAttachedToWindow) {
            return
        }
        shakeAnimator?.cancel()
        val baseX = overlayParams.x
        val densityOffset = (12f * density).roundToInt().coerceAtLeast(8)
        shakeAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 320L
            addUpdateListener { animator ->
                val progress = animator.animatedValue as Float
                val offset = when {
                    progress < 0.16f -> densityOffset
                    progress < 0.33f -> -densityOffset
                    progress < 0.5f -> (densityOffset * 0.75f).roundToInt()
                    progress < 0.66f -> -(densityOffset * 0.75f).roundToInt()
                    progress < 0.83f -> (densityOffset * 0.4f).roundToInt()
                    else -> 0
                }
                overlayParams.x = baseX + offset
                try {
                    windowManager.updateViewLayout(overlayView, overlayParams)
                } catch (_: Exception) {
                }
            }
            doOnEnd {
                overlayParams.x = baseX
                try {
                    windowManager.updateViewLayout(overlayView, overlayParams)
                } catch (_: Exception) {
                }
                shakeAnimator = null
            }
            start()
        }
    }

    private fun moveBy(dx: Float, dy: Float) {
        if (dx == 0f && dy == 0f) {
            return
        }
        val clamped = clampOverlayPosition(
            currentX = overlayParams.x + dx.roundToInt(),
            currentY = overlayParams.y + dy.roundToInt(),
            width = overlayWidth.takeIf { it > 0 } ?: overlayParams.width,
            height = overlayHeight.takeIf { it > 0 } ?: overlayParams.height
        )
        overlayParams.x = clamped.first
        overlayParams.y = clamped.second
        scheduleOverlayLayoutUpdate()
    }

    private fun beginScaleGesture(focusX: Float, focusY: Float) {
        val currentWidth = (overlayWidth.takeIf { it > 0 } ?: overlayParams.width).coerceAtLeast(1)
        val currentHeight = (overlayHeight.takeIf { it > 0 } ?: overlayParams.height).coerceAtLeast(1)
        scaleAnchorRatioX = (focusX / currentWidth.toFloat()).coerceIn(0f, 1f)
        scaleAnchorRatioY = (focusY / currentHeight.toFloat()).coerceIn(0f, 1f)
        scaleAnchorRawFocusX = overlayParams.x + focusX
        scaleAnchorRawFocusY = overlayParams.y + focusY
        scaleAnchorActive = true
        maxScaleToastShownInGesture = false
    }

    private fun endScaleGesture() {
        scaleAnchorActive = false
        maxScaleToastShownInGesture = false
    }

    private fun applyScaleGesture(
        scaleFactorX: Float,
        scaleFactorY: Float,
        focusX: Float,
        focusY: Float
    ) {
        if (scaleFactorX == 1f && scaleFactorY == 1f) {
            return
        }
        val oldWidth = overlayWidth.takeIf { it > 0 } ?: overlayParams.width
        val oldHeight = overlayHeight.takeIf { it > 0 } ?: overlayParams.height
        val screen = getScreenBounds()
        val (maxScaleX, maxScaleY) = PinOverlaySizing.resolveMaxScaleAxes(
            baseContentWidth = baseContentSize.first,
            baseContentHeight = baseContentSize.second,
            screenWidth = screen.width(),
            screenHeight = screen.height(),
            lockAspect = scaleMode == PinScaleMode.LOCK_ASPECT
        )

        val previousScaleX = runtimeState.currentScaleX()
        val previousScaleY = runtimeState.currentScaleY()
        val requestedScaleX = previousScaleX * scaleFactorX
        val requestedScaleY = previousScaleY * scaleFactorY
        val attemptedExceedMax = when (scaleMode) {
            PinScaleMode.LOCK_ASPECT -> scaleFactorX > 1.005f && requestedScaleX >= maxScaleX
            PinScaleMode.FREE_SCALE ->
                (scaleFactorX > 1.005f && requestedScaleX >= maxScaleX) ||
                    (scaleFactorY > 1.005f && requestedScaleY >= maxScaleY)
        }

        if (scaleMode == PinScaleMode.LOCK_ASPECT) {
            runtimeState.setUniformScale(requestedScaleX.coerceAtMost(maxScaleX))
        } else {
            runtimeState.setFreeScale(
                scaleX = requestedScaleX.coerceAtMost(maxScaleX),
                scaleY = requestedScaleY.coerceAtMost(maxScaleY)
            )
        }

        if (attemptedExceedMax) {
            notifyMaxScaleLimitReached()
        }

        val nextSize = calculateOverlaySize()
        if (nextSize.viewWidth == oldWidth && nextSize.viewHeight == oldHeight) {
            return
        }
        if (scaleAnchorActive) {
            overlayParams.x = (scaleAnchorRawFocusX - nextSize.viewWidth * scaleAnchorRatioX).roundToInt()
            overlayParams.y = (scaleAnchorRawFocusY - nextSize.viewHeight * scaleAnchorRatioY).roundToInt()
        } else {
            repositionForFocus(oldWidth, oldHeight, nextSize.viewWidth, nextSize.viewHeight, focusX, focusY)
        }
        applyOverlaySize(nextSize)
        scheduleOverlayLayoutUpdate()
    }

    private fun notifyMaxScaleLimitReached() {
        val now = System.currentTimeMillis()
        if (maxScaleToastShownInGesture || (now - lastMaxScaleToastAtMs) < MAX_SCALE_TOAST_COOLDOWN_MS) {
            return
        }
        maxScaleToastShownInGesture = true
        lastMaxScaleToastAtMs = now
        overlayView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        Toast.makeText(context, "已放大至最大尺寸", Toast.LENGTH_SHORT).show()
    }

    private fun applyDragResize(
        mode: PinnedImageRenderView.DragResizeMode,
        dx: Float,
        dy: Float
    ) {
        val currentContentWidth = (baseContentSize.first * runtimeState.currentScaleX()).roundToInt()
        val currentContentHeight = (baseContentSize.second * runtimeState.currentScaleY()).roundToInt()
        val screen = getScreenBounds()
        val (maxScaleX, maxScaleY) = PinOverlaySizing.resolveMaxScaleAxes(
            baseContentWidth = baseContentSize.first,
            baseContentHeight = baseContentSize.second,
            screenWidth = screen.width(),
            screenHeight = screen.height(),
            lockAspect = scaleMode == PinScaleMode.LOCK_ASPECT
        )
        when (scaleMode) {
            PinScaleMode.LOCK_ASPECT -> {
                val dominantDelta = if (abs(dx) >= abs(dy)) dx else dy
                val baseReference = max(currentContentWidth, currentContentHeight).coerceAtLeast(1)
                val requestedScale = runtimeState.currentScaleX() * (1f + dominantDelta / baseReference)
                if (dominantDelta > 0f && requestedScale >= maxScaleX) {
                    notifyMaxScaleLimitReached()
                }
                runtimeState.setUniformScale(requestedScale.coerceAtMost(maxScaleX))
            }

            PinScaleMode.FREE_SCALE -> {
                val targetWidth = when (mode) {
                    PinnedImageRenderView.DragResizeMode.RIGHT,
                    PinnedImageRenderView.DragResizeMode.BOTTOM_RIGHT -> currentContentWidth + dx.roundToInt()
                    PinnedImageRenderView.DragResizeMode.BOTTOM -> currentContentWidth
                }
                val targetHeight = when (mode) {
                    PinnedImageRenderView.DragResizeMode.BOTTOM,
                    PinnedImageRenderView.DragResizeMode.BOTTOM_RIGHT -> currentContentHeight + dy.roundToInt()
                    PinnedImageRenderView.DragResizeMode.RIGHT -> currentContentHeight
                }
                val requestedScaleX = targetWidth / baseContentSize.first.toFloat()
                val requestedScaleY = targetHeight / baseContentSize.second.toFloat()
                if ((dx > 0f && requestedScaleX >= maxScaleX) || (dy > 0f && requestedScaleY >= maxScaleY)) {
                    notifyMaxScaleLimitReached()
                }
                runtimeState.setFreeScale(
                    scaleX = requestedScaleX.coerceAtMost(maxScaleX),
                    scaleY = requestedScaleY.coerceAtMost(maxScaleY)
                )
            }
        }
        applyOverlaySize(calculateOverlaySize())
        scheduleOverlayLayoutUpdate()
    }

    private fun repositionForFocus(
        oldWidth: Int,
        oldHeight: Int,
        newWidth: Int,
        newHeight: Int,
        focusX: Float,
        focusY: Float
    ) {
        val safeOldWidth = oldWidth.coerceAtLeast(1)
        val safeOldHeight = oldHeight.coerceAtLeast(1)
        val ratioX = (focusX / safeOldWidth.toFloat()).coerceIn(0f, 1f)
        val ratioY = (focusY / safeOldHeight.toFloat()).coerceIn(0f, 1f)
        val absoluteFocusX = overlayParams.x + focusX
        val absoluteFocusY = overlayParams.y + focusY
        overlayParams.x = (absoluteFocusX - newWidth * ratioX).roundToInt()
        overlayParams.y = (absoluteFocusY - newHeight * ratioY).roundToInt()
    }

    private fun applyOverlaySize(size: OverlaySize) {
        overlayWidth = size.viewWidth
        overlayHeight = size.viewHeight
        overlayParams.width = size.viewWidth
        overlayParams.height = size.viewHeight
        overlayView.shadowEnabled = runtimeState.shadowEnabled
        overlayView.cornerRadiusPx = runtimeState.cornerRadiusDp * density
        val clamped = clampOverlayPosition(
            currentX = overlayParams.x,
            currentY = overlayParams.y,
            width = size.viewWidth,
            height = size.viewHeight
        )
        overlayParams.x = clamped.first
        overlayParams.y = clamped.second
    }

    private fun scheduleOverlayLayoutUpdate() {
        if (!attached || !overlayView.isAttachedToWindow || layoutUpdateScheduled) {
            return
        }
        layoutUpdateScheduled = true
        overlayView.postOnAnimation(layoutUpdateRunnable)
    }

    private fun calculateOverlaySize(): OverlaySize {
        val padding = if (runtimeState.shadowEnabled) (18f * density).roundToInt() else 0
        val contentWidth = (baseContentSize.first * runtimeState.currentScaleX()).roundToInt()
            .coerceAtLeast((80f * density).roundToInt())
        val contentHeight = (baseContentSize.second * runtimeState.currentScaleY()).roundToInt()
            .coerceAtLeast((48f * density).roundToInt())
        return OverlaySize(
            contentWidth = contentWidth,
            contentHeight = contentHeight,
            viewWidth = contentWidth + padding * 2,
            viewHeight = contentHeight + padding * 2
        )
    }

    private fun calculateBaseContentSize(): Pair<Int, Int> {
        val requestedWidth = requestedInitialContentWidthPx?.takeIf { it > 0 }
        val requestedHeight = requestedInitialContentHeightPx?.takeIf { it > 0 }
        val screen = getScreenBounds()
        return PinOverlaySizing.calculateBaseContentSize(
            bitmapWidth = bitmap.width,
            bitmapHeight = bitmap.height,
            requestedWidth = requestedWidth,
            requestedHeight = requestedHeight,
            screenWidth = screen.width(),
            screenHeight = screen.height()
        )
    }

    private fun clampOverlayPosition(
        currentX: Int,
        currentY: Int,
        width: Int,
        height: Int
    ): Pair<Int, Int> {
        val screen = getScreenBounds()
        val minVisiblePx = (density * 48f).roundToInt()
        return PinOverlaySizing.clampOverlayPosition(
            currentX = currentX,
            currentY = currentY,
            overlayWidth = width,
            overlayHeight = height,
            screenLeft = screen.left,
            screenTop = screen.top,
            screenRight = screen.right,
            screenBottom = screen.bottom,
            minVisiblePx = minVisiblePx
        )
    }

    private fun getScreenBounds(): Rect {
        return windowManager.currentWindowMetrics.bounds
    }

    private fun detachWithoutRecycle() {
        try {
            windowManager.removeViewImmediate(overlayView)
        } catch (_: Exception) {
            try {
                windowManager.removeView(overlayView)
            } catch (_: Exception) {
            }
        }
    }

    private data class OverlaySize(
        val contentWidth: Int,
        val contentHeight: Int,
        val viewWidth: Int,
        val viewHeight: Int
    )

    companion object {
        private const val MAX_SCALE_TOAST_COOLDOWN_MS = 1_800L
    }
}
