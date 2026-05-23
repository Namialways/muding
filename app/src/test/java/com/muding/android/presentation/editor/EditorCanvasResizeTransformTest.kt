package com.muding.android.presentation.editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import com.muding.android.domain.model.DrawingPath
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class EditorCanvasResizeTransformTest {

    @Test
    fun `resizes vector annotations when the displayed canvas changes size`() {
        val fromSize = Size(width = 500f, height = 250f)
        val toSize = Size(width = 800f, height = 400f)

        val resized = listOf(
            DrawingPath.ArrowPath(
                start = Offset(50f, 25f),
                end = Offset(250f, 125f),
                color = Color.Red,
                strokeWidth = 5f
            ),
            DrawingPath.RectanglePath(
                topLeft = Offset(20f, 30f),
                bottomRight = Offset(120f, 90f),
                color = Color.Blue,
                strokeWidth = 4f,
                filled = true,
                rotation = 12f
            ),
            DrawingPath.CirclePath(
                center = Offset(100f, 60f),
                radius = 20f,
                color = Color.Green,
                strokeWidth = 6f
            ),
            DrawingPath.TextPath(
                position = Offset(40f, 50f),
                text = "Hello",
                color = Color.Black,
                fontSize = 24f,
                scale = 1.5f,
                rotation = -8f,
                outlineEnabled = true
            )
        ).map { path -> scaleDrawingPathForCanvasResize(path, fromSize, toSize) }

        val arrow = resized[0] as DrawingPath.ArrowPath
        assertEquals(Offset(80f, 40f), arrow.start)
        assertEquals(Offset(400f, 200f), arrow.end)
        assertEquals(8f, arrow.strokeWidth, 0.001f)

        val rectangle = resized[1] as DrawingPath.RectanglePath
        assertEquals(Offset(32f, 48f), rectangle.topLeft)
        assertEquals(Offset(192f, 144f), rectangle.bottomRight)
        assertEquals(6.4f, rectangle.strokeWidth, 0.001f)
        assertEquals(12f, rectangle.rotation, 0.001f)

        val circle = resized[2] as DrawingPath.CirclePath
        assertEquals(Offset(160f, 96f), circle.center)
        assertEquals(32f, circle.radius, 0.001f)
        assertEquals(9.6f, circle.strokeWidth, 0.001f)

        val text = resized[3] as DrawingPath.TextPath
        assertEquals(Offset(64f, 80f), text.position)
        assertEquals(38.4f, text.fontSize, 0.001f)
        assertEquals(1.5f, text.scale, 0.001f)
        assertEquals(-8f, text.rotation, 0.001f)
    }

    @Test
    fun `resizes pen points and rebuilds the drawable path`() {
        val fromSize = Size(width = 500f, height = 250f)
        val toSize = Size(width = 800f, height = 400f)
        val pen = DrawingPath.PenPath(
            path = buildComposePath(
                listOf(
                    Offset(10f, 20f),
                    Offset(30f, 40f),
                    Offset(50f, 60f)
                )
            ),
            color = Color.Red,
            strokeWidth = 3f,
            points = listOf(
                Offset(10f, 20f),
                Offset(30f, 40f),
                Offset(50f, 60f)
            )
        )

        val resized = scaleDrawingPathForCanvasResize(pen, fromSize, toSize) as DrawingPath.PenPath

        assertEquals(
            listOf(
                Offset(16f, 32f),
                Offset(48f, 64f),
                Offset(80f, 96f)
            ),
            resized.points
        )
        assertEquals(4.8f, resized.strokeWidth, 0.001f)
    }

    @Test
    fun `keeps annotations unchanged when a canvas size is not usable`() {
        val path = DrawingPath.CirclePath(
            center = Offset(100f, 60f),
            radius = 20f,
            color = Color.Green,
            strokeWidth = 6f
        )

        assertEquals(
            path,
            scaleDrawingPathForCanvasResize(
                path = path,
                fromSize = Size.Zero,
                toSize = Size(width = 800f, height = 400f)
            )
        )
    }
}
