package com.muding.android.service

import com.muding.android.domain.usecase.FloatingBallLastPosition
import kotlin.math.roundToInt

data class FloatingBallInitialPosition(
    val x: Int,
    val y: Int
)

object FloatingBallInitialPositioning {
    const val IDLE_DOCK_DELAY_MS = 1_200L
    private const val HALF_HIDE_FRACTION = 0.45f

    fun resolve(
        screenWidth: Int,
        screenHeight: Int,
        ballSizePx: Int,
        savedPosition: FloatingBallLastPosition?
    ): FloatingBallInitialPosition {
        val maxX = (screenWidth - ballSizePx).coerceAtLeast(0)
        val maxY = (screenHeight - ballSizePx).coerceAtLeast(0)
        val x = savedPosition?.x?.coerceIn(0, maxX) ?: maxX
        val y = savedPosition?.y?.coerceIn(0, maxY) ?: (maxY / 2)
        return FloatingBallInitialPosition(x, y)
    }

    fun resolveDockedHalfHiddenX(
        currentX: Int,
        screenWidth: Int,
        ballWidthPx: Int
    ): Int {
        val safeBallWidth = ballWidthPx.coerceAtLeast(1)
        val hideOffset = (safeBallWidth * HALF_HIDE_FRACTION).roundToInt()
        val maxVisibleX = (screenWidth - safeBallWidth).coerceAtLeast(0)
        return if (currentX < maxVisibleX / 2) {
            -hideOffset
        } else {
            maxVisibleX + hideOffset
        }
    }

    fun resolveDockedOpacity(
        baseOpacity: Float,
        isHalfHidden: Boolean
    ): Float {
        if (!isHalfHidden) return baseOpacity
        return (baseOpacity * 0.55f).coerceIn(0.32f, 0.62f)
    }
}
