package com.muding.android.presentation.editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.muding.android.domain.model.DrawingPath

private data class CanvasResizeScale(
    val x: Float,
    val y: Float
) {
    val scalar: Float = (x + y) / 2f
}

internal fun scaleDrawingPathForCanvasResize(
    path: DrawingPath,
    fromSize: Size,
    toSize: Size
): DrawingPath {
    val scale = canvasResizeScale(fromSize, toSize) ?: return path
    return when (path) {
        is DrawingPath.PenPath -> {
            val scaledPoints = path.points.map { it.scaleBy(scale) }
            path.copy(
                path = buildComposePath(scaledPoints),
                strokeWidth = path.strokeWidth * scale.scalar,
                points = scaledPoints
            )
        }

        is DrawingPath.MosaicPath -> {
            val scaledPoints = path.points.map { it.scaleBy(scale) }
            path.copy(
                path = buildComposePath(scaledPoints),
                strokeWidth = path.strokeWidth * scale.scalar,
                points = scaledPoints
            )
        }

        is DrawingPath.ArrowPath -> path.copy(
            start = path.start.scaleBy(scale),
            end = path.end.scaleBy(scale),
            strokeWidth = path.strokeWidth * scale.scalar
        )

        is DrawingPath.RectanglePath -> path.copy(
            topLeft = path.topLeft.scaleBy(scale),
            bottomRight = path.bottomRight.scaleBy(scale),
            strokeWidth = path.strokeWidth * scale.scalar
        )

        is DrawingPath.CirclePath -> path.copy(
            center = path.center.scaleBy(scale),
            radius = path.radius * scale.scalar,
            strokeWidth = path.strokeWidth * scale.scalar
        )

        is DrawingPath.TextPath -> path.copy(
            position = path.position.scaleBy(scale),
            fontSize = path.fontSize * scale.scalar
        )
    }
}

internal fun isUsableCanvasSize(size: Size): Boolean {
    return size.width > 0f && size.height > 0f
}

private fun canvasResizeScale(fromSize: Size, toSize: Size): CanvasResizeScale? {
    if (!isUsableCanvasSize(fromSize) || !isUsableCanvasSize(toSize)) return null
    if (fromSize == toSize) return null
    return CanvasResizeScale(
        x = toSize.width / fromSize.width,
        y = toSize.height / fromSize.height
    )
}

private fun Offset.scaleBy(scale: CanvasResizeScale): Offset {
    return Offset(x = x * scale.x, y = y * scale.y)
}
