package com.muding.android.presentation.editor

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.muding.android.domain.model.DrawingPath
import com.muding.android.domain.model.DrawingTool
import kotlin.math.abs
import kotlin.math.min

private const val SHAPE_CREATION_THRESHOLD = 6f
private const val SELECTION_HIT_RADIUS = 18f

@Composable
fun DrawingCanvas(
    modifier: Modifier = Modifier,
    sourceBitmap: Bitmap,
    viewportState: EditorViewportState,
    stageCenter: Offset,
    contentWidthDp: Dp,
    contentHeightDp: Dp,
    backgroundContent: @Composable () -> Unit,
    paths: List<DrawingPath>,
    currentTool: DrawingTool?,
    currentColor: Color,
    strokeWidth: Float,
    mosaicSize: Float,
    eraserSize: Float,
    eraserMode: EraserMode,
    textSize: Float,
    textOutlineEnabled: Boolean,
    shapeFilled: Boolean,
    selectedPathIndex: Int?,
    onPathAdded: (DrawingPath) -> Unit,
    onPathUpdated: (Int, DrawingPath) -> Unit,
    onPathReplaced: (Int, List<DrawingPath>) -> Unit,
    onPathRemoved: (Int) -> Unit,
    onPathSelectionChanged: (Int?, DrawingPath?) -> Unit,
    onCanvasSizeChanged: (Size) -> Unit,
    onViewportResetRequested: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val interactionState = rememberEditorCanvasInteractionState()
    val textEditState = rememberEditorTextEditState()
    val pathHitTester = rememberEditorPathHitTester()
    val localCanvasSize = remember { mutableStateOf(Size.Zero) }
    val latestPaths = rememberUpdatedState(paths)
    val latestSelectedPathIndex = rememberUpdatedState(selectedPathIndex)
    val mosaicBitmap = remember(sourceBitmap) {
        MosaicShaderHelper.createMosaicBitmap(sourceBitmap)
    }
    DisposableEffect(mosaicBitmap) {
        onDispose {
            if (!mosaicBitmap.isRecycled) {
                mosaicBitmap.recycle()
            }
        }
    }

    LaunchedEffect(paths) {
        interactionState.syncWithCommittedPaths(paths)
    }
    val callbacks = remember(
        onPathAdded,
        onPathUpdated,
        onPathSelectionChanged
    ) {
        EditorCanvasCallbacks(
            onPathAdded = onPathAdded,
            onPathUpdated = onPathUpdated,
            onPathSelectionChanged = onPathSelectionChanged
        )
    }

    val canvasWidthPx = localCanvasSize.value.width
    val canvasHeightPx = localCanvasSize.value.height
    val effectiveHitRadius = SELECTION_HIT_RADIUS / viewportState.scale.coerceAtLeast(0.5f)
    val effectiveCreationThreshold = SHAPE_CREATION_THRESHOLD / viewportState.scale.coerceAtLeast(0.5f)

    val toCanvasOffset: (Offset) -> Offset = { rawStageOffset ->
        stageToCanvasOffset(
            stagePoint = rawStageOffset,
            stageCenter = stageCenter,
            canvasWidthPx = canvasWidthPx,
            canvasHeightPx = canvasHeightPx,
            scale = viewportState.scale,
            offset = viewportState.offset,
            rotationDegrees = viewportState.rotation
        )
    }

    val toCanvasDelta: (Offset) -> Offset = { rawStageDelta ->
        stageToCanvasDelta(
            stageDelta = rawStageDelta,
            scale = viewportState.scale,
            rotationDegrees = viewportState.rotation
        )
    }

    val fullScreenInputModifier = Modifier
        .fillMaxSize()
        .bindCanvasInteropInput(
            currentTool = currentTool,
            interactionState = interactionState,
            latestPaths = latestPaths,
            toCanvasOffset = toCanvasOffset,
            eraserMode = eraserMode,
            eraserSize = eraserSize,
            onPathReplaced = onPathReplaced,
            onPathRemoved = onPathRemoved
        )
        .let { baseModifier ->
            if (currentTool == DrawingTool.MOVE) {
                baseModifier.bindMoveModeGestures(
                    latestPaths = latestPaths,
                    latestSelectedPathIndex = latestSelectedPathIndex,
                    toCanvasOffset = toCanvasOffset,
                    toCanvasDelta = toCanvasDelta,
                    interactionState = interactionState,
                    pathHitTester = pathHitTester,
                    callbacks = callbacks,
                    textEditState = textEditState,
                    selectionHitRadius = effectiveHitRadius
                )
            } else {
                baseModifier
                    .bindCanvasDragGestures(
                        currentTool = currentTool,
                        latestPaths = latestPaths,
                        latestSelectedPathIndex = latestSelectedPathIndex,
                        currentColor = currentColor,
                        strokeWidth = strokeWidth,
                        mosaicSize = mosaicSize,
                        shapeFilled = shapeFilled,
                        toCanvasOffset = toCanvasOffset,
                        toCanvasDelta = toCanvasDelta,
                        interactionState = interactionState,
                        pathHitTester = pathHitTester,
                        callbacks = callbacks,
                        selectionHitRadius = effectiveHitRadius,
                        creationThreshold = effectiveCreationThreshold
                    )
                    .bindCanvasTapGestures(
                        currentTool = currentTool,
                        latestPaths = latestPaths,
                        latestSelectedPathIndex = latestSelectedPathIndex,
                        toCanvasOffset = toCanvasOffset,
                        pathHitTester = pathHitTester,
                        callbacks = callbacks,
                        textEditState = textEditState,
                        selectionHitRadius = effectiveHitRadius,
                        onViewportResetRequested = onViewportResetRequested
                    )
            }
        }

    fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMosaicPath(
        path: Path,
        strokeWidthPx: Float
    ) {
        if (mosaicBitmap.isRecycled) return
        val mosaicPaint = MosaicShaderHelper.createMosaicPaint(
            mosaicBitmap = mosaicBitmap,
            targetWidthPx = size.width,
            targetHeightPx = size.height,
            strokeWidthPx = strokeWidthPx
        )
        drawIntoCanvas { canvas ->
            canvas.nativeCanvas.drawPath(path.asAndroidPath(), mosaicPaint)
        }
    }

    fun androidx.compose.ui.graphics.drawscope.DrawScope.renderDrawingPath(
        drawingPath: DrawingPath,
        isSelected: Boolean
    ) {
        when (drawingPath) {
            is DrawingPath.PenPath -> drawPath(
                path = drawingPath.path,
                color = drawingPath.color,
                style = Stroke(
                    width = drawingPath.strokeWidth,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            is DrawingPath.MosaicPath -> drawMosaicPath(
                path = drawingPath.path,
                strokeWidthPx = drawingPath.strokeWidth
            )

            is DrawingPath.ArrowPath -> drawArrow(
                start = drawingPath.start,
                end = drawingPath.end,
                color = drawingPath.color,
                strokeWidth = drawingPath.strokeWidth
            )

            is DrawingPath.RectanglePath -> {
                val center = rectangleCenter(drawingPath)
                rotate(drawingPath.rotation, pivot = center) {
                    drawRect(
                        color = drawingPath.color,
                        topLeft = drawingPath.topLeft,
                        size = Size(
                            drawingPath.bottomRight.x - drawingPath.topLeft.x,
                            drawingPath.bottomRight.y - drawingPath.topLeft.y
                        ),
                        style = if (drawingPath.filled) {
                            Fill
                        } else {
                            Stroke(width = drawingPath.strokeWidth, join = StrokeJoin.Round)
                        }
                    )
                }
            }

            is DrawingPath.CirclePath -> drawCircle(
                color = drawingPath.color,
                radius = drawingPath.radius,
                center = drawingPath.center,
                style = if (drawingPath.filled) Fill else Stroke(width = drawingPath.strokeWidth)
            )

            is DrawingPath.TextPath -> {
                val textLayout = pathHitTester.measureText(drawingPath)
                rotate(drawingPath.rotation, pivot = drawingPath.position) {
                    if (drawingPath.outlineEnabled) {
                        drawOutlinedText(
                            textLayout = textLayout,
                            topLeft = drawingPath.position,
                            outlineColor = outlineColorFor(drawingPath.color)
                        )
                    }
                    drawText(textLayoutResult = textLayout, topLeft = drawingPath.position)
                }
            }
        }

        if (isSelected) {
            when (drawingPath) {
                is DrawingPath.TextPath -> drawTextSelection(drawingPath, pathHitTester.measureText(drawingPath))
                else -> drawPathSelection(drawingPath)
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // 视觉画板：自身在 Stage 原点测量为精确 (contentWidth, contentHeight)，
        // 通过 graphicsLayer 围绕自身中心缩放、旋转，并平移至 stageCenter + viewportState.offset。
        Surface(
            modifier = Modifier
                .graphicsLayer {
                    transformOrigin = TransformOrigin.Center
                    scaleX = viewportState.scale
                    scaleY = viewportState.scale
                    rotationZ = viewportState.rotation
                    translationX = (stageCenter.x - size.width / 2f) + viewportState.offset.x
                    translationY = (stageCenter.y - size.height / 2f) + viewportState.offset.y
                }
                .size(width = contentWidthDp, height = contentHeightDp)
                .onSizeChanged {
                    val size = Size(it.width.toFloat(), it.height.toFloat())
                    localCanvasSize.value = size
                    onCanvasSizeChanged(size)
                },
            shape = RoundedCornerShape(6.dp),
            color = colorScheme.surface,
            border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.55f)),
            shadowElevation = 6.dp
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                backgroundContent()

                Canvas(modifier = Modifier.fillMaxSize()) {
                    paths.forEachIndexed { index, drawingPath ->
                        val isActive = index == interactionState.movingPathIndex || index == interactionState.resizingState?.index
                        if (!isActive) {
                            renderDrawingPath(
                                drawingPath = drawingPath,
                                isSelected = selectedPathIndex == index
                            )
                        }
                    }

                    interactionState.activePreviewPath?.let { previewPath ->
                        val activeIndex = interactionState.movingPathIndex ?: interactionState.resizingState?.index
                        val isSelected = activeIndex != null && activeIndex == selectedPathIndex
                        renderDrawingPath(previewPath, isSelected)
                    }

                    interactionState.pendingCommittedPath?.let { pendingPath ->
                        renderDrawingPath(pendingPath, isSelected = false)
                    }

                    if (interactionState.pathVersion >= 0) {
                        // Trigger redraw while free drawing.
                    }

                    interactionState.currentPath?.let { path ->
                        if (currentTool == DrawingTool.MOSAIC) {
                            drawMosaicPath(path = path, strokeWidthPx = mosaicSize)
                        } else {
                            drawPath(
                                path = path,
                                color = currentColor,
                                style = Stroke(
                                    width = strokeWidth,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }

                    val start = interactionState.startPoint
                    val end = interactionState.endPoint
                    if (start != null && end != null) {
                        when (currentTool) {
                            DrawingTool.ARROW -> drawArrow(start, end, currentColor, strokeWidth)
                            DrawingTool.RECTANGLE -> drawRect(
                                color = currentColor,
                                topLeft = Offset(min(start.x, end.x), min(start.y, end.y)),
                                size = Size(abs(end.x - start.x), abs(end.y - start.y)),
                                style = if (shapeFilled) {
                                    Fill
                                } else {
                                    Stroke(width = strokeWidth, join = StrokeJoin.Round)
                                }
                            )

                            DrawingTool.CIRCLE -> drawCircle(
                                color = currentColor,
                                radius = (end - start).getDistance() / 2f,
                                center = Offset((start.x + end.x) / 2f, (start.y + end.y) / 2f),
                                style = if (shapeFilled) Fill else Stroke(width = strokeWidth)
                            )

                            else -> Unit
                        }
                    }

                    if (currentTool == DrawingTool.ERASER) {
                        interactionState.eraserPreviewCenter?.let { center ->
                            drawCircle(
                                color = Color.Black.copy(alpha = 0.12f),
                                radius = eraserSize / 2f,
                                center = center,
                                style = Fill
                            )
                            drawCircle(
                                color = Color.Black.copy(alpha = 0.45f),
                                radius = eraserSize / 2f,
                                center = center,
                                style = Stroke(width = 3f)
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.95f),
                                radius = eraserSize / 2f,
                                center = center,
                                style = Stroke(width = 1.5f)
                            )
                        }
                    }
                }

                EditorInlineTextEditor(
                    modifier = Modifier.fillMaxSize(),
                    state = textEditState,
                    canvasSize = localCanvasSize.value,
                    paths = paths,
                    selectedPathIndex = selectedPathIndex,
                    currentColor = currentColor,
                    textSize = textSize,
                    textOutlineEnabled = textOutlineEnabled,
                    onPathAdded = onPathAdded,
                    onPathUpdated = onPathUpdated,
                    onPathRemoved = onPathRemoved,
                    onPathSelectionChanged = onPathSelectionChanged
                )
            }
        }

        // 全屏手势输入层：不受安全区 padding 边界裁剪，通过严格数学逆变换映射到画布像素坐标。
        if (!textEditState.isEditing && canvasWidthPx > 0f && canvasHeightPx > 0f) {
            Box(modifier = fullScreenInputModifier)
        }
    }
}
