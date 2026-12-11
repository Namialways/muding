package com.muding.android.presentation.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import com.muding.android.domain.model.DrawingPath
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Stable
class EditorCanvasInteractionState(
    private val coroutineScope: kotlinx.coroutines.CoroutineScope
) {
    var currentPath by mutableStateOf<Path?>(null)
    val currentPenPoints = mutableStateListOf<Offset>()
    var pathVersion by mutableIntStateOf(0)
    var startPoint by mutableStateOf<Offset?>(null)
    var endPoint by mutableStateOf<Offset?>(null)
    var movingPathIndex by mutableStateOf<Int?>(null)
    var resizingState by mutableStateOf<ActiveResizeState?>(null)
    var moveGestureDownOffset by mutableStateOf<Offset?>(null)
    var eraserPreviewCenter by mutableStateOf<Offset?>(null)
    var activePreviewPath by mutableStateOf<DrawingPath?>(null)
    var originalDragPath by mutableStateOf<DrawingPath?>(null)

    // 乐观提交槽：在 ViewModel 重组把新路径传回 Canvas 之前无缝接力渲染，彻底消除抬手 1 帧闪烁
    var pendingCommittedPath by mutableStateOf<DrawingPath?>(null)
    private var pendingCommittedBaselineCount: Int = -1
    private var pendingCommittedUpdateIndex: Int? = null
    private var pendingCommittedUpdatePath: DrawingPath? = null
    private var clearPreviewJob: kotlinx.coroutines.Job? = null

    fun resetDragState() {
        clearPreviewJob?.cancel()
        currentPath = null
        currentPenPoints.clear()
        startPoint = null
        endPoint = null
        movingPathIndex = null
        resizingState = null
        moveGestureDownOffset = null
        activePreviewPath = null
        originalDragPath = null
        pendingCommittedPath = null
        pendingCommittedBaselineCount = -1
        pendingCommittedUpdateIndex = null
        pendingCommittedUpdatePath = null
    }

    fun stageCommittedNewPath(path: DrawingPath, baselineCount: Int) {
        currentPath = null
        currentPenPoints.clear()
        startPoint = null
        endPoint = null
        moveGestureDownOffset = null
        pendingCommittedPath = path
        pendingCommittedBaselineCount = baselineCount

        clearPreviewJob?.cancel()
        clearPreviewJob = coroutineScope.launch {
            delay(180)
            pendingCommittedPath = null
            pendingCommittedBaselineCount = -1
        }
    }

    fun stageCommittedUpdatedPath(index: Int, updatedPath: DrawingPath) {
        currentPath = null
        currentPenPoints.clear()
        startPoint = null
        endPoint = null
        moveGestureDownOffset = null
        pendingCommittedUpdateIndex = index
        pendingCommittedUpdatePath = updatedPath

        clearPreviewJob?.cancel()
        clearPreviewJob = coroutineScope.launch {
            delay(180)
            clearActiveTransformPreview()
        }
    }

    fun deferResetDragState() {
        currentPath = null
        currentPenPoints.clear()
        startPoint = null
        endPoint = null
        moveGestureDownOffset = null

        clearPreviewJob?.cancel()
        clearPreviewJob = coroutineScope.launch {
            delay(120)
            clearActiveTransformPreview()
        }
    }

    fun syncWithCommittedPaths(paths: List<DrawingPath>) {
        if (pendingCommittedPath != null &&
            pendingCommittedBaselineCount >= 0 &&
            paths.size > pendingCommittedBaselineCount
        ) {
            pendingCommittedPath = null
            pendingCommittedBaselineCount = -1
        }

        val updatedIdx = pendingCommittedUpdateIndex
        val updatedPath = pendingCommittedUpdatePath
        if (updatedIdx != null && updatedPath != null && paths.getOrNull(updatedIdx) == updatedPath) {
            clearPreviewJob?.cancel()
            clearActiveTransformPreview()
        }
    }

    private fun clearActiveTransformPreview() {
        movingPathIndex = null
        resizingState = null
        activePreviewPath = null
        originalDragPath = null
        pendingCommittedUpdateIndex = null
        pendingCommittedUpdatePath = null
    }
}

@Composable
fun rememberEditorCanvasInteractionState(): EditorCanvasInteractionState {
    val coroutineScope = rememberCoroutineScope()
    return remember { EditorCanvasInteractionState(coroutineScope) }
}
