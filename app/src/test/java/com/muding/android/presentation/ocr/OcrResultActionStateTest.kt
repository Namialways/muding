package com.muding.android.presentation.ocr

import com.muding.android.feature.translation.resolveMissingLocalModelTags
import org.junit.Assert.assertEquals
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

    @Test
    fun `resolves missing local model tags excluding bundled english and formats prompt`() {
        val missingBoth = resolveMissingLocalModelTags(
            sourceLanguageTag = "zh",
            targetLanguageTag = "ja",
            sourceDownloaded = false,
            targetDownloaded = false
        )
        assertEquals(listOf("zh", "ja"), missingBoth)
        assertTrue(formatMissingModelPrompt(missingBoth).contains("中文、日语"))

        val missingOnlySource = resolveMissingLocalModelTags(
            sourceLanguageTag = "zh",
            targetLanguageTag = "en",
            sourceDownloaded = false,
            targetDownloaded = true
        )
        assertEquals(listOf("zh"), missingOnlySource)
        assertTrue(formatMissingModelPrompt(missingOnlySource).contains("中文"))
    }
}
