package com.muding.android.presentation.editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import com.muding.android.domain.model.DrawingPath
import com.muding.android.domain.model.DrawingTool
import kotlin.math.max
import kotlin.math.min

data class EditorCanvasCallbacks(
    val onPathAdded: (DrawingPath) -> Unit,
    val onPathUpdated: (Int, DrawingPath) -> Unit,
    val onPathSelectionChanged: (Int?, DrawingPath?) -> Unit
)

fun tryStartDirectManipulation(
    interactionState: EditorCanvasInteractionState,
    pathHitTester: EditorPathHitTester,
    paths: List<DrawingPath>,
    selectedPathIndex: Int?,
    selectionHitRadius: Float,
    callbacks: EditorCanvasCallbacks,
    offset: Offset
): Boolean {
    val dragStartOffset = interactionState.moveGestureDownOffset ?: offset
    val selectedPath = selectedPathIndex?.let(paths::getOrNull)
    val activeHandle = selectedPath?.let { resizeHandleHit(it, dragStartOffset) }
    if (selectedPathIndex != null && activeHandle != null) {
        interactionState.resizingState = ActiveResizeState(selectedPathIndex, activeHandle)
        interactionState.originalDragPath = selectedPath
        interactionState.activePreviewPath = selectedPath
        callbacks.onPathSelectionChanged(selectedPathIndex, selectedPath)
        return true
    }

    if (
        selectedPathIndex != null &&
        selectedPath != null &&
        selectedPath !is DrawingPath.PenPath &&
        pathHitTester.isInteractivePathHit(selectedPath, dragStartOffset, selectionHitRadius)
    ) {
        interactionState.movingPathIndex = selectedPathIndex
        interactionState.originalDragPath = selectedPath
        interactionState.activePreviewPath = selectedPath
        callbacks.onPathSelectionChanged(selectedPathIndex, selectedPath)
        return true
    }

    val hitIndex = pathHitTester.hitEditableIndexAt(paths, dragStartOffset, selectionHitRadius)
    val hitPath = hitIndex?.let(paths::getOrNull)
    if (hitIndex != null && hitPath != null) {
        interactionState.movingPathIndex = hitIndex
        interactionState.originalDragPath = hitPath
        interactionState.activePreviewPath = hitPath
        callbacks.onPathSelectionChanged(hitIndex, hitPath)
        return true
    }

    return false
}

fun handleMoveDragStart(
    interactionState: EditorCanvasInteractionState,
    pathHitTester: EditorPathHitTester,
    paths: List<DrawingPath>,
    selectedPathIndex: Int?,
    selectionHitRadius: Float,
    callbacks: EditorCanvasCallbacks,
    fallbackOffset: Offset
) {
    val started = tryStartDirectManipulation(
        interactionState = interactionState,
        pathHitTester = pathHitTester,
        paths = paths,
        selectedPathIndex = selectedPathIndex,
        selectionHitRadius = selectionHitRadius,
        callbacks = callbacks,
        offset = fallbackOffset
    )
    if (!started) {
        callbacks.onPathSelectionChanged(null, null)
    }
}

fun handleMoveDrag(
    interactionState: EditorCanvasInteractionState,
    dragAmount: Offset,
    touch: Offset
) {
    val activeResize = interactionState.resizingState
    when {
        activeResize != null -> {
            val path = interactionState.activePreviewPath ?: interactionState.originalDragPath ?: return
            interactionState.activePreviewPath = resizePath(path = path, handle = activeResize.handle, touch = touch)
        }

        interactionState.movingPathIndex != null -> {
            val path = interactionState.activePreviewPath ?: interactionState.originalDragPath ?: return
            interactionState.activePreviewPath = movePath(path, dragAmount)
        }
    }
}

fun handleMoveDragEnd(
    interactionState: EditorCanvasInteractionState,
    paths: List<DrawingPath>,
    callbacks: EditorCanvasCallbacks
) {
    val activeResize = interactionState.resizingState
    val movingIndex = interactionState.movingPathIndex
    val finalPreview = interactionState.activePreviewPath
    
    when {
        activeResize != null && finalPreview != null -> {
            callbacks.onPathUpdated(activeResize.index, finalPreview)
            callbacks.onPathSelectionChanged(activeResize.index, finalPreview)
            interactionState.stageCommittedUpdatedPath(activeResize.index, finalPreview)
            return
        }

        movingIndex != null && finalPreview != null -> {
            callbacks.onPathUpdated(movingIndex, finalPreview)
            callbacks.onPathSelectionChanged(movingIndex, finalPreview)
            interactionState.stageCommittedUpdatedPath(movingIndex, finalPreview)
            return
        }

        activeResize != null -> {
            callbacks.onPathSelectionChanged(activeResize.index, paths.getOrNull(activeResize.index))
        }

        movingIndex != null -> {
            callbacks.onPathSelectionChanged(movingIndex, paths.getOrNull(movingIndex))
        }
    }
    interactionState.deferResetDragState()
}

fun handlePenDragStart(
    interactionState: EditorCanvasInteractionState,
    callbacks: EditorCanvasCallbacks,
    offset: Offset
) {
    callbacks.onPathSelectionChanged(null, null)
    interactionState.currentPenPoints.clear()
    interactionState.currentPenPoints.add(offset)
    interactionState.currentPath = buildSmoothPenPath(interactionState.currentPenPoints)
    interactionState.pathVersion++
}

fun handlePenDrag(
    interactionState: EditorCanvasInteractionState,
    position: Offset
) {
    val points = interactionState.currentPenPoints
    val previous = points.lastOrNull()
    if (previous != null && (position - previous).getDistance() < 1.5f) {
        return
    }
    points.add(position)
    val path = interactionState.currentPath
    if (path != null && points.size >= 3) {
        val control = points[points.lastIndex - 1]
        val midX = (control.x + position.x) / 2f
        val midY = (control.y + position.y) / 2f
        path.quadraticBezierTo(control.x, control.y, midX, midY)
    } else {
        interactionState.currentPath = buildSmoothPenPath(points)
    }
    interactionState.pathVersion++
}

fun handlePenDragEnd(
    interactionState: EditorCanvasInteractionState,
    currentColor: Color,
    strokeWidth: Float,
    callbacks: EditorCanvasCallbacks,
    baselinePathCount: Int = -1
) {
    val points = interactionState.currentPenPoints.toList()
    if (points.isNotEmpty()) {
        val smoothPath = buildSmoothPenPath(points)
        val newPenPath = DrawingPath.PenPath(
            path = smoothPath,
            color = currentColor,
            strokeWidth = strokeWidth,
            points = points
        )
        if (baselinePathCount >= 0) {
            interactionState.stageCommittedNewPath(newPenPath, baselinePathCount)
        } else {
            interactionState.deferResetDragState()
        }
        callbacks.onPathAdded(newPenPath)
        return
    }
    interactionState.deferResetDragState()
}

fun handleMosaicDragEnd(
    interactionState: EditorCanvasInteractionState,
    strokeWidth: Float,
    callbacks: EditorCanvasCallbacks,
    baselinePathCount: Int = -1
) {
    val points = interactionState.currentPenPoints.toList()
    if (points.isNotEmpty()) {
        val smoothPath = buildSmoothPenPath(points)
        val newMosaicPath = DrawingPath.MosaicPath(
            path = smoothPath,
            strokeWidth = strokeWidth,
            points = points
        )
        if (baselinePathCount >= 0) {
            interactionState.stageCommittedNewPath(newMosaicPath, baselinePathCount)
        } else {
            interactionState.deferResetDragState()
        }
        callbacks.onPathAdded(newMosaicPath)
        return
    }
    interactionState.deferResetDragState()
}

fun handleShapeDragStart(
    interactionState: EditorCanvasInteractionState,
    callbacks: EditorCanvasCallbacks,
    offset: Offset
) {
    callbacks.onPathSelectionChanged(null, null)
    interactionState.startPoint = offset
    interactionState.endPoint = offset
}

fun handleShapeOrManipulateDragStart(
    interactionState: EditorCanvasInteractionState,
    pathHitTester: EditorPathHitTester,
    paths: List<DrawingPath>,
    selectedPathIndex: Int?,
    selectionHitRadius: Float,
    callbacks: EditorCanvasCallbacks,
    offset: Offset
) {
    val startedManipulation = tryStartDirectManipulation(
        interactionState = interactionState,
        pathHitTester = pathHitTester,
        paths = paths,
        selectedPathIndex = selectedPathIndex,
        selectionHitRadius = selectionHitRadius,
        callbacks = callbacks,
        offset = offset
    )
    if (!startedManipulation) {
        handleShapeDragStart(
            interactionState = interactionState,
            callbacks = callbacks,
            offset = interactionState.moveGestureDownOffset ?: offset
        )
    }
}

fun handleShapeOrManipulateDrag(
    interactionState: EditorCanvasInteractionState,
    dragAmount: Offset,
    position: Offset
) {
    if (interactionState.resizingState != null || interactionState.movingPathIndex != null) {
        handleMoveDrag(
            interactionState = interactionState,
            dragAmount = dragAmount,
            touch = position
        )
    } else {
        handleShapeDrag(interactionState, position)
    }
}

fun handleShapeOrManipulateDragEnd(
    interactionState: EditorCanvasInteractionState,
    paths: List<DrawingPath>,
    currentTool: DrawingTool?,
    currentColor: Color,
    strokeWidth: Float,
    shapeFilled: Boolean,
    creationThreshold: Float,
    callbacks: EditorCanvasCallbacks
) {
    if (interactionState.resizingState != null || interactionState.movingPathIndex != null) {
        handleMoveDragEnd(
            interactionState = interactionState,
            paths = paths,
            callbacks = callbacks
        )
    } else {
        handleShapeDragEnd(
            interactionState = interactionState,
            currentTool = currentTool,
            currentColor = currentColor,
            strokeWidth = strokeWidth,
            shapeFilled = shapeFilled,
            creationThreshold = creationThreshold,
            callbacks = callbacks,
            baselinePathCount = paths.size
        )
    }
}

fun handleShapeDrag(
    interactionState: EditorCanvasInteractionState,
    position: Offset
) {
    interactionState.endPoint = position
}

fun handleShapeDragEnd(
    interactionState: EditorCanvasInteractionState,
    currentTool: DrawingTool?,
    currentColor: Color,
    strokeWidth: Float,
    shapeFilled: Boolean,
    creationThreshold: Float,
    callbacks: EditorCanvasCallbacks,
    baselinePathCount: Int = -1
) {
    val start = interactionState.startPoint
    val end = interactionState.endPoint
    if (start != null && end != null && (end - start).getDistance() >= creationThreshold) {
        val newPath = when (currentTool) {
            DrawingTool.ARROW -> DrawingPath.ArrowPath(
                start = start,
                end = end,
                color = currentColor,
                strokeWidth = strokeWidth
            )

            DrawingTool.RECTANGLE -> DrawingPath.RectanglePath(
                topLeft = Offset(min(start.x, end.x), min(start.y, end.y)),
                bottomRight = Offset(max(start.x, end.x), max(start.y, end.y)),
                color = currentColor,
                strokeWidth = strokeWidth,
                filled = shapeFilled
            )

            DrawingTool.CIRCLE -> DrawingPath.CirclePath(
                center = Offset((start.x + end.x) / 2f, (start.y + end.y) / 2f),
                radius = (end - start).getDistance() / 2f,
                color = currentColor,
                strokeWidth = strokeWidth,
                filled = shapeFilled
            )

            else -> null
        }
        if (newPath != null) {
            if (baselinePathCount >= 0) {
                interactionState.stageCommittedNewPath(newPath, baselinePathCount)
            } else {
                interactionState.deferResetDragState()
            }
            callbacks.onPathAdded(newPath)
            return
        }
    }
    interactionState.deferResetDragState()
}

fun handleTextDragStart(
    interactionState: EditorCanvasInteractionState,
    pathHitTester: EditorPathHitTester,
    paths: List<DrawingPath>,
    callbacks: EditorCanvasCallbacks,
    selectionHitRadius: Float,
    offset: Offset
) {
    val hitIndex = pathHitTester.hitIndexAt(
        paths = paths,
        offset = offset,
        radius = selectionHitRadius,
        tool = DrawingTool.TEXT
    )
    if (hitIndex != null) {
        val hitPath = paths.getOrNull(hitIndex)
        interactionState.movingPathIndex = hitIndex
        interactionState.originalDragPath = hitPath
        interactionState.activePreviewPath = hitPath
        callbacks.onPathSelectionChanged(hitIndex, hitPath)
    }
}

fun handleTextDrag(
    interactionState: EditorCanvasInteractionState,
    paths: List<DrawingPath>,
    dragAmount: Offset
) {
    val movingIndex = interactionState.movingPathIndex ?: return
    val path = interactionState.activePreviewPath
        ?: interactionState.originalDragPath
        ?: paths.getOrNull(movingIndex)
        ?: return
    interactionState.activePreviewPath = movePath(path, dragAmount)
}

fun handleTextDragEnd(
    interactionState: EditorCanvasInteractionState,
    paths: List<DrawingPath>,
    callbacks: EditorCanvasCallbacks
) {
    val movingIndex = interactionState.movingPathIndex
    val finalPreview = interactionState.activePreviewPath
    if (movingIndex != null && finalPreview != null) {
        callbacks.onPathUpdated(movingIndex, finalPreview)
        callbacks.onPathSelectionChanged(movingIndex, finalPreview)
    } else if (movingIndex != null) {
        callbacks.onPathSelectionChanged(movingIndex, paths.getOrNull(movingIndex))
    }
    interactionState.deferResetDragState()
}

fun handleMoveTap(
    pathHitTester: EditorPathHitTester,
    paths: List<DrawingPath>,
    selectionHitRadius: Float,
    callbacks: EditorCanvasCallbacks,
    offset: Offset
) {
    val hitIndex = pathHitTester.hitEditableIndexAt(paths, offset, selectionHitRadius)
    callbacks.onPathSelectionChanged(hitIndex, hitIndex?.let(paths::getOrNull))
}

fun handleMoveTextEditRequest(
    pathHitTester: EditorPathHitTester,
    paths: List<DrawingPath>,
    selectionHitRadius: Float,
    callbacks: EditorCanvasCallbacks,
    textEditState: EditorTextEditState,
    offset: Offset
) {
    val hitIndex = pathHitTester.hitEditableIndexAt(paths, offset, selectionHitRadius)
    val path = hitIndex?.let { paths.getOrNull(it) as? DrawingPath.TextPath }
    if (path != null) {
        callbacks.onPathSelectionChanged(hitIndex, path)
        textEditState.open(hitIndex, path.position, path.text)
    }
}

fun handleTextToolTap(
    pathHitTester: EditorPathHitTester,
    paths: List<DrawingPath>,
    selectionHitRadius: Float,
    selectedPathIndex: Int?,
    callbacks: EditorCanvasCallbacks,
    textEditState: EditorTextEditState,
    offset: Offset
) {
    val hitIndex = pathHitTester.hitIndexAt(
        paths = paths,
        offset = offset,
        radius = selectionHitRadius,
        tool = DrawingTool.TEXT
    )
    val path = hitIndex?.let { paths.getOrNull(it) as? DrawingPath.TextPath }
    if (path != null) {
        callbacks.onPathSelectionChanged(hitIndex, path)
    } else {
        val hadSelection = selectedPathIndex != null
        callbacks.onPathSelectionChanged(null, null)
        if (!hadSelection) {
            textEditState.open(null, offset, "")
        }
    }
}

fun handleTextToolDoubleTap(
    pathHitTester: EditorPathHitTester,
    paths: List<DrawingPath>,
    selectionHitRadius: Float,
    callbacks: EditorCanvasCallbacks,
    textEditState: EditorTextEditState,
    offset: Offset
) {
    val hitIndex = pathHitTester.hitIndexAt(
        paths = paths,
        offset = offset,
        radius = selectionHitRadius,
        tool = DrawingTool.TEXT
    )
    val path = hitIndex?.let { paths.getOrNull(it) as? DrawingPath.TextPath }
    if (path != null) {
        callbacks.onPathSelectionChanged(hitIndex, path)
        textEditState.open(hitIndex, path.position, path.text)
    } else {
        callbacks.onPathSelectionChanged(null, null)
        textEditState.open(null, offset, "")
    }
}

fun handleSelectionTransform(
    interactionState: EditorCanvasInteractionState,
    currentTool: DrawingTool?,
    selectedPathIndex: Int?,
    paths: List<DrawingPath>,
    pan: Offset,
    zoom: Float,
    rotation: Float
) {
    if (currentTool != DrawingTool.MOVE) return
    val index = selectedPathIndex ?: return
    val path = interactionState.activePreviewPath ?: paths.getOrNull(index) ?: return
    
    // Check if we just started a multi-touch transform from an idle selection
    // without a dragStart firing first. If so, initialize the original drag state
    if (interactionState.activePreviewPath == null) {
        interactionState.originalDragPath = path
    }

    when (path) {
        is DrawingPath.TextPath -> {
            if (pan == Offset.Zero && zoom == 1f && rotation == 0f) return
            interactionState.activePreviewPath = path.copy(
                position = path.position + pan,
                scale = (path.scale * zoom).coerceIn(0.5f, 6f),
                rotation = normalizeRotation(path.rotation + rotation)
            )
        }

        is DrawingPath.RectanglePath -> {
            if (pan == Offset.Zero && zoom == 1f && rotation == 0f) return
            interactionState.activePreviewPath = transformRectangle(path, pan, zoom, rotation)
        }

        is DrawingPath.CirclePath -> {
            if (pan == Offset.Zero && zoom == 1f) return
            interactionState.activePreviewPath = path.copy(
                center = path.center + pan,
                radius = (path.radius * zoom).coerceAtLeast(MIN_CIRCLE_RADIUS)
            )
        }

        is DrawingPath.ArrowPath -> {
            if (pan == Offset.Zero && zoom == 1f && rotation == 0f) return
            interactionState.activePreviewPath = transformArrow(path, pan, zoom, rotation)
        }

        else -> Unit
    }
}
