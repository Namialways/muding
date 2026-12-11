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


internal val DefaultEditorQuickColors = listOf(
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ColorPaletteSheet(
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

internal fun Color.readableForeground(): Color {
    return if (luminance() > 0.58f) Color(0xFF111827) else Color.White
}

private fun Color.toHexString(): String {
    return String.format(Locale.US, "#%06X", toArgb() and 0x00FFFFFF)
}

