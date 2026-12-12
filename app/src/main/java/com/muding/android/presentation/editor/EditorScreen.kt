package com.muding.android.presentation.editor

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixOff
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muding.android.R
import com.muding.android.domain.model.DrawingTool
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt


@Composable
fun AnnotationEditorScreenContent(
    bitmap: Bitmap,
    documentState: EditorDocumentState,
    toolPanelState: EditorToolPanelState,
    screenActions: EditorScreenActions,
    viewportState: EditorViewportState,
    showEditorHint: Boolean,
    onClose: () -> Unit,
    onSave: () -> Unit,
    onPin: () -> Unit,
    onShare: () -> Unit,
    onRecrop: () -> Unit,
    onDismissEditorHint: () -> Unit,
    onCanvasSizeChanged: (Size) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme

    val canTransformCanvas = currentToolAllowsViewportTransform(tool = documentState.currentTool)
    var stageSizePx by remember { mutableStateOf(IntSize.Zero) }
    var safeStageBounds by remember { mutableStateOf(Rect.Zero) }
    var stageCenterPx by remember { mutableStateOf(Offset.Zero) }
    var contentSizePx by remember { mutableStateOf(Size.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .onSizeChanged { stageSizePx = it }
            .pointerInput(canTransformCanvas, stageSizePx, contentSizePx) {
                if (!canTransformCanvas) return@pointerInput
                val rotationUnlockSlop = 6f
                val panSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var rotationUnlocked = false
                    var panUnlocked = false
                    var accumulatedRotation = 0f
                    var accumulatedPan = Offset.Zero
                    var gestureAppliedRotation = false
                    var movedAny = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount == 0) {
                            break
                        }
                        if (event.changes.any { it.isConsumed }) {
                            continue
                        }

                        val pan = event.calculatePan()
                        val zoom = if (pressedCount >= 2) event.calculateZoom() else 1f
                        val rawRotation = if (pressedCount >= 2) event.calculateRotation() else 0f

                        if (pressedCount >= 2) {
                            panUnlocked = true
                            if (rawRotation != 0f) {
                                accumulatedRotation += rawRotation
                                if (!rotationUnlocked && abs(accumulatedRotation) >= rotationUnlockSlop) {
                                    rotationUnlocked = true
                                }
                            }
                        } else if (!panUnlocked && pan != Offset.Zero) {
                            accumulatedPan += pan
                            if (accumulatedPan.getDistance() > panSlop) {
                                panUnlocked = true
                            }
                        }
                        val appliedRotation = if (rotationUnlocked) rawRotation else 0f
                        val appliedPan = if (panUnlocked) pan else Offset.Zero

                        if (zoom != 1f || appliedRotation != 0f || appliedPan != Offset.Zero) {
                            val stageW = stageSizePx.width.toFloat().coerceAtLeast(1f)
                            val stageH = stageSizePx.height.toFloat().coerceAtLeast(1f)
                            val contentW = contentSizePx.width.coerceAtLeast(1f)
                            val contentH = contentSizePx.height.coerceAtLeast(1f)
                            val centroid = event.calculateCentroid(useCurrent = true)
                            val updated = applyViewportTransformGesture(
                                currentScale = viewportState.scale,
                                currentOffset = viewportState.offset,
                                currentRotation = viewportState.rotation,
                                centroid = centroid,
                                stageCenter = if (stageCenterPx != Offset.Zero) {
                                    stageCenterPx
                                } else {
                                    Offset(stageW / 2f, stageH / 2f)
                                },
                                pan = appliedPan,
                                zoom = zoom,
                                rotationDelta = appliedRotation,
                                stageWidthPx = stageW,
                                stageHeightPx = stageH,
                                contentWidthPx = contentW,
                                contentHeightPx = contentH
                            )
                            viewportState.scale = updated.scale
                            viewportState.offset = updated.offset
                            viewportState.rotation = updated.rotation
                            if (appliedRotation != 0f) {
                                gestureAppliedRotation = true
                            }
                            movedAny = true
                            event.changes.forEach { it.consume() }
                        }
                    }

                    if (movedAny && gestureAppliedRotation) {
                        viewportState.rotation = snapViewportRotationIfClose(viewportState.rotation)
                    }
                }
            }
    ) {
        // 仅作恒定安全区边界测量的透明空锚点，不包裹任何子组件，避免裁剪放大/旋转到留白区的渲染与触摸命中
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = 62.dp, bottom = 166.dp, start = 10.dp, end = 10.dp)
                .onGloballyPositioned { coords ->
                    safeStageBounds = coords.boundsInParent()
                }
        )

        val density = LocalDensity.current
        val fallbackSafeW = (stageSizePx.width.toFloat() - with(density) { 20.dp.toPx() }).coerceAtLeast(1f)
        val fallbackSafeH = (stageSizePx.height.toFloat() - with(density) { 228.dp.toPx() }).coerceAtLeast(1f)
        val safeW = if (safeStageBounds.width > 1f) safeStageBounds.width else fallbackSafeW
        val safeH = if (safeStageBounds.height > 1f) safeStageBounds.height else fallbackSafeH
        val resolvedStageCenter = if (safeStageBounds.width > 1f && safeStageBounds.height > 1f) {
            safeStageBounds.center
        } else {
            Offset(stageSizePx.width / 2f, stageSizePx.height / 2f)
        }
        stageCenterPx = resolvedStageCenter

        val imageAspect = if (bitmap.height == 0) 1f else bitmap.width.toFloat() / bitmap.height.toFloat()
        val containerAspect = safeW / safeH.coerceAtLeast(1f)
        val measuredContentWidthPx = if (containerAspect > imageAspect) safeH * imageAspect else safeW
        val measuredContentHeightPx = if (containerAspect > imageAspect) safeH else safeW / imageAspect
        contentSizePx = Size(measuredContentWidthPx, measuredContentHeightPx)
        val contentWidthDp = with(density) { measuredContentWidthPx.toDp() }
        val contentHeightDp = with(density) { measuredContentHeightPx.toDp() }

        val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }

        DrawingCanvas(
            modifier = Modifier.fillMaxSize(),
            sourceBitmap = bitmap,
            viewportState = viewportState,
            stageCenter = resolvedStageCenter,
            contentWidthDp = contentWidthDp,
            contentHeightDp = contentHeightDp,
            backgroundContent = {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = stringResource(R.string.editor_canvas_description),
                    modifier = Modifier.fillMaxSize()
                )
            },
            paths = documentState.paths,
            currentTool = documentState.currentTool,
            currentColor = documentState.currentColor,
            strokeWidth = documentState.strokeWidth,
            mosaicSize = documentState.mosaicSize,
            eraserSize = documentState.eraserSize,
            eraserMode = documentState.eraserMode,
            textSize = documentState.textSize,
            textOutlineEnabled = documentState.textOutlineEnabled,
            shapeFilled = documentState.shapeFilled,
            selectedPathIndex = documentState.selectedPathIndex,
            onPathAdded = screenActions.onAddPath,
            onPathUpdated = screenActions.onUpdatePath,
            onPathReplaced = screenActions.onReplacePath,
            onPathRemoved = screenActions.onRemovePath,
            onPathSelectionChanged = screenActions.onSelectPath,
            onCanvasSizeChanged = onCanvasSizeChanged,
            onViewportResetRequested = { viewportState.reset() }
        )

        // 顶部固定操作栏
        EditorTopBar(
            modifier = Modifier.align(Alignment.TopCenter),
            onClose = onClose,
            onSave = onSave,
            onPin = onPin,
            onShare = onShare,
            onRecrop = onRecrop,
            canUndo = documentState.canUndo,
            canRedo = documentState.canRedo,
            onUndo = screenActions.onUndo,
            onRedo = screenActions.onRedo,
            onResetViewport = { viewportState.reset() }
        )

        if (viewportState.isTransformed) {
            val scalePct = (viewportState.scale * 100f).roundToInt()
            val rotDeg = viewportState.rotation.roundToInt()
            val statusLabel = if (rotDeg != 0) "${scalePct}% · ${rotDeg}°" else "${scalePct}%"
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 60.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { viewportState.reset() },
                shape = RoundedCornerShape(999.dp),
                color = colorScheme.surface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.55f)),
                shadowElevation = 3.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "复位",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.primary
                    )
                }
            }
        }

        if (showEditorHint) {
            EditorUsageHintBanner(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = if (viewportState.isTransformed) 96.dp else 64.dp, start = 12.dp, end = 12.dp),
                onDismiss = onDismissEditorHint
            )
        }

        // 底部悬浮操作层（不挤压画布，彻底消除切换/选中时图片晃动）
        EditorBottomBar(
            modifier = Modifier.align(Alignment.BottomCenter),
            documentState = documentState,
            toolPanelState = toolPanelState,
            screenActions = screenActions
        )
    }
}

@Composable
private fun EditorUsageHintBanner(
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = colorScheme.surface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.55f)),
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "画完图形可直接拖动移动或缩放 · 再点当前工具可双指缩放画布",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "关闭提示",
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}


private fun currentToolAllowsViewportTransform(tool: DrawingTool?): Boolean {
    return tool == null
}
