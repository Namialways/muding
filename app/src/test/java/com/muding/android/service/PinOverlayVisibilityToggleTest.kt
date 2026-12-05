package com.muding.android.service

import com.muding.android.domain.usecase.PinHistorySourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PinOverlayVisibilityToggleTest {

    @Test
    fun `toggle target is null when no overlays exist`() {
        assertNull(resolveToggleAllVisibilityTarget(emptyList()))
    }

    @Test
    fun `toggle target hides all when any overlay is visible`() {
        assertEquals(false, resolveToggleAllVisibilityTarget(listOf(true, true)))
        assertEquals(false, resolveToggleAllVisibilityTarget(listOf(false, true)))
    }

    @Test
    fun `toggle target shows all when all overlays are hidden`() {
        assertEquals(true, resolveToggleAllVisibilityTarget(listOf(false, false)))
    }

    @Test
    fun `overlay title prioritizes display name then cleaned text preview`() {
        assertEquals(
            "报销单.png",
            resolvePinOverlayTitle(" 报销单.png ", "忽略预览", PinHistorySourceType.GALLERY_IMAGE)
        )
        assertEquals(
            "第一行 第二行",
            resolvePinOverlayTitle(null, "第一行\n  第二行", PinHistorySourceType.OCR_TEXT)
        )
        assertEquals(
            "这是一段超过十四个字符的测试…",
            resolvePinOverlayTitle(null, "这是一段超过十四个字符的测试文本内容", PinHistorySourceType.CLIPBOARD_TEXT)
        )
    }

    @Test
    fun `overlay title falls back to readable label for every source type`() {
        assertEquals("截图直贴", resolvePinOverlayTitle(null, "   ", PinHistorySourceType.SCREENSHOT))
        assertEquals("相册贴图", resolvePinOverlayTitle(null, null, PinHistorySourceType.GALLERY_IMAGE))
        assertEquals("剪贴板文字", resolvePinOverlayTitle(null, null, PinHistorySourceType.CLIPBOARD_TEXT))
        assertEquals("OCR 文字", resolvePinOverlayTitle(null, null, PinHistorySourceType.OCR_TEXT))
        assertEquals("编辑后贴图", resolvePinOverlayTitle(null, null, PinHistorySourceType.EDITOR_EXPORT))
        assertEquals("历史恢复", resolvePinOverlayTitle(null, null, PinHistorySourceType.RESTORED_PIN))
    }
}
