package com.muding.android.presentation.editor

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import com.muding.android.domain.model.DrawingPath
import com.muding.android.domain.model.DrawingTool

private sealed interface MoveGestureOutcome {
    data class Drag(val change: PointerInputChange, val overSlop: Offset) : MoveGestureOutcome
    data object Tap : MoveGestureOutcome
    data object LongPress : MoveGestureOutcome
}

private suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.awaitMoveGestureOutcome(
    pointerId: PointerId,
    startPosition: Offset,
    touchSlopPx: Float,
    longPressTimeoutMs: Long
): MoveGestureOutcome {
    val deadlineNanos = System.nanoTime() + longPressTimeoutMs * 1_000_000L
    while (true) {
        val remainingMs = (deadlineNanos - System.nanoTime()) / 1_000_000L
        if (remainingMs <= 0) return MoveGestureOutcome.LongPress

        val event = withTimeoutOrNull(remainingMs) {
            awaitPointerEvent()
        } ?: return MoveGestureOutcome.LongPress

        val change = event.changes.firstOrNull { it.id == pointerId }
            ?: return MoveGestureOutcome.Tap
        if (!change.pressed) return MoveGestureOutcome.Tap

        val offset = change.position - startPosition
        if (offset.getDistance() > touchSlopPx) {
            return MoveGestureOutcome.Drag(change, offset)
        }
    }
}

fun Modifier.bindMoveModeGestures(
    latestPaths: State<List<DrawingPath>>,
    latestSelectedPathIndex: State<Int?>,
    toCanvasOffset: (Offset) -> Offset,
    toCanvasDelta: (Offset) -> Offset,
    interactionState: EditorCanvasInteractionState,
    pathHitTester: EditorPathHitTester,
    callbacks: EditorCanvasCallbacks,
    textEditState: EditorTextEditState,
    selectionHitRadius: Float
): Modifier = composed {
    val latestToCanvasOffset = rememberUpdatedState(toCanvasOffset)
    val latestToCanvasDelta = rememberUpdatedState(toCanvasDelta)
    val latestHitRadius = rememberUpdatedState(selectionHitRadius)

    this.pointerInput(Unit) {
        var lastTapTimeMs = 0L
        var lastTapPosition = Offset.Zero

        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val downPos = down.position
            val downTimeMs = down.uptimeMillis
            val canvasDown = latestToCanvasOffset.value(downPos)
            interactionState.moveGestureDownOffset = canvasDown

            val outcome = awaitMoveGestureOutcome(
                pointerId = down.id,
                startPosition = downPos,
                touchSlopPx = viewConfiguration.touchSlop,
                longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis
            )

            when (outcome) {
                is MoveGestureOutcome.Drag -> {
                    handleMoveDragStart(
                        interactionState = interactionState,
                        pathHitTester = pathHitTester,
                        paths = latestPaths.value,
                        selectedPathIndex = latestSelectedPathIndex.value,
                        selectionHitRadius = latestHitRadius.value,
                        callbacks = callbacks,
                        fallbackOffset = canvasDown
                    )
                    handleMoveDrag(
                        interactionState = interactionState,
                        dragAmount = latestToCanvasDelta.value(outcome.overSlop),
                        touch = latestToCanvasOffset.value(outcome.change.position)
                    )
                    outcome.change.consume()

                    drag(outcome.change.id) { change ->
                        val pointerCount = currentEvent.changes.count { it.pressed }
                        if (pointerCount >= 2) {
                            val pan = currentEvent.calculatePan()
                            val zoom = currentEvent.calculateZoom()
                            val rotation = currentEvent.calculateRotation()
                            handleSelectionTransform(
                                interactionState = interactionState,
                                currentTool = DrawingTool.MOVE,
                                selectedPathIndex = latestSelectedPathIndex.value,
                                paths = latestPaths.value,
                                pan = latestToCanvasDelta.value(pan),
                                zoom = zoom,
                                rotation = rotation
                            )
                        } else {
                            handleMoveDrag(
                                interactionState = interactionState,
                                dragAmount = latestToCanvasDelta.value(change.positionChange()),
                                touch = latestToCanvasOffset.value(change.position)
                            )
                        }
                        change.consume()
                    }
                    handleMoveDragEnd(
                        interactionState = interactionState,
                        paths = latestPaths.value,
                        callbacks = callbacks
                    )
                    lastTapTimeMs = 0L
                }

                is MoveGestureOutcome.LongPress -> {
                    handleMoveTextEditRequest(
                        pathHitTester = pathHitTester,
                        paths = latestPaths.value,
                        selectionHitRadius = latestHitRadius.value,
                        callbacks = callbacks,
                        textEditState = textEditState,
                        offset = canvasDown
                    )
                    do {
                        val event = awaitPointerEvent()
                    } while (event.changes.any { it.pressed })
                    interactionState.resetDragState()
                    lastTapTimeMs = 0L
                }

                is MoveGestureOutcome.Tap -> {
                    val isDoubleTap =
                        (downTimeMs - lastTapTimeMs) < viewConfiguration.doubleTapTimeoutMillis &&
                            (downPos - lastTapPosition).getDistance() < viewConfiguration.touchSlop * 2

                    if (isDoubleTap) {
                        handleMoveTextEditRequest(
                            pathHitTester = pathHitTester,
                            paths = latestPaths.value,
                            selectionHitRadius = latestHitRadius.value,
                            callbacks = callbacks,
                            textEditState = textEditState,
                            offset = canvasDown
                        )
                        lastTapTimeMs = 0L
                    } else {
                        handleMoveTap(
                            pathHitTester = pathHitTester,
                            paths = latestPaths.value,
                            selectionHitRadius = latestHitRadius.value,
                            callbacks = callbacks,
                            offset = canvasDown
                        )
                        lastTapTimeMs = downTimeMs
                        lastTapPosition = downPos
                    }
                    interactionState.resetDragState()
                }
            }
            interactionState.moveGestureDownOffset = null
        }
    }
}

fun Modifier.bindCanvasInteropInput(
    currentTool: DrawingTool?,
    interactionState: EditorCanvasInteractionState,
    latestPaths: State<List<DrawingPath>>,
    toCanvasOffset: (Offset) -> Offset,
    eraserMode: EraserMode,
    eraserSize: Float,
    onPathReplaced: (Int, List<DrawingPath>) -> Unit,
    onPathRemoved: (Int) -> Unit
): Modifier = composed {
    val latestToCanvasOffset = rememberUpdatedState(toCanvasOffset)
    val latestOnPathReplaced = rememberUpdatedState(onPathReplaced)
    val latestOnPathRemoved = rememberUpdatedState(onPathRemoved)

    pointerInput(currentTool, eraserMode, eraserSize) {
        awaitEachGesture {
            if (currentTool != DrawingTool.ERASER) {
                // 在 Initial pass 第一时间记录精确落点（不消费事件），避免原生 MotionEvent 在旋转/缩放下丢失逆矩阵
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                interactionState.moveGestureDownOffset = latestToCanvasOffset.value(down.position)
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.changes.none { it.pressed }) {
                        break
                    }
                }
                interactionState.moveGestureDownOffset = null
            } else {
                val down = awaitFirstDown(requireUnconsumed = false)
                val firstTouch = latestToCanvasOffset.value(down.position)
                interactionState.eraserPreviewCenter = firstTouch
                erasePathAt(
                    touch = firstTouch,
                    paths = latestPaths.value,
                    eraserMode = eraserMode,
                    eraserSize = eraserSize,
                    onPathReplaced = latestOnPathReplaced.value,
                    onPathRemoved = latestOnPathRemoved.value
                )
                down.consume()

                while (true) {
                    val event = awaitPointerEvent()
                    val active = event.changes.firstOrNull { it.id == down.id }
                        ?: event.changes.firstOrNull { it.pressed }
                    if (active == null || !active.pressed) {
                        break
                    }
                    val touch = latestToCanvasOffset.value(active.position)
                    interactionState.eraserPreviewCenter = touch
                    erasePathAt(
                        touch = touch,
                        paths = latestPaths.value,
                        eraserMode = eraserMode,
                        eraserSize = eraserSize,
                        onPathReplaced = latestOnPathReplaced.value,
                        onPathRemoved = latestOnPathRemoved.value
                    )
                    active.consume()
                }
                interactionState.eraserPreviewCenter = null
            }
        }
    }
}

fun Modifier.bindCanvasDragGestures(
    currentTool: DrawingTool?,
    latestPaths: State<List<DrawingPath>>,
    latestSelectedPathIndex: State<Int?>,
    currentColor: Color,
    strokeWidth: Float,
    mosaicSize: Float,
    shapeFilled: Boolean,
    toCanvasOffset: (Offset) -> Offset,
    toCanvasDelta: (Offset) -> Offset,
    interactionState: EditorCanvasInteractionState,
    pathHitTester: EditorPathHitTester,
    callbacks: EditorCanvasCallbacks,
    selectionHitRadius: Float,
    creationThreshold: Float
): Modifier = composed {
    val latestToCanvasOffset = rememberUpdatedState(toCanvasOffset)
    val latestToCanvasDelta = rememberUpdatedState(toCanvasDelta)
    val latestHitRadius = rememberUpdatedState(selectionHitRadius)
    val latestCallbacks = rememberUpdatedState(callbacks)

    pointerInput(currentTool, strokeWidth, mosaicSize, currentColor, shapeFilled) {
        when (currentTool) {
            DrawingTool.MOVE -> Unit

            DrawingTool.PEN -> detectDragGestures(
                onDragStart = { offset ->
                    handlePenDragStart(
                        interactionState = interactionState,
                        callbacks = latestCallbacks.value,
                        offset = interactionState.moveGestureDownOffset ?: latestToCanvasOffset.value(offset)
                    )
                },
                onDrag = { change, _ ->
                    handlePenDrag(interactionState, latestToCanvasOffset.value(change.position))
                    change.consume()
                },
                onDragEnd = {
                    handlePenDragEnd(
                        interactionState = interactionState,
                        currentColor = currentColor,
                        strokeWidth = strokeWidth,
                        callbacks = latestCallbacks.value,
                        baselinePathCount = latestPaths.value.size
                    )
                },
                onDragCancel = { interactionState.resetDragState() }
            )

            DrawingTool.MOSAIC -> detectDragGestures(
                onDragStart = { offset ->
                    handlePenDragStart(
                        interactionState = interactionState,
                        callbacks = latestCallbacks.value,
                        offset = interactionState.moveGestureDownOffset ?: latestToCanvasOffset.value(offset)
                    )
                },
                onDrag = { change, _ ->
                    handlePenDrag(interactionState, latestToCanvasOffset.value(change.position))
                    change.consume()
                },
                onDragEnd = {
                    handleMosaicDragEnd(
                        interactionState = interactionState,
                        strokeWidth = mosaicSize,
                        callbacks = latestCallbacks.value,
                        baselinePathCount = latestPaths.value.size
                    )
                },
                onDragCancel = { interactionState.resetDragState() }
            )

            DrawingTool.ERASER -> Unit

            DrawingTool.ARROW, DrawingTool.RECTANGLE, DrawingTool.CIRCLE -> detectDragGestures(
                onDragStart = { offset ->
                    handleShapeOrManipulateDragStart(
                        interactionState = interactionState,
                        pathHitTester = pathHitTester,
                        paths = latestPaths.value,
                        selectedPathIndex = latestSelectedPathIndex.value,
                        selectionHitRadius = latestHitRadius.value,
                        callbacks = latestCallbacks.value,
                        offset = latestToCanvasOffset.value(offset)
                    )
                },
                onDrag = { change, dragAmount ->
                    handleShapeOrManipulateDrag(
                        interactionState = interactionState,
                        dragAmount = latestToCanvasDelta.value(dragAmount),
                        position = latestToCanvasOffset.value(change.position)
                    )
                    change.consume()
                },
                onDragEnd = {
                    handleShapeOrManipulateDragEnd(
                        interactionState = interactionState,
                        paths = latestPaths.value,
                        currentTool = currentTool,
                        currentColor = currentColor,
                        strokeWidth = strokeWidth,
                        shapeFilled = shapeFilled,
                        creationThreshold = creationThreshold,
                        callbacks = latestCallbacks.value
                    )
                },
                onDragCancel = { interactionState.resetDragState() }
            )

            DrawingTool.TEXT -> detectDragGestures(
                onDragStart = { offset ->
                    val started = tryStartDirectManipulation(
                        interactionState = interactionState,
                        pathHitTester = pathHitTester,
                        paths = latestPaths.value,
                        selectedPathIndex = latestSelectedPathIndex.value,
                        selectionHitRadius = latestHitRadius.value,
                        callbacks = latestCallbacks.value,
                        offset = latestToCanvasOffset.value(offset)
                    )
                    if (!started) {
                        handleTextDragStart(
                            interactionState = interactionState,
                            pathHitTester = pathHitTester,
                            paths = latestPaths.value,
                            callbacks = latestCallbacks.value,
                            selectionHitRadius = latestHitRadius.value,
                            offset = latestToCanvasOffset.value(offset)
                        )
                    }
                },
                onDrag = { change, dragAmount ->
                    if (interactionState.resizingState != null || interactionState.movingPathIndex != null) {
                        handleMoveDrag(
                            interactionState = interactionState,
                            dragAmount = latestToCanvasDelta.value(dragAmount),
                            touch = latestToCanvasOffset.value(change.position)
                        )
                    }
                    change.consume()
                },
                onDragEnd = {
                    handleMoveDragEnd(
                        interactionState = interactionState,
                        paths = latestPaths.value,
                        callbacks = latestCallbacks.value
                    )
                },
                onDragCancel = { interactionState.resetDragState() }
            )

            null -> awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val canvasDown = latestToCanvasOffset.value(down.position)
                val selectedIdx = latestSelectedPathIndex.value
                val paths = latestPaths.value
                val selectedPath = selectedIdx?.let(paths::getOrNull)
                val hitHandle = selectedPath?.let { resizeHandleHit(it, canvasDown) } != null
                val hitPath = pathHitTester.hitEditableIndexAt(paths, canvasDown, latestHitRadius.value) != null
                if (!hitHandle && !hitPath) {
                    return@awaitEachGesture
                }
                val outcome = awaitMoveGestureOutcome(
                    pointerId = down.id,
                    startPosition = down.position,
                    touchSlopPx = viewConfiguration.touchSlop,
                    longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis
                )
                if (outcome is MoveGestureOutcome.Drag) {
                    if (currentEvent.changes.count { it.pressed } >= 2) {
                        return@awaitEachGesture
                    }
                    val started = tryStartDirectManipulation(
                        interactionState = interactionState,
                        pathHitTester = pathHitTester,
                        paths = latestPaths.value,
                        selectedPathIndex = latestSelectedPathIndex.value,
                        selectionHitRadius = latestHitRadius.value,
                        callbacks = latestCallbacks.value,
                        offset = canvasDown
                    )
                    if (!started) return@awaitEachGesture
                    handleMoveDrag(
                        interactionState = interactionState,
                        dragAmount = latestToCanvasDelta.value(outcome.overSlop),
                        touch = latestToCanvasOffset.value(outcome.change.position)
                    )
                    outcome.change.consume()
                    drag(outcome.change.id) { change ->
                        if (currentEvent.changes.count { it.pressed } >= 2) {
                            return@drag
                        }
                        handleMoveDrag(
                            interactionState = interactionState,
                            dragAmount = latestToCanvasDelta.value(change.positionChange()),
                            touch = latestToCanvasOffset.value(change.position)
                        )
                        change.consume()
                    }
                    handleMoveDragEnd(
                        interactionState = interactionState,
                        paths = latestPaths.value,
                        callbacks = latestCallbacks.value
                    )
                }
            }
        }
    }
}

fun Modifier.bindCanvasTapGestures(
    currentTool: DrawingTool?,
    latestPaths: State<List<DrawingPath>>,
    latestSelectedPathIndex: State<Int?>,
    toCanvasOffset: (Offset) -> Offset,
    pathHitTester: EditorPathHitTester,
    callbacks: EditorCanvasCallbacks,
    textEditState: EditorTextEditState,
    selectionHitRadius: Float,
    onViewportResetRequested: () -> Unit
): Modifier = composed {
    val latestToCanvasOffset = rememberUpdatedState(toCanvasOffset)
    val latestHitRadius = rememberUpdatedState(selectionHitRadius)
    val latestCallbacks = rememberUpdatedState(callbacks)
    val latestOnReset = rememberUpdatedState(onViewportResetRequested)

    pointerInput(currentTool) {
        when (currentTool) {
            DrawingTool.MOVE -> detectTapGestures(
                onTap = { offset ->
                    handleMoveTap(
                        pathHitTester = pathHitTester,
                        paths = latestPaths.value,
                        selectionHitRadius = latestHitRadius.value,
                        callbacks = latestCallbacks.value,
                        offset = latestToCanvasOffset.value(offset)
                    )
                },
                onLongPress = { offset ->
                    handleMoveTextEditRequest(
                        pathHitTester = pathHitTester,
                        paths = latestPaths.value,
                        selectionHitRadius = latestHitRadius.value,
                        callbacks = latestCallbacks.value,
                        textEditState = textEditState,
                        offset = latestToCanvasOffset.value(offset)
                    )
                },
                onDoubleTap = { offset ->
                    handleMoveTextEditRequest(
                        pathHitTester = pathHitTester,
                        paths = latestPaths.value,
                        selectionHitRadius = latestHitRadius.value,
                        callbacks = latestCallbacks.value,
                        textEditState = textEditState,
                        offset = latestToCanvasOffset.value(offset)
                    )
                }
            )

            DrawingTool.TEXT -> detectTapGestures(
                onTap = { offset ->
                    handleTextToolTap(
                        pathHitTester = pathHitTester,
                        paths = latestPaths.value,
                        selectionHitRadius = latestHitRadius.value,
                        selectedPathIndex = latestSelectedPathIndex.value,
                        callbacks = latestCallbacks.value,
                        textEditState = textEditState,
                        offset = latestToCanvasOffset.value(offset)
                    )
                },
                onDoubleTap = { offset ->
                    handleTextToolDoubleTap(
                        pathHitTester = pathHitTester,
                        paths = latestPaths.value,
                        selectionHitRadius = latestHitRadius.value,
                        callbacks = latestCallbacks.value,
                        textEditState = textEditState,
                        offset = latestToCanvasOffset.value(offset)
                    )
                }
            )

            DrawingTool.ARROW, DrawingTool.RECTANGLE, DrawingTool.CIRCLE -> {
                detectTapGestures(
                    onTap = { offset ->
                        handleMoveTap(
                            pathHitTester = pathHitTester,
                            paths = latestPaths.value,
                            selectionHitRadius = latestHitRadius.value,
                            callbacks = latestCallbacks.value,
                            offset = latestToCanvasOffset.value(offset)
                        )
                    },
                    onDoubleTap = { offset ->
                        handleMoveTextEditRequest(
                            pathHitTester = pathHitTester,
                            paths = latestPaths.value,
                            selectionHitRadius = latestHitRadius.value,
                            callbacks = latestCallbacks.value,
                            textEditState = textEditState,
                            offset = latestToCanvasOffset.value(offset)
                        )
                    }
                )
            }

            DrawingTool.PEN, DrawingTool.MOSAIC -> detectTapGestures(
                onTap = { offset ->
                    handleMoveTap(
                        pathHitTester = pathHitTester,
                        paths = latestPaths.value,
                        selectionHitRadius = latestHitRadius.value,
                        callbacks = latestCallbacks.value,
                        offset = latestToCanvasOffset.value(offset)
                    )
                }
            )

            DrawingTool.ERASER -> Unit

            null -> detectTapGestures(
                onTap = { offset ->
                    handleMoveTap(
                        pathHitTester = pathHitTester,
                        paths = latestPaths.value,
                        selectionHitRadius = latestHitRadius.value,
                        callbacks = latestCallbacks.value,
                        offset = latestToCanvasOffset.value(offset)
                    )
                },
                onDoubleTap = { offset ->
                    val canvasOffset = latestToCanvasOffset.value(offset)
                    val hitIndex = pathHitTester.hitEditableIndexAt(
                        latestPaths.value,
                        canvasOffset,
                        latestHitRadius.value
                    )
                    if (hitIndex != null && latestPaths.value.getOrNull(hitIndex) is DrawingPath.TextPath) {
                        handleMoveTextEditRequest(
                            pathHitTester = pathHitTester,
                            paths = latestPaths.value,
                            selectionHitRadius = latestHitRadius.value,
                            callbacks = latestCallbacks.value,
                            textEditState = textEditState,
                            offset = canvasOffset
                        )
                    } else {
                        latestCallbacks.value.onPathSelectionChanged(null, null)
                        latestOnReset.value()
                    }
                }
            )
        }
    }
}
