package com.muding.android.presentation.editor

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal const val VIEWPORT_MIN_SCALE = 0.5f
internal const val VIEWPORT_MAX_SCALE = 6f
internal const val VIEWPORT_ROTATION_SNAP_THRESHOLD_DEGREES = 4.5f

@Stable
class EditorViewportState {
    var scale by mutableFloatStateOf(1f)
    var offset by mutableStateOf(Offset.Zero)
    var rotation by mutableFloatStateOf(0f)

    val isTransformed: Boolean
        get() = abs(scale - 1f) > 0.01f ||
            offset.getDistance() > 1f ||
            abs(rotation) > 0.1f

    fun reset() {
        scale = 1f
        offset = Offset.Zero
        rotation = 0f
    }
}

internal data class ViewportTransformResult(
    val scale: Float,
    val offset: Offset,
    val rotation: Float
)

internal fun applyViewportTransformGesture(
    currentScale: Float,
    currentOffset: Offset,
    currentRotation: Float,
    centroid: Offset,
    stageCenter: Offset,
    pan: Offset,
    zoom: Float,
    rotationDelta: Float,
    stageWidthPx: Float,
    stageHeightPx: Float,
    contentWidthPx: Float,
    contentHeightPx: Float
): ViewportTransformResult {
    val safeScale = currentScale.coerceIn(VIEWPORT_MIN_SCALE, VIEWPORT_MAX_SCALE)
    val nextScale = (safeScale * zoom).coerceIn(VIEWPORT_MIN_SCALE, VIEWPORT_MAX_SCALE)
    val scaleRatio = nextScale / safeScale
    val nextRotation = normalizeViewportRotation(currentRotation + rotationDelta)

    val centroidFromCenter = centroid - stageCenter
    val relative = centroidFromCenter - currentOffset
    val transformedRelative = rotateViewportOffset(relative, rotationDelta) * scaleRatio
    val rawOffset = centroidFromCenter - transformedRelative + pan

    val maxOffsetX = (stageWidthPx * 0.45f + contentWidthPx * nextScale * 0.35f).coerceAtLeast(120f)
    val maxOffsetY = (stageHeightPx * 0.45f + contentHeightPx * nextScale * 0.35f).coerceAtLeast(120f)

    return ViewportTransformResult(
        scale = nextScale,
        offset = Offset(
            x = rawOffset.x.coerceIn(-maxOffsetX, maxOffsetX),
            y = rawOffset.y.coerceIn(-maxOffsetY, maxOffsetY)
        ),
        rotation = nextRotation
    )
}

internal fun normalizeViewportRotation(degrees: Float): Float {
    var normalized = degrees % 360f
    if (normalized > 180f) normalized -= 360f
    if (normalized <= -180f) normalized += 360f
    return normalized
}

internal fun snapViewportRotationIfClose(
    degrees: Float,
    thresholdDegrees: Float = VIEWPORT_ROTATION_SNAP_THRESHOLD_DEGREES
): Float {
    val normalized = normalizeViewportRotation(degrees)
    val nearestRightAngle = (normalized / 90f).roundToInt() * 90f
    return if (abs(normalized - nearestRightAngle) <= thresholdDegrees) {
        normalizeViewportRotation(nearestRightAngle)
    } else {
        normalized
    }
}

internal fun rotateViewportOffset(offset: Offset, degrees: Float): Offset {
    if (degrees == 0f) return offset
    val radians = Math.toRadians(degrees.toDouble())
    val cosA = cos(radians).toFloat()
    val sinA = sin(radians).toFloat()
    return Offset(
        x = offset.x * cosA - offset.y * sinA,
        y = offset.x * sinA + offset.y * cosA
    )
}

internal fun stageToCanvasOffset(
    stagePoint: Offset,
    stageCenter: Offset,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
    scale: Float,
    offset: Offset,
    rotationDegrees: Float
): Offset {
    val safeScale = scale.coerceAtLeast(0.01f)
    val relativeToTransformedCenter = stagePoint - stageCenter - offset
    val unrotated = rotateViewportOffset(relativeToTransformedCenter, -rotationDegrees)
    val unscaled = unrotated / safeScale
    return unscaled + Offset(canvasWidthPx / 2f, canvasHeightPx / 2f)
}

internal fun canvasToStageOffset(
    canvasPoint: Offset,
    stageCenter: Offset,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
    scale: Float,
    offset: Offset,
    rotationDegrees: Float
): Offset {
    val centered = (canvasPoint - Offset(canvasWidthPx / 2f, canvasHeightPx / 2f)) * scale
    val rotated = rotateViewportOffset(centered, rotationDegrees)
    return stageCenter + offset + rotated
}

internal fun stageToCanvasDelta(
    stageDelta: Offset,
    scale: Float,
    rotationDegrees: Float
): Offset {
    val safeScale = scale.coerceAtLeast(0.01f)
    return rotateViewportOffset(stageDelta, -rotationDegrees) / safeScale
}
