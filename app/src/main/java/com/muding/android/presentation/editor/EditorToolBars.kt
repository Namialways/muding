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
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixOff
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.TextFields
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
                    icon = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = stringResource(R.string.action_undo),
                    enabled = canUndo,
                    onClick = onUndo
                )
                EditorSmallIconButton(
                    icon = Icons.AutoMirrored.Filled.Redo,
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
            EditorToolSpec(DrawingTool.MOSAIC, Icons.Default.GridOn, "马赛克", R.string.tool_mosaic),
            EditorToolSpec(DrawingTool.ERASER, Icons.Default.AutoFixOff, "橡皮", R.string.tool_eraser)
        )
    }

    val hasSelection = documentState.selectedPathIndex != null
    val showInspector = hasSelection ||
        toolPanelState.showStrokeControls ||
        toolPanelState.showTextControls ||
        toolPanelState.showMosaicControls ||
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

            if (toolPanelState.showMosaicControls) {
                CompactSliderRow(
                    label = "粗细",
                    valueLabel = documentState.mosaicSize.toInt().toString(),
                    value = documentState.mosaicSize,
                    valueRange = 16f..64f,
                    onValueChange = screenActions.onSelectMosaicSize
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
