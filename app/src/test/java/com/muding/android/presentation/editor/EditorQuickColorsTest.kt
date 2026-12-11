package com.muding.android.presentation.editor

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class EditorQuickColorsTest {

    @Test
    fun `fills default palette when quick access colors are empty`() {
        val colors = buildEditorQuickColors(emptyList(), limit = 6)

        assertEquals(6, colors.size)
        assertEquals(6, colors.distinct().size)
    }

    @Test
    fun `prioritizes user quick access colors without duplicates`() {
        val customPurple = Color(0xFF9B59B6)
        val defaultRed = Color(0xFFFF4D4F)

        val colors = buildEditorQuickColors(listOf(customPurple, defaultRed, customPurple), limit = 6)

        assertEquals(6, colors.size)
        assertEquals(customPurple, colors[0])
        assertEquals(defaultRed, colors[1])
        assertEquals(6, colors.distinct().size)
    }
}
