package com.muding.android.presentation.editor

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorViewportTransformTest {

    @Test
    fun `allows zooming down to min scale and up to max scale with free panning into margins`() {
        val zoomedIn = applyViewportTransformGesture(
            currentScale = 1f,
            currentOffset = Offset.Zero,
            currentRotation = 0f,
            centroid = Offset(540f, 960f),
            stageCenter = Offset(540f, 960f),
            pan = Offset(0f, -260f),
            zoom = 2.5f,
            rotationDelta = 25f,
            stageWidthPx = 1080f,
            stageHeightPx = 1920f,
            contentWidthPx = 1000f,
            contentHeightPx = 800f
        )

        assertEquals(2.5f, zoomedIn.scale, 0.001f)
        assertEquals(25f, zoomedIn.rotation, 0.001f)
        assertEquals(-260f, zoomedIn.offset.y, 0.01f)

        val zoomedOut = applyViewportTransformGesture(
            currentScale = 1f,
            currentOffset = Offset.Zero,
            currentRotation = 0f,
            centroid = Offset(540f, 960f),
            stageCenter = Offset(540f, 960f),
            pan = Offset.Zero,
            zoom = 0.2f,
            rotationDelta = 0f,
            stageWidthPx = 1080f,
            stageHeightPx = 1920f,
            contentWidthPx = 1000f,
            contentHeightPx = 800f
        )
        assertEquals(VIEWPORT_MIN_SCALE, zoomedOut.scale, 0.001f)
    }

    @Test
    fun `snaps viewport rotation cleanly near right angles and keeps arbitrary angles intact`() {
        assertEquals(0f, snapViewportRotationIfClose(3.2f), 0.001f)
        assertEquals(90f, snapViewportRotationIfClose(86.5f), 0.001f)
        assertEquals(-90f, snapViewportRotationIfClose(-93.8f), 0.001f)
        assertEquals(180f, snapViewportRotationIfClose(177f), 0.001f)
        assertEquals(32f, snapViewportRotationIfClose(32f), 0.001f)
    }

    @Test
    fun `viewport state tracks transformed flag and resets cleanly`() {
        val state = EditorViewportState()
        assertFalse(state.isTransformed)

        state.rotation = 18f
        assertTrue(state.isTransformed)

        state.reset()
        assertFalse(state.isTransformed)
        assertEquals(1f, state.scale, 0.001f)
        assertEquals(Offset.Zero, state.offset)
        assertEquals(0f, state.rotation, 0.001f)
    }
}
