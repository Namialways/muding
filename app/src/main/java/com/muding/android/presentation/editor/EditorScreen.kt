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

private val DefaultEditorQuickColors = listOf(
    Color(0xFFFF4D4F),
    Color(0xFFFAAD14),
    Color(0xFF52C41A),
    Color(0xFF4096FF),
    Color(0xFF262626),
    Color(0xFFFFFFFF)
)

private val EditorPresetPaletteColors = listOf(
    Color(0xFFFF4D4F),
    Color(0xFFFF7A45),
    Color(0xFFFAAD14),
    Color(0xFF52C41A),
    Color(0xFF13C2C2),
    Color(0xFF1677FF),
    Color(0xFF722ED1),
    Color(0xFFEB2F96),
    Color(0xFF8C5A3C),
    Color(0xFF1F2329),
    Color(0xFF8C8C8C),
    Color(0xFFFFFFFF)
)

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

        DrawingCanvas(
            modifier = Modifier.fillMaxSize(),
            viewportState = viewportState,
            stageCenter = resolvedStageCenter,
            contentWidthDp = contentWidthDp,
            contentHeightDp = contentHeightDp,
            backgroundContent = {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = stringResource(R.string.editor_canvas_description),
                    modifier = Modifier.fillMaxSize()
                )
            },
            paths = documentState.paths,
            currentTool = documentState.currentTool,
            currentColor = documentState.currentColor,
            strokeWidth = documentState.strokeWidth,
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

private data class EditorToolSpec(
    val tool: DrawingTool,
    val icon: ImageVector,
    val shortLabel: String,
    val labelRes: Int
)

@Composable
fun EditorTopBar(
    modifier: Modifier = Modifier,
    onClose: () -> Unit,
    onSave: () -> Unit,
    onPin: () -> Unit,
    onShare: () -> Unit,
    onRecrop: () -> Unit,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onResetViewport: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var moreMenuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colorScheme.background)
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        EditorCircleButton(
            icon = Icons.Default.Close,
            contentDescription = stringResource(R.string.action_close),
            onClick = onClose
        )

        Surface(
            shape = RoundedCornerShape(999.dp),
            color = colorScheme.surface,
            border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.6f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                EditorSmallIconButton(
                    icon = Icons.Default.Undo,
                    contentDescription = stringResource(R.string.action_undo),
                    enabled = canUndo,
                    onClick = onUndo
                )
                EditorSmallIconButton(
                    icon = Icons.Default.Redo,
                    contentDescription = stringResource(R.string.action_redo),
                    enabled = canRedo,
                    onClick = onRedo
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            EditorCircleButton(
                icon = Icons.Default.Download,
                contentDescription = stringResource(R.string.action_save),
                onClick = onSave
            )

            Surface(
                modifier = Modifier
                    .height(38.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onPin),
                shape = RoundedCornerShape(999.dp),
                color = colorScheme.primary
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PushPin,
                        contentDescription = stringResource(R.string.action_pin),
                        tint = colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "贴图",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onPrimary
                    )
                }
            }

            Box {
                EditorSmallIconButton(
                    icon = Icons.Default.MoreVert,
                    contentDescription = "更多操作",
                    enabled = true,
                    onClick = { moreMenuExpanded = true }
                )
                DropdownMenu(
                    expanded = moreMenuExpanded,
                    onDismissRequest = { moreMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_share)) },
                        leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                        onClick = {
                            moreMenuExpanded = false
                            onShare()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_recrop)) },
                        leadingIcon = { Icon(Icons.Default.Crop, contentDescription = null) },
                        onClick = {
                            moreMenuExpanded = false
                            onRecrop()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_reset_view)) },
                        leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                        onClick = {
                            moreMenuExpanded = false
                            onResetViewport()
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun EditorBottomBar(
    modifier: Modifier = Modifier,
    documentState: EditorDocumentState,
    toolPanelState: EditorToolPanelState,
    screenActions: EditorScreenActions
) {
    val colorScheme = MaterialTheme.colorScheme
    var showColorPaletteSheet by remember { mutableStateOf(false) }

    val tools = remember {
        listOf(
            EditorToolSpec(DrawingTool.PEN, Icons.Default.Edit, "画笔", R.string.tool_pen),
            EditorToolSpec(DrawingTool.ARROW, Icons.Default.NorthEast, "箭头", R.string.tool_arrow),
            EditorToolSpec(DrawingTool.RECTANGLE, Icons.Default.CropSquare, "矩形", R.string.tool_rectangle),
            EditorToolSpec(DrawingTool.CIRCLE, Icons.Default.RadioButtonUnchecked, "圆形", R.string.tool_circle),
            EditorToolSpec(DrawingTool.TEXT, Icons.Default.TextFields, "文字", R.string.tool_text),
            EditorToolSpec(DrawingTool.ERASER, Icons.Default.AutoFixOff, "橡皮", R.string.tool_eraser)
        )
    }

    val hasSelection = documentState.selectedPathIndex != null
    val showInspector = hasSelection ||
        toolPanelState.showStrokeControls ||
        toolPanelState.showTextControls ||
        toolPanelState.showEraserControls

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (showInspector) {
            FloatingInspectorPanel(
                documentState = documentState,
                toolPanelState = toolPanelState,
                hasSelection = hasSelection,
                screenActions = screenActions,
                onOpenCustomColor = { showColorPaletteSheet = true }
            )
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = colorScheme.surface,
            border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.6f)),
            shadowElevation = 3.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tools.forEach { spec ->
                    val selected = toolPanelState.currentTool == spec.tool
                    EditorDockToolItem(
                        modifier = Modifier.weight(1f),
                        spec = spec,
                        selected = selected,
                        onClick = { screenActions.onSelectTool(spec.tool) }
                    )
                }
            }
        }
    }

    if (showColorPaletteSheet) {
        ColorPaletteSheet(
            initialColor = documentState.currentColor,
            favoriteColors = documentState.favoriteColors,
            recentColors = documentState.recentColors,
            onDismiss = { showColorPaletteSheet = false },
            onToggleFavorite = screenActions.onToggleFavoriteColor,
            onConfirm = { color ->
                screenActions.onApplyColor(color)
                showColorPaletteSheet = false
            }
        )
    }
}

@Composable
private fun FloatingInspectorPanel(
    documentState: EditorDocumentState,
    toolPanelState: EditorToolPanelState,
    hasSelection: Boolean,
    screenActions: EditorScreenActions,
    onOpenCustomColor: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val showColorBar = hasSelection ||
        toolPanelState.showStrokeControls ||
        toolPanelState.showTextControls

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colorScheme.surface,
        border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.6f)),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (hasSelection) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "已选中标注",
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.onSurfaceVariant
                    )
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = screenActions.onDeleteSelection),
                        shape = RoundedCornerShape(999.dp),
                        color = colorScheme.error.copy(alpha = 0.12f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = colorScheme.error,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "删除",
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.error
                            )
                        }
                    }
                }
            }

            if (showColorBar) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    EditorCompactColorRail(
                        currentColor = documentState.currentColor,
                        quickAccessColors = documentState.quickAccessColors,
                        onSelectColor = screenActions.onSelectColor,
                        onOpenCustomColor = onOpenCustomColor
                    )

                    if (toolPanelState.showFillControls) {
                        CompactToggleChip(
                            label = if (documentState.shapeFilled) "实心" else "描边",
                            selected = documentState.shapeFilled,
                            onClick = { screenActions.onSelectShapeFilled(!documentState.shapeFilled) }
                        )
                    } else if (toolPanelState.showTextControls) {
                        CompactToggleChip(
                            label = if (documentState.textOutlineEnabled) "描边开" else "无描边",
                            selected = documentState.textOutlineEnabled,
                            onClick = {
                                screenActions.onSelectTextOutlineEnabled(!documentState.textOutlineEnabled)
                            }
                        )
                    }
                }
            }

            if (toolPanelState.showStrokeControls) {
                CompactSliderRow(
                    label = "粗细",
                    valueLabel = documentState.strokeWidth.toInt().toString(),
                    value = documentState.strokeWidth,
                    valueRange = 2f..32f,
                    onValueChange = screenActions.onSelectStrokeWidth
                )
            }

            if (toolPanelState.showTextControls) {
                CompactSliderRow(
                    label = "字号",
                    valueLabel = documentState.textSize.toInt().toString(),
                    value = documentState.textSize,
                    valueRange = 14f..72f,
                    onValueChange = screenActions.onSelectTextSize
                )
            }

            if (toolPanelState.showEraserControls) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    ) {
                        Row(modifier = Modifier.padding(2.dp)) {
                            EraserSegmentPill(
                                label = "整条擦",
                                selected = documentState.eraserMode == EraserMode.OBJECT,
                                onClick = { screenActions.onSelectEraserMode(EraserMode.OBJECT) }
                            )
                            EraserSegmentPill(
                                label = "局部擦",
                                selected = documentState.eraserMode == EraserMode.PARTIAL,
                                onClick = { screenActions.onSelectEraserMode(EraserMode.PARTIAL) }
                            )
                        }
                    }
                    Slider(
                        value = documentState.eraserSize,
                        onValueChange = screenActions.onSelectEraserSize,
                        valueRange = 12f..96f,
                        modifier = Modifier
                            .weight(1f)
                            .height(28.dp)
                    )
                    Text(
                        text = documentState.eraserSize.toInt().toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorDockToolItem(
    modifier: Modifier = Modifier,
    spec: EditorToolSpec,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) colorScheme.primaryContainer.copy(alpha = 0.85f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = spec.icon,
            contentDescription = stringResource(spec.labelRes),
            tint = if (selected) colorScheme.primary else colorScheme.onSurfaceVariant,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = spec.shortLabel,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) colorScheme.primary else colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun EditorCompactColorRail(
    currentColor: Color,
    quickAccessColors: List<Color>,
    onSelectColor: (Color) -> Unit,
    onOpenCustomColor: () -> Unit
) {
    val displayedColors = remember(quickAccessColors) {
        buildEditorQuickColors(quickAccessColors = quickAccessColors, limit = 6)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        displayedColors.forEach { color ->
            ColorButton(
                color = color,
                isSelected = currentColor.toArgb() == color.toArgb(),
                onClick = { onSelectColor(color) },
                size = 24.dp
            )
        }
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(
                    Brush.sweepGradient(
                        listOf(
                            Color(0xFFFF4D4F),
                            Color(0xFFFAAD14),
                            Color(0xFF52C41A),
                            Color(0xFF4096FF),
                            Color(0xFFA855F7),
                            Color(0xFFFF4D4F)
                        )
                    )
                )
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), CircleShape)
                .clickable(onClick = onOpenCustomColor)
        )
    }
}

@Composable
private fun CompactSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colorScheme.onSurfaceVariant,
            modifier = Modifier.width(28.dp)
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier
                .weight(1f)
                .height(28.dp)
        )
        Text(
            text = valueLabel,
            style = MaterialTheme.typography.labelSmall,
            color = colorScheme.onSurface,
            modifier = Modifier.width(24.dp)
        )
    }
}

@Composable
private fun CompactToggleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = if (selected) colorScheme.primary else colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = if (selected) null else BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) colorScheme.onPrimary else colorScheme.onSurface
        )
    }
}

@Composable
private fun EraserSegmentPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = if (selected) colorScheme.primary else Color.Transparent
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) colorScheme.onPrimary else colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EditorCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = colorScheme.surface,
        border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.6f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = colorScheme.onSurface,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun EditorSmallIconButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .alpha(if (enabled) 1f else 0.34f)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
fun ColorButton(
    color: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
    size: Dp = 28.dp
) {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
            .border(
                width = if (isSelected) 2.5.dp else 1.dp,
                color = if (isSelected) {
                    colorScheme.primary
                } else {
                    colorScheme.outline.copy(alpha = 0.45f)
                },
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (isSelected && size >= 30.dp) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = color.readableForeground(),
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColorPaletteSheet(
    initialColor: Color,
    favoriteColors: List<Color>,
    recentColors: List<Color>,
    onDismiss: () -> Unit,
    onToggleFavorite: (Color) -> Unit,
    onConfirm: (Color) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialHsv = remember(initialColor) { initialColor.toHsvTriple() }
    var hue by remember(initialColor) { mutableFloatStateOf(initialHsv.first) }
    var saturation by remember(initialColor) { mutableFloatStateOf(initialHsv.second) }
    var value by remember(initialColor) { mutableFloatStateOf(initialHsv.third) }
    var hexExpanded by remember { mutableStateOf(false) }
    var hexDraft by remember(initialColor) { mutableStateOf(initialColor.toHexString()) }

    val previewColor = remember(hue, saturation, value) {
        colorFromHsv(hue, saturation, value)
    }
    val isFavorite = remember(previewColor, favoriteColors) {
        favoriteColors.any { it.toArgb() == previewColor.toArgb() }
    }

    fun selectExactColor(color: Color) {
        val hsv = color.toHsvTriple()
        hue = hsv.first
        saturation = hsv.second
        value = hsv.third
        hexDraft = color.toHexString()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colorScheme.background,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 顶部预览 + 收藏 + 应用
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(previewColor)
                        .border(1.dp, colorScheme.outline.copy(alpha = 0.45f), CircleShape)
                )
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable {
                            hexDraft = previewColor.toHexString()
                            hexExpanded = !hexExpanded
                        },
                    shape = RoundedCornerShape(999.dp),
                    color = colorScheme.surface,
                    border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = previewColor.toHexString(),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                            color = colorScheme.onSurface
                        )
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "编辑色值",
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = { onToggleFavorite(previewColor) }) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = stringResource(
                            if (isFavorite) R.string.editor_color_remove_favorite else R.string.editor_color_add_favorite
                        ),
                        tint = if (isFavorite) Color(0xFFE5A400) else colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { onConfirm(previewColor) },
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp)
                ) {
                    Text(stringResource(R.string.action_apply))
                }
            }

            if (hexExpanded) {
                OutlinedTextField(
                    value = hexDraft,
                    onValueChange = { input ->
                        hexDraft = input
                        val parsed = ColorPickerDraftState.fromColor(previewColor).updateHex(input)
                        if (parsed.previewColor.toArgb() != previewColor.toArgb()) {
                            val hsv = parsed.previewColor.toHsvTriple()
                            hue = hsv.first
                            saturation = hsv.second
                            value = hsv.third
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("自定义 Hex 色值（例如 #FF453A）") }
                )
            }

            // 二维饱和度/明度色板（完整覆盖黑、白、灰、柔和色与亮色）
            SaturationValueColorBoard(
                hue = hue,
                saturation = saturation,
                value = value,
                onChange = { nextSat, nextVal ->
                    saturation = nextSat
                    value = nextVal
                    hexDraft = colorFromHsv(hue, nextSat, nextVal).toHexString()
                }
            )

            // 色相彩虹条
            HueRainbowSlider(
                hue = hue,
                onHueChange = { nextHue ->
                    hue = nextHue
                    hexDraft = colorFromHsv(nextHue, saturation, value).toHexString()
                }
            )

            // 精选常用色（2 行 × 6 列）
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "常用色板",
                    style = MaterialTheme.typography.labelLarge,
                    color = colorScheme.onSurfaceVariant
                )
                EditorPresetPaletteColors.chunked(6).forEach { rowColors ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        rowColors.forEach { preset ->
                            ColorButton(
                                color = preset,
                                isSelected = previewColor.toArgb() == preset.toArgb(),
                                onClick = { selectExactColor(preset) },
                                size = 34.dp
                            )
                        }
                    }
                }
            }

            // 仅在存在收藏或最近记录时展示，不画空占位圈
            if (favoriteColors.isNotEmpty() || recentColors.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (favoriteColors.isNotEmpty()) {
                        CompactSwatchGroup(
                            label = stringResource(R.string.editor_color_favorites),
                            colors = favoriteColors,
                            selectedColor = previewColor,
                            onSelect = ::selectExactColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (recentColors.isNotEmpty()) {
                        CompactSwatchGroup(
                            label = stringResource(R.string.editor_color_recents),
                            colors = recentColors,
                            selectedColor = previewColor,
                            onSelect = ::selectExactColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SaturationValueColorBoard(
    hue: Float,
    saturation: Float,
    value: Float,
    onChange: (Float, Float) -> Unit
) {
    var boardSize by remember { mutableStateOf(IntSize.Zero) }
    val pureHueColor = remember(hue) { colorFromHsv(hue, 1f, 1f) }
    val selectedColor = remember(hue, saturation, value) { colorFromHsv(hue, saturation, value) }

    fun updateFromOffset(offset: Offset) {
        if (boardSize.width <= 0 || boardSize.height <= 0) return
        val nextSat = (offset.x / boardSize.width.toFloat()).coerceIn(0f, 1f)
        val nextVal = (1f - offset.y / boardSize.height.toFloat()).coerceIn(0f, 1f)
        onChange(nextSat, nextVal)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(172.dp)
            .clip(RoundedCornerShape(18.dp))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                shape = RoundedCornerShape(18.dp)
            )
            .onSizeChanged { boardSize = it }
            .pointerInput(Unit) {
                detectTapGestures { offset -> updateFromOffset(offset) }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset -> updateFromOffset(offset) },
                    onDrag = { change, _ ->
                        change.consume()
                        updateFromOffset(change.position)
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRoundRect(
                brush = Brush.horizontalGradient(listOf(Color.White, pureHueColor)),
                cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
            )
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)),
                cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
            )

            val cx = (saturation * size.width).coerceIn(0f, size.width)
            val cy = ((1f - value) * size.height).coerceIn(0f, size.height)
            val thumbRadius = 10.dp.toPx()
            drawCircle(
                color = selectedColor,
                radius = thumbRadius,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = Color.White,
                radius = thumbRadius,
                center = Offset(cx, cy),
                style = Stroke(width = 2.5.dp.toPx())
            )
            drawCircle(
                color = Color.Black.copy(alpha = 0.28f),
                radius = thumbRadius + 1.5.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(width = 1.dp.toPx())
            )
        }
    }
}

@Composable
private fun HueRainbowSlider(
    hue: Float,
    onHueChange: (Float) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFFFF4D4F),
                            Color(0xFFFAAD14),
                            Color(0xFFFADB14),
                            Color(0xFF52C41A),
                            Color(0xFF13C2C2),
                            Color(0xFF1677FF),
                            Color(0xFF722ED1),
                            Color(0xFFFF4D4F)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(999.dp)
                )
        )
        Slider(
            value = hue,
            onValueChange = onHueChange,
            valueRange = 0f..360f,
            modifier = Modifier.fillMaxWidth(),
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color.Transparent,
                inactiveTrackColor = Color.Transparent
            )
        )
    }
}

@Composable
private fun CompactSwatchGroup(
    label: String,
    colors: List<Color>,
    selectedColor: Color,
    onSelect: (Color) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            colors.take(3).forEach { color ->
                ColorButton(
                    color = color,
                    isSelected = selectedColor.toArgb() == color.toArgb(),
                    onClick = { onSelect(color) },
                    size = 30.dp
                )
            }
        }
    }
}

internal fun buildEditorQuickColors(
    quickAccessColors: List<Color>,
    limit: Int = 6
): List<Color> {
    val result = mutableListOf<Color>()
    val seen = LinkedHashSet<Int>()
    for (color in quickAccessColors) {
        if (result.size >= limit) break
        if (seen.add(color.toArgb())) {
            result += color
        }
    }
    for (fallback in DefaultEditorQuickColors) {
        if (result.size >= limit) break
        if (seen.add(fallback.toArgb())) {
            result += fallback
        }
    }
    return result
}

private fun colorFromHsv(hue: Float, saturation: Float, value: Float): Color {
    val argb = AndroidColor.HSVToColor(
        floatArrayOf(
            hue.coerceIn(0f, 360f) % 360f,
            saturation.coerceIn(0f, 1f),
            value.coerceIn(0f, 1f)
        )
    )
    return Color(argb)
}

private fun Color.toHsvTriple(): Triple<Float, Float, Float> {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(toArgb(), hsv)
    return Triple(hsv[0], hsv[1], hsv[2])
}

private fun Color.readableForeground(): Color {
    return if (luminance() > 0.58f) Color(0xFF111827) else Color.White
}

private fun Color.toHexString(): String {
    return String.format(Locale.US, "#%06X", toArgb() and 0x00FFFFFF)
}

private fun currentToolAllowsViewportTransform(tool: DrawingTool?): Boolean {
    return tool == null
}
