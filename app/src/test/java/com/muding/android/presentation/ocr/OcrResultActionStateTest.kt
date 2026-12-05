package com.muding.android.presentation.ocr

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrResultActionStateTest {

    @Test
    fun `can start translation only when source text is non blank and idle`() {
        assertTrue(canStartTranslation("Hello world", isTranslating = false))
        assertFalse(canStartTranslation("   ", isTranslating = false))
        assertFalse(canStartTranslation("Hello world", isTranslating = true))
    }

    @Test
    fun `translated text actions require non blank output and idle state`() {
        assertTrue(canActOnTranslatedText("你好世界", isTranslating = false))
        assertFalse(canActOnTranslatedText("", isTranslating = false))
        assertFalse(canActOnTranslatedText("   ", isTranslating = false))
        assertFalse(canActOnTranslatedText("你好世界", isTranslating = true))
    }
}
