package com.muding.android.presentation.editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import com.muding.android.domain.model.DrawingPath
import com.muding.android.domain.model.DrawingTool
import kotlinx.coroutines.CoroutineScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.EmptyCoroutineContext

class EditorDirectManipulationTest {

    @Test
    fun `auto selects editable shapes and text on creation but not freehand pen`() {
        val pen = DrawingPath.PenPath(Path(), Color.Red, 4f, listOf(Offset(0f, 0f), Offset(10f, 10f)))
        val arrow = DrawingPath.ArrowPath(Offset(0f, 0f), Offset(50f, 50f), Color.Red, 4f)
        val rect = DrawingPath.RectanglePath(Offset(10f, 10f), Offset(80f, 80f), Color.Red, 4f)
        val circle = DrawingPath.CirclePath(Offset(40f, 40f), 25f, Color.Red, 4f)
        val text = DrawingPath.TextPath(
            position = Offset(20f, 20f),
            text = "注",
            color = Color.Red,
            fontSize = 24f
        )

        assertFalse(shouldAutoSelectAddedPath(pen))
        assertTrue(shouldAutoSelectAddedPath(arrow))
        assertTrue(shouldAutoSelectAddedPath(rect))
        assertTrue(shouldAutoSelectAddedPath(circle))
        assertTrue(shouldAutoSelectAddedPath(text))
    }

    @Test
    fun `shape tool drag resizes on handle, moves on border, and draws new shape on blank area`() {
        val existingRect = DrawingPath.RectanglePath(
            topLeft = Offset(100f, 100f),
            bottomRight = Offset(340f, 300f),
            color = Color.Red,
            strokeWidth = 6f,
            filled = false
        )
        val paths = listOf<DrawingPath>(existingRect)
        val hitTester = EditorPathHitTester(textMeasurer = null)
        val scope = CoroutineScope(EmptyCoroutineContext)

        var updatedPath: DrawingPath? = null
        var addedPath: DrawingPath? = null
        val callbacks = EditorCanvasCallbacks(
            onPathAdded = { addedPath = it },
            onPathUpdated = { _, updated -> updatedPath = updated },
            onPathSelectionChanged = { _, _ -> }
        )

        // 1. 命中已选中矩形的右下角手柄 -> 进入缩放模式
        val resizeState = EditorCanvasInteractionState(scope)
        handleShapeOrManipulateDragStart(
            interactionState = resizeState,
            pathHitTester = hitTester,
            paths = paths,
            selectedPathIndex = 0,
            selectionHitRadius = 18f,
            callbacks = callbacks,
            offset = Offset(340f, 300f)
        )
        assertNotNull(resizeState.resizingState)
        assertNull(resizeState.startPoint)

        // 2. 命中矩形边框非手柄处 -> 进入平移模式并移动位置
        val moveState = EditorCanvasInteractionState(scope)
        updatedPath = null
        addedPath = null
        handleShapeOrManipulateDragStart(
            interactionState = moveState,
            pathHitTester = hitTester,
            paths = paths,
            selectedPathIndex = 0,
            selectionHitRadius = 18f,
            callbacks = callbacks,
            offset = Offset(160f, 100f)
        )
        assertEquals(0, moveState.movingPathIndex)
        assertNull(moveState.startPoint)

        handleShapeOrManipulateDrag(moveState, dragAmount = Offset(20f, 15f), position = Offset(180f, 115f))
        handleShapeOrManipulateDragEnd(
            interactionState = moveState,
            paths = paths,
            currentTool = DrawingTool.RECTANGLE,
            currentColor = Color.Red,
            strokeWidth = 6f,
            shapeFilled = false,
            creationThreshold = 6f,
            callbacks = callbacks
        )
        val moved = updatedPath as DrawingPath.RectanglePath
        assertEquals(Offset(120f, 115f), moved.topLeft)
        assertNull(addedPath)

        // 3. 落在空白区域 -> 直接绘制新矩形
        val drawState = EditorCanvasInteractionState(scope)
        updatedPath = null
        addedPath = null
        handleShapeOrManipulateDragStart(
            interactionState = drawState,
            pathHitTester = hitTester,
            paths = paths,
            selectedPathIndex = 0,
            selectionHitRadius = 18f,
            callbacks = callbacks,
            offset = Offset(450f, 450f)
        )
        assertNull(drawState.movingPathIndex)
        assertEquals(Offset(450f, 450f), drawState.startPoint)

        handleShapeOrManipulateDrag(drawState, dragAmount = Offset(60f, 40f), position = Offset(510f, 490f))
        handleShapeOrManipulateDragEnd(
            interactionState = drawState,
            paths = paths,
            currentTool = DrawingTool.RECTANGLE,
            currentColor = Color.Blue,
            strokeWidth = 6f,
            shapeFilled = false,
            creationThreshold = 6f,
            callbacks = callbacks
        )
        assertNull(updatedPath)
        val created = addedPath as DrawingPath.RectanglePath
        assertNotNull(created)
        assertEquals(Offset(450f, 450f), created.topLeft)
        assertEquals(Offset(510f, 490f), created.bottomRight)
    }
}
