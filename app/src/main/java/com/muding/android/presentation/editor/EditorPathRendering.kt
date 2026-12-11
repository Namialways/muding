package com.muding.android.presentation.editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import com.muding.android.domain.model.DrawingPath
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

internal data class ArrowRenderGeometry(
    val shaftEnd: Offset,
    val tip: Offset,
    val leftWing: Offset,
    val rightWing: Offset
)

internal fun computeArrowGeometry(
    start: Offset,
    end: Offset,
    strokeWidth: Float
): ArrowRenderGeometry {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val totalLength = hypot(dx.toDouble(), dy.toDouble()).toFloat()
    val angle = atan2(dy.toDouble(), dx.toDouble())
    val desiredHeadLength = (strokeWidth * 3.4f).coerceIn(18f, 54f)
    val headLength = if (totalLength > 1f) {
        desiredHeadLength.coerceAtMost(totalLength * 0.55f)
    } else {
        desiredHeadLength
    }
    val wingHalfAngle = PI / 7.2
    val leftWing = Offset(
        x = (end.x - headLength * cos(angle - wingHalfAngle)).toFloat(),
        y = (end.y - headLength * sin(angle - wingHalfAngle)).toFloat()
    )
    val rightWing = Offset(
        x = (end.x - headLength * cos(angle + wingHalfAngle)).toFloat(),
        y = (end.y - headLength * sin(angle + wingHalfAngle)).toFloat()
    )
    val baseBackOffset = headLength * 0.72f
    val shaftEnd = if (totalLength > baseBackOffset) {
        Offset(
            x = (end.x - baseBackOffset * cos(angle)).toFloat(),
            y = (end.y - baseBackOffset * sin(angle)).toFloat()
        )
    } else {
        start
    }
    return ArrowRenderGeometry(
        shaftEnd = shaftEnd,
        tip = end,
        leftWing = leftWing,
        rightWing = rightWing
    )
}

internal fun buildSmoothPenPath(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    val first = points.first()
    path.moveTo(first.x, first.y)
    if (points.size == 1) {
        path.lineTo(first.x + 0.1f, first.y + 0.1f)
        return path
    }
    if (points.size == 2) {
        path.lineTo(points[1].x, points[1].y)
        return path
    }
    for (i in 1 until points.lastIndex) {
        val current = points[i]
        val next = points[i + 1]
        val midX = (current.x + next.x) / 2f
        val midY = (current.y + next.y) / 2f
        path.quadraticBezierTo(current.x, current.y, midX, midY)
    }
    val last = points.last()
    path.lineTo(last.x, last.y)
    return path
}

fun DrawScope.drawOutlinedText(
    textLayout: TextLayoutResult,
    topLeft: Offset,
    outlineColor: Color
) {
    val offsets = listOf(
        Offset(-2f, 0f),
        Offset(2f, 0f),
        Offset(0f, -2f),
        Offset(0f, 2f),
        Offset(-1.5f, -1.5f),
        Offset(-1.5f, 1.5f),
        Offset(1.5f, -1.5f),
        Offset(1.5f, 1.5f)
    )
    offsets.forEach { delta ->
        drawText(
            textLayoutResult = textLayout,
            topLeft = topLeft + delta,
            color = outlineColor
        )
    }
}

fun DrawScope.drawPathSelection(path: DrawingPath) {
    when (path) {
        is DrawingPath.ArrowPath -> drawArrowSelection(path)
        is DrawingPath.RectanglePath -> drawRectangleSelection(path)
        is DrawingPath.CirclePath -> drawCircleSelection(path)
        else -> {
            val bounds = boundsForPath(path) ?: return
            drawSelectionBounds(bounds, selectionAccentColor(path))
        }
    }
}

fun DrawScope.drawArrowSelection(path: DrawingPath.ArrowPath) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
    drawLine(
        color = Color.Black.copy(alpha = 0.28f),
        start = path.start,
        end = path.end,
        strokeWidth = 3f,
        pathEffect = dash
    )
    drawLine(
        color = Color.White.copy(alpha = 0.92f),
        start = path.start,
        end = path.end,
        strokeWidth = 1.5f,
        pathEffect = dash
    )
    drawHandle(path.start, path.color)
    drawHandle(path.end, path.color)
}

fun DrawScope.drawCircleSelection(path: DrawingPath.CirclePath) {
    drawCircle(
        color = Color.Black.copy(alpha = 0.26f),
        radius = path.radius,
        center = path.center,
        style = Stroke(width = 3.2f)
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.95f),
        radius = path.radius,
        center = path.center,
        style = Stroke(width = 1.6f)
    )
    val handles = listOf(
        Offset(path.center.x, path.center.y - path.radius),
        Offset(path.center.x, path.center.y + path.radius),
        Offset(path.center.x - path.radius, path.center.y),
        Offset(path.center.x + path.radius, path.center.y)
    )
    handles.forEach { pos ->
        drawHandle(pos, path.color)
    }
}

fun DrawScope.drawRectangleSelection(path: DrawingPath.RectanglePath) {
    val corners = rectangleCorners(path)
    val segments = corners.zipWithNext() + listOf(corners.last() to corners.first())
    segments.forEach { (start, end) ->
        drawLine(
            color = Color.Black.copy(alpha = 0.26f),
            start = start,
            end = end,
            strokeWidth = 3.2f
        )
        drawLine(
            color = Color.White.copy(alpha = 0.95f),
            start = start,
            end = end,
            strokeWidth = 1.6f
        )
    }

    val center = rectangleCenter(path)
    val tl = path.topLeft
    val br = path.bottomRight
    val handles = listOf(
        tl,
        Offset(br.x, tl.y),
        br,
        Offset(tl.x, br.y),
        Offset((tl.x + br.x) / 2f, tl.y),
        Offset((tl.x + br.x) / 2f, br.y),
        Offset(tl.x, (tl.y + br.y) / 2f),
        Offset(br.x, (tl.y + br.y) / 2f)
    ).map { rotatePointAround(it, center, path.rotation) }

    handles.forEach { pos ->
        drawHandle(pos, path.color)
    }
}

fun DrawScope.drawSelectionBounds(bounds: Rect, accent: Color) {
    drawRect(
        color = Color.Black.copy(alpha = 0.24f),
        topLeft = bounds.topLeft,
        size = bounds.size,
        style = Stroke(width = 3f)
    )
    drawRect(
        color = Color.White.copy(alpha = 0.95f),
        topLeft = bounds.topLeft,
        size = bounds.size,
        style = Stroke(width = 1.5f)
    )
    val handles = listOf(
        bounds.topLeft,
        Offset(bounds.right, bounds.top),
        Offset(bounds.left, bounds.bottom),
        bounds.bottomRight
    )
    handles.forEach { handle ->
        drawHandle(handle, accent)
    }
}

fun DrawScope.drawHandle(center: Offset, accent: Color, radius: Float = 7f) {
    drawCircle(
        color = Color.Black.copy(alpha = 0.22f),
        radius = radius + 2f,
        center = Offset(center.x, center.y + 1.5f),
        style = Fill
    )
    drawCircle(color = Color.White, radius = radius, center = center, style = Fill)
    drawCircle(color = accent, radius = radius - 1.5f, center = center, style = Stroke(width = 2.2f))
}

fun outlineColorFor(color: Color): Color {
    val luminance = (0.299f * color.red) + (0.587f * color.green) + (0.114f * color.blue)
    return if (luminance > 0.6f) Color.Black.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.92f)
}

fun DrawScope.drawTextSelection(path: DrawingPath.TextPath, layout: TextLayoutResult) {
    rotate(path.rotation, pivot = path.position) {
        drawSelectionBounds(
            bounds = Rect(
                left = path.position.x,
                top = path.position.y,
                right = path.position.x + layout.size.width,
                bottom = path.position.y + layout.size.height
            ),
            accent = path.color
        )
    }
}

fun DrawScope.drawArrow(start: Offset, end: Offset, color: Color, strokeWidth: Float) {
    val geometry = computeArrowGeometry(start, end, strokeWidth)

    if ((geometry.shaftEnd - start).getDistance() > 0.5f) {
        drawLine(
            color = color,
            start = start,
            end = geometry.shaftEnd,
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
    }

    val headPath = Path().apply {
        moveTo(geometry.tip.x, geometry.tip.y)
        lineTo(geometry.leftWing.x, geometry.leftWing.y)
        lineTo(geometry.rightWing.x, geometry.rightWing.y)
        close()
    }
    drawPath(path = headPath, color = color, style = Fill)
}
