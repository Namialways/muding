package com.muding.android.presentation.editor

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader

/**
 * 生成与原图同尺寸的像素化马赛克纹理，并提供映射到任意目标画布尺寸的 BitmapShader 画笔。
 * 预览层与导出层共享同一套像素化算法，保证所见即所得。
 */
internal object MosaicShaderHelper {

    fun createMosaicBitmap(source: Bitmap, blockSizePx: Int = DEFAULT_BLOCK_SIZE_PX): Bitmap {
        val width = source.width.coerceAtLeast(1)
        val height = source.height.coerceAtLeast(1)
        val safeBlock = resolveBlockSizePx(width, height, blockSizePx)
        val smallWidth = (width / safeBlock).coerceAtLeast(1)
        val smallHeight = (height / safeBlock).coerceAtLeast(1)

        val downsampled = Bitmap.createScaledBitmap(source, smallWidth, smallHeight, true)
        val mosaic = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(mosaic)
        val nearestPaint = Paint().apply {
            isFilterBitmap = false
            isDither = false
        }
        canvas.drawBitmap(
            downsampled,
            Rect(0, 0, smallWidth, smallHeight),
            Rect(0, 0, width, height),
            nearestPaint
        )
        if (downsampled !== source) {
            downsampled.recycle()
        }
        return mosaic
    }

    fun resolveBlockSizePx(imageWidth: Int, imageHeight: Int, preferredBlockPx: Int = DEFAULT_BLOCK_SIZE_PX): Int {
        val minSide = minOf(imageWidth, imageHeight).coerceAtLeast(1)
        val adaptive = (minSide / 42).coerceIn(10, 28)
        return maxOf(preferredBlockPx.coerceAtLeast(6), adaptive)
    }

    fun createMosaicPaint(
        mosaicBitmap: Bitmap,
        targetWidthPx: Float,
        targetHeightPx: Float,
        strokeWidthPx: Float
    ): Paint {
        val shader = BitmapShader(mosaicBitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val bitmapW = mosaicBitmap.width.coerceAtLeast(1).toFloat()
        val bitmapH = mosaicBitmap.height.coerceAtLeast(1).toFloat()
        val matrix = Matrix().apply {
            setScale(
                targetWidthPx.coerceAtLeast(1f) / bitmapW,
                targetHeightPx.coerceAtLeast(1f) / bitmapH
            )
        }
        shader.setLocalMatrix(matrix)
        return Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.shader = shader
            this.style = Paint.Style.STROKE
            this.strokeWidth = strokeWidthPx
            this.strokeCap = Paint.Cap.ROUND
            this.strokeJoin = Paint.Join.ROUND
        }
    }

    const val DEFAULT_BLOCK_SIZE_PX = 16
    const val DEFAULT_MOSAIC_STROKE_WIDTH = 28f
}
