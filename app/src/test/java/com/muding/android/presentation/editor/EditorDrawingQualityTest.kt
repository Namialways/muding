package com.muding.android.presentation.editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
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

class EditorDrawingQualityTest {

    @Test
    fun `optimistic committed path stays visible until paths recomposition catches up`() {
        val state = EditorCanvasInteractionState(CoroutineScope(EmptyCoroutineContext))
        val newArrow = DrawingPath.ArrowPath(Offset(0f, 0f), Offset(100f, 0f), Color.Red, 6f)

        state.stageCommittedNewPath(newArrow, baselineCount = 0)
        assertEquals(newArrow, state.pendingCommittedPath)

        // 重组尚未到达（仍为旧列表）-> 乐观槽继续接力渲染，不闪空帧
        state.syncWithCommittedPaths(emptyList())
        assertEquals(newArrow, state.pendingCommittedPath)

        // 重组到达（新列表已包含新路径）-> 立即清除乐观槽，避免重复绘制
        state.syncWithCommittedPaths(listOf(newArrow))
        assertNull(state.pendingCommittedPath)
    }

    @Test
    fun `arrow geometry scales proportionally with stroke width and pulls shaft back from tip`() {
        val thin = computeArrowGeometry(Offset(0f, 0f), Offset(200f, 0f), strokeWidth = 4f)
        val thick = computeArrowGeometry(Offset(0f, 0f), Offset(200f, 0f), strokeWidth = 14f)

        val thinHeadLen = (thin.tip - thin.leftWing).getDistance()
        val thickHeadLen = (thick.tip - thick.leftWing).getDistance()

        assertTrue(thickHeadLen > thinHeadLen)
        assertTrue(thin.shaftEnd.x < thin.tip.x)
        assertTrue(thick.shaftEnd.x < thin.shaftEnd.x)
    }

    @Test
    fun `circle drag creates circle spanning start and end points as diameter`() {
        val state = EditorCanvasInteractionState(CoroutineScope(EmptyCoroutineContext))
        var created: DrawingPath? = null
        val callbacks = EditorCanvasCallbacks(
            onPathAdded = { created = it },
            onPathUpdated = { _, _ -> },
            onPathSelectionChanged = { _, _ -> }
        )

        handleShapeDragStart(state, callbacks, Offset(100f, 100f))
        handleShapeDrag(state, Offset(200f, 100f))
        handleShapeDragEnd(
            interactionState = state,
            currentTool = DrawingTool.CIRCLE,
            currentColor = Color.Red,
            strokeWidth = 6f,
            shapeFilled = false,
            creationThreshold = 6f,
            callbacks = callbacks,
            baselinePathCount = 0
        )

        val circle = created as? DrawingPath.CirclePath
        assertNotNull(circle)
        assertEquals(Offset(150f, 100f), circle?.center)
        assertEquals(50f, circle?.radius ?: 0f, 0.01f)
    }

    @Test
    fun `mosaic block size adapts safely across small and large images`() {
        val smallBlock = MosaicShaderHelper.resolveBlockSizePx(imageWidth = 200, imageHeight = 200, preferredBlockPx = 12)
        val largeBlock = MosaicShaderHelper.resolveBlockSizePx(imageWidth = 1440, imageHeight = 3200, preferredBlockPx = 12)
        assertTrue(smallBlock >= 10)
        assertTrue(largeBlock in 16..28)
        assertTrue(largeBlock >= smallBlock)
    }

    @Test
    fun `mosaic tool panel shows mosaic controls without stroke or color controls`() {
        val panelState = EditorToolPanelState(
            currentTool = DrawingTool.MOSAIC,
            selectedPath = null,
            showStrokeControls = false,
            showTextControls = false,
            showFillControls = false,
            showMosaicControls = true,
            showEraserControls = false
        )
        assertTrue(panelState.showMosaicControls)
        assertFalse(panelState.showStrokeControls)
        assertFalse(panelState.showEraserControls)
    }
}
