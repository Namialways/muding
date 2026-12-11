package com.muding.android.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Build
import android.view.GestureDetector
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewConfiguration
import com.muding.android.domain.usecase.PinScaleMode
import kotlin.math.max

class PinnedImageRenderView(context: Context) : View(context) {

    enum class DragResizeMode {
        RIGHT,
        BOTTOM,
        BOTTOM_RIGHT
    }

    private val density = context.resources.displayMetrics.density
    private val glowPaddingPx = 18f * density
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val longPressTimeoutMs = ViewConfiguration.getLongPressTimeout().toLong()
    private val resizeHandleInsetPx = 28f * density

    var scaleMode: PinScaleMode = PinScaleMode.LOCK_ASPECT

    var bitmap: Bitmap? = null
        set(value) {
            field = value
            updateDrawMatrix()
            invalidate()
        }

    var cornerRadiusPx: Float = 0f
        set(value) {
            field = value
            invalidate()
        }

    var shadowEnabled: Boolean = false
        set(value) {
            field = value
            // Android 9+ 硬件加速已原生支持 BlurMaskFilter，避免强制 LAYER_TYPE_SOFTWARE
            // 在贴图放大时超过系统软件绘制缓存上限导致整张图消失变成隐形遮罩。
            val targetLayerType = if (value && Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
                LAYER_TYPE_SOFTWARE
            } else {
                LAYER_TYPE_NONE
            }
            setLayerType(targetLayerType, null)
            updateDrawMatrix()
            invalidate()
        }

    var onMoveWindow: ((Float, Float) -> Unit)? = null
    var onScaleGestureStart: ((Float, Float) -> Unit)? = null
    var onScaleGesture: ((Float, Float, Float, Float) -> Unit)? = null
    var onScaleGestureEnd: (() -> Unit)? = null
    var onDragResize: ((DragResizeMode, Float, Float) -> Unit)? = null
    var onLongPress: (() -> Unit)? = null
    var onDoubleTap: (() -> Unit)? = null
    var onFocusRequested: (() -> Unit)? = null

    private val drawMatrix = Matrix()
    private val imageRect = RectF()
    private val glowRect = RectF()
    private val clipPath = Path()

    private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val glowAmbientPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        maskFilter = BlurMaskFilter(18f * density, BlurMaskFilter.Blur.NORMAL)
        color = 0x383890FF
    }
    private val glowSpreadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        maskFilter = BlurMaskFilter(9f * density, BlurMaskFilter.Blur.NORMAL)
        color = 0x644EA7FF
    }
    private val glowOuterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        maskFilter = BlurMaskFilter(6f * density, BlurMaskFilter.Blur.NORMAL)
    }
    private val glowMidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        maskFilter = BlurMaskFilter(3f * density, BlurMaskFilter.Blur.NORMAL)
    }
    private val glowInnerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                cancelPendingLongPress()
                if (shouldIgnoreTap()) return true
                onFocusRequested?.invoke()
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                cancelPendingLongPress()
                if (shouldIgnoreTap()) return true
                suppressTapFor(240L)
                onDoubleTap?.invoke()
                return true
            }
        }
    )

    private val scaleGestureDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                scalingInProgress = true
                hadMultiTouchInGesture = true
                suppressTapFor(240L)
                onScaleGestureStart?.invoke(detector.focusX, detector.focusY)
                return true
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                suppressTapFor(240L)
                val scaleFactorX: Float
                val scaleFactorY: Float
                if (scaleMode == PinScaleMode.FREE_SCALE) {
                    scaleFactorX = axisScaleFactor(detector.currentSpanX, detector.previousSpanX)
                    scaleFactorY = axisScaleFactor(detector.currentSpanY, detector.previousSpanY)
                } else {
                    scaleFactorX = detector.scaleFactor.coerceIn(0.7f, 1.45f)
                    scaleFactorY = scaleFactorX
                }
                onScaleGesture?.invoke(scaleFactorX, scaleFactorY, detector.focusX, detector.focusY)
                return true
            }

            override fun onScaleEnd(detector: ScaleGestureDetector) {
                scalingInProgress = false
                suppressTapFor(240L)
                onScaleGestureEnd?.invoke()
            }
        }
    )

    init {
        gestureDetector.setIsLongpressEnabled(false)
    }

    private var lastRawX = 0f
    private var lastRawY = 0f
    private var downRawX = 0f
    private var downRawY = 0f
    private var scalingInProgress = false
    private var hadMultiTouchInGesture = false
    private var dragExceededSlop = false
    private var longPressTriggered = false
    private var activeDragResizeMode: DragResizeMode? = null
    private var activePointerCount = 0
    private var suppressTapUntil = 0L
    private val longPressRunnable = Runnable {
        if (shouldIgnoreLongPress()) {
            return@Runnable
        }
        longPressTriggered = true
        suppressTapFor(320L)
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        onLongPress?.invoke()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateImageRect()
        updateDrawMatrix()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val currentBitmap = bitmap ?: return
        val widthF = width.toFloat()
        val heightF = height.toFloat()
        if (widthF <= 0f || heightF <= 0f) return

        updateImageRect()
        val maxContentRadius = minOf(imageRect.width(), imageRect.height()) / 2f
        val radius = cornerRadiusPx.coerceIn(0f, maxContentRadius.coerceAtLeast(0f))

        if (shadowEnabled) {
            drawBlueGlow(canvas, radius)
        }

        clipPath.reset()
        clipPath.addRoundRect(imageRect, radius, radius, Path.Direction.CW)

        val saveCount = canvas.save()
        canvas.clipPath(clipPath)
        canvas.drawBitmap(currentBitmap, drawMatrix, imagePaint)
        canvas.restoreToCount(saveCount)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleGestureDetector.onTouchEvent(event)
        gestureDetector.onTouchEvent(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                activePointerCount = event.pointerCount
                hadMultiTouchInGesture = false
                lastRawX = event.rawX
                lastRawY = event.rawY
                downRawX = event.rawX
                downRawY = event.rawY
                dragExceededSlop = false
                longPressTriggered = false
                activeDragResizeMode = resolveDragResizeMode(event.x, event.y)
                scheduleLongPress()
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                activePointerCount = event.pointerCount
                hadMultiTouchInGesture = true
                activeDragResizeMode = null
                cancelPendingLongPress()
            }

            MotionEvent.ACTION_MOVE -> {
                activePointerCount = event.pointerCount
                // 一旦本次手势进入过多指缩放，在所有手指完全抬起前禁止退化为单指拖拽，
                // 彻底消除双指先后离屏瞬间由旧 lastRawX/Y 引起的贴图弹飞。
                if (!hadMultiTouchInGesture && !scaleGestureDetector.isInProgress && event.pointerCount == 1) {
                    val dx = event.rawX - lastRawX
                    val dy = event.rawY - lastRawY
                    val totalDx = event.rawX - downRawX
                    val totalDy = event.rawY - downRawY
                    if ((totalDx * totalDx) + (totalDy * totalDy) >= touchSlop * touchSlop) {
                        dragExceededSlop = true
                        cancelPendingLongPress()
                        suppressTapFor(180L)
                    }
                    if (dx != 0f || dy != 0f) {
                        val resizeMode = activeDragResizeMode
                        if (resizeMode != null) {
                            onDragResize?.invoke(resizeMode, dx, dy)
                        } else {
                            onMoveWindow?.invoke(dx, dy)
                        }
                    }
                    lastRawX = event.rawX
                    lastRawY = event.rawY
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val shouldRequestFocus =
                    event.actionMasked == MotionEvent.ACTION_UP &&
                        !longPressTriggered &&
                        !hadMultiTouchInGesture &&
                        (dragExceededSlop || activeDragResizeMode != null)
                activePointerCount = 0
                cancelPendingLongPress()
                dragExceededSlop = false
                longPressTriggered = false
                activeDragResizeMode = null
                if (hadMultiTouchInGesture || scalingInProgress || scaleGestureDetector.isInProgress) {
                    suppressTapFor(240L)
                }
                hadMultiTouchInGesture = false
                if (shouldRequestFocus) {
                    onFocusRequested?.invoke()
                }
            }

            MotionEvent.ACTION_POINTER_UP -> {
                activePointerCount = (event.pointerCount - 1).coerceAtLeast(0)
                hadMultiTouchInGesture = true
                cancelPendingLongPress()
                activeDragResizeMode = null
                // 同步重置基准点，防止任何后续事件读取到缩放前的陈旧坐标
                lastRawX = event.rawX
                lastRawY = event.rawY
            }
        }
        return true
    }

    private fun shouldIgnoreTap(): Boolean {
        return scalingInProgress ||
            hadMultiTouchInGesture ||
            dragExceededSlop ||
            longPressTriggered ||
            System.currentTimeMillis() < suppressTapUntil
    }

    private fun suppressTapFor(durationMs: Long) {
        suppressTapUntil = maxOf(suppressTapUntil, System.currentTimeMillis() + durationMs)
    }

    private fun scheduleLongPress() {
        removeCallbacks(longPressRunnable)
        postDelayed(longPressRunnable, longPressTimeoutMs)
    }

    private fun cancelPendingLongPress() {
        removeCallbacks(longPressRunnable)
    }

    private fun shouldIgnoreLongPress(): Boolean {
        return scaleGestureDetector.isInProgress ||
            scalingInProgress ||
            hadMultiTouchInGesture ||
            dragExceededSlop ||
            activePointerCount > 1
    }

    private fun updateDrawMatrix() {
        val currentBitmap = bitmap ?: return
        if (width <= 0 || height <= 0) return
        updateImageRect()
        val src = RectF(0f, 0f, currentBitmap.width.toFloat(), currentBitmap.height.toFloat())
        drawMatrix.reset()
        drawMatrix.setRectToRect(src, imageRect, Matrix.ScaleToFit.FILL)
    }

    private fun updateImageRect() {
        val widthF = width.toFloat()
        val heightF = height.toFloat()
        if (widthF <= 0f || heightF <= 0f) return
        val padding = if (shadowEnabled) glowPaddingPx else 0f
        imageRect.set(
            padding,
            padding,
            widthF - padding,
            heightF - padding
        )
    }

    private fun drawBlueGlow(canvas: Canvas, radius: Float) {
        glowRect.set(
            imageRect.left,
            imageRect.top,
            imageRect.right,
            imageRect.bottom
        )

        // 各层光晕与内容圆角保持同心递增，避免直角框套圆角图或圆角图四角溢出尖角
        val ambientRadius = if (radius > 0f) radius + 6f * density else 0f
        val spreadRadius = if (radius > 0f) radius + 3.5f * density else 0f
        val outerRadius = if (radius > 0f) radius + 2.5f * density else 0f
        val midRadius = if (radius > 0f) radius + 1f * density else 0f

        canvas.drawRoundRect(glowRect, ambientRadius, ambientRadius, glowAmbientPaint)
        canvas.drawRoundRect(glowRect, spreadRadius, spreadRadius, glowSpreadPaint)

        glowOuterPaint.strokeWidth = max(5f * density, width * 0.01f)
        glowOuterPaint.color = 0x995CB8FF.toInt()
        canvas.drawRoundRect(glowRect, outerRadius, outerRadius, glowOuterPaint)

        glowMidPaint.strokeWidth = max(2.2f * density, width * 0.0045f)
        glowMidPaint.color = 0xDE6FD0FF.toInt()
        canvas.drawRoundRect(glowRect, midRadius, midRadius, glowMidPaint)

        glowInnerPaint.strokeWidth = max(1.2f * density, width * 0.0025f)
        glowInnerPaint.color = 0xFFB9F2FF.toInt()
        canvas.drawRoundRect(glowRect, radius, radius, glowInnerPaint)
    }

    private fun axisScaleFactor(currentSpan: Float, previousSpan: Float): Float {
        if (previousSpan <= 1f || currentSpan <= 1f) {
            return 1f
        }
        return (currentSpan / previousSpan).coerceIn(0.7f, 1.45f)
    }

    private fun resolveDragResizeMode(touchX: Float, touchY: Float): DragResizeMode? {
        val currentBitmap = bitmap ?: return null
        if (currentBitmap.width <= 0 || currentBitmap.height <= 0) {
            return null
        }
        val nearRight = touchX >= imageRect.right - resizeHandleInsetPx
        val nearBottom = touchY >= imageRect.bottom - resizeHandleInsetPx
        return when {
            nearRight && nearBottom -> DragResizeMode.BOTTOM_RIGHT
            scaleMode == PinScaleMode.FREE_SCALE && nearRight -> DragResizeMode.RIGHT
            scaleMode == PinScaleMode.FREE_SCALE && nearBottom -> DragResizeMode.BOTTOM
            else -> null
        }
    }
}
