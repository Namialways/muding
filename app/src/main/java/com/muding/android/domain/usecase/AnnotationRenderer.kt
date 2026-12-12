package com.muding.android.domain.usecase

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.muding.android.domain.model.DrawingPath
import com.muding.android.presentation.editor.MosaicShaderHelper
import com.muding.android.presentation.editor.computeArrowGeometry

class AnnotationRenderer {

    fun render(
        originalBitmap: Bitmap,
        paths: List<DrawingPath>,
        sourceCanvasSize: Size,
        scaledDensity: Float
    ): Bitmap {
        val resultBitmap = Bitmap.createBitmap(
            originalBitmap.width,
            originalBitmap.height,
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(resultBitmap)
        canvas.drawBitmap(originalBitmap, 0f, 0f, null)

        val safeCanvasWidth = sourceCanvasSize.width.takeIf { it > 0f } ?: originalBitmap.width.toFloat()
        val safeCanvasHeight = sourceCanvasSize.height.takeIf { it > 0f } ?: originalBitmap.height.toFloat()
        val scaleX = originalBitmap.width / safeCanvasWidth
        val scaleY = originalBitmap.height / safeCanvasHeight
        val scaleAverage = (scaleX + scaleY) / 2f

        val paint = Paint().apply {
            isAntiAlias = true
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        val hasMosaic = paths.any { it is DrawingPath.MosaicPath }
        val mosaicBitmap = if (hasMosaic) {
            MosaicShaderHelper.createMosaicBitmap(originalBitmap)
        } else {
            null
        }

        try {
        paths.forEach { path ->
            when (path) {
                is DrawingPath.PenPath -> {
                    paint.color = path.color.toArgb()
                    paint.strokeWidth = path.strokeWidth * scaleAverage
                    paint.style = Paint.Style.STROKE
                    val scaledPath = android.graphics.Path(path.path.asAndroidPath())
                    scaledPath.transform(
                        android.graphics.Matrix().apply {
                            setScale(scaleX, scaleY)
                        }
                    )
                    canvas.drawPath(scaledPath, paint)
                }

                is DrawingPath.MosaicPath -> {
                    val mosaic = mosaicBitmap ?: return@forEach
                    val mosaicPaint = MosaicShaderHelper.createMosaicPaint(
                        mosaicBitmap = mosaic,
                        targetWidthPx = originalBitmap.width.toFloat(),
                        targetHeightPx = originalBitmap.height.toFloat(),
                        strokeWidthPx = path.strokeWidth * scaleAverage
                    )
                    val scaledPath = android.graphics.Path(path.path.asAndroidPath())
                    scaledPath.transform(
                        android.graphics.Matrix().apply {
                            setScale(scaleX, scaleY)
                        }
                    )
                    canvas.drawPath(scaledPath, mosaicPaint)
                }

                is DrawingPath.ArrowPath -> {
                    paint.color = path.color.toArgb()
                    paint.strokeWidth = path.strokeWidth * scaleAverage
                    paint.style = Paint.Style.STROKE
                    drawArrow(
                        canvas = canvas,
                        paint = paint,
                        startX = path.start.x * scaleX,
                        startY = path.start.y * scaleY,
                        endX = path.end.x * scaleX,
                        endY = path.end.y * scaleY
                    )
                }

                is DrawingPath.RectanglePath -> {
                    paint.color = path.color.toArgb()
                    paint.strokeWidth = path.strokeWidth * scaleAverage
                    paint.style = if (path.filled) Paint.Style.FILL else Paint.Style.STROKE
                    val left = path.topLeft.x * scaleX
                    val top = path.topLeft.y * scaleY
                    val right = path.bottomRight.x * scaleX
                    val bottom = path.bottomRight.y * scaleY
                    val centerX = (left + right) / 2f
                    val centerY = (top + bottom) / 2f
                    canvas.save()
                    canvas.rotate(path.rotation, centerX, centerY)
                    canvas.drawRect(left, top, right, bottom, paint)
                    canvas.restore()
                }

                is DrawingPath.CirclePath -> {
                    paint.color = path.color.toArgb()
                    paint.strokeWidth = path.strokeWidth * scaleAverage
                    paint.style = if (path.filled) Paint.Style.FILL else Paint.Style.STROKE
                    canvas.drawCircle(
                        path.center.x * scaleX,
                        path.center.y * scaleY,
                        path.radius * scaleAverage,
                        paint
                    )
                }

                is DrawingPath.TextPath -> {
                    val textPaint = TextPaint(paint).apply {
                        color = path.color.toArgb()
                        style = Paint.Style.FILL
                        textSize = path.fontSize * path.scale * scaledDensity * scaleAverage
                    }
                    val strokePaint = if (path.outlineEnabled) {
                        TextPaint(textPaint).apply {
                            color = outlineColorFor(path.color).toArgb()
                            style = Paint.Style.STROKE
                            strokeJoin = Paint.Join.ROUND
                            strokeMiter = 10f
                            strokeWidth = (textSize / 8f).coerceAtLeast(2f)
                        }
                    } else {
                        null
                    }
                    val layoutWidth = path.text
                        .split('\n')
                        .maxOfOrNull { line -> textPaint.measureText(line).toInt() }
                        ?.coerceAtLeast(1) ?: 1
                    val staticLayout = StaticLayout.Builder
                        .obtain(path.text, 0, path.text.length, textPaint, layoutWidth)
                        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                        .setIncludePad(false)
                        .build()
                    val outlineLayout = strokePaint?.let {
                        StaticLayout.Builder
                            .obtain(path.text, 0, path.text.length, it, layoutWidth)
                            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                            .setIncludePad(false)
                            .build()
                    }
                    canvas.save()
                    canvas.translate(path.position.x * scaleX, path.position.y * scaleY)
                    canvas.rotate(path.rotation)
                    outlineLayout?.draw(canvas)
                    staticLayout.draw(canvas)
                    canvas.restore()
                }
            }
        }
        } finally {
            mosaicBitmap?.recycle()
        }

        return resultBitmap
    }

    private fun drawArrow(
        canvas: Canvas,
        paint: Paint,
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float
    ) {
        val geometry = computeArrowGeometry(
            start = Offset(startX, startY),
            end = Offset(endX, endY),
            strokeWidth = paint.strokeWidth
        )
        val originalStyle = paint.style
        paint.style = Paint.Style.STROKE
        if ((geometry.shaftEnd - Offset(startX, startY)).getDistance() > 0.5f) {
            canvas.drawLine(startX, startY, geometry.shaftEnd.x, geometry.shaftEnd.y, paint)
        }
        val headPath = android.graphics.Path().apply {
            moveTo(geometry.tip.x, geometry.tip.y)
            lineTo(geometry.leftWing.x, geometry.leftWing.y)
            lineTo(geometry.rightWing.x, geometry.rightWing.y)
            close()
        }
        paint.style = Paint.Style.FILL
        canvas.drawPath(headPath, paint)
        paint.style = originalStyle
    }

    private fun outlineColorFor(color: androidx.compose.ui.graphics.Color): androidx.compose.ui.graphics.Color {
        return if (color.luminance() > 0.6f) {
            androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.92f)
        } else {
            androidx.compose.ui.graphics.Color.White.copy(alpha = 0.92f)
        }
    }
}
