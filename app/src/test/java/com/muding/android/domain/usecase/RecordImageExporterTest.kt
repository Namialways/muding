package com.muding.android.domain.usecase

import com.muding.android.data.image.BitmapDecodeSizing
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordImageExporterTest {

    @Test
    fun `export decode target preserves up to 4096px and downsamples oversized images`() {
        val target = RecordImageExporter.exportDecodeTarget()

        assertEquals(
            1,
            BitmapDecodeSizing.calculateInSampleSize(
                width = 3840,
                height = 2160,
                targetWidth = target.widthPx,
                targetHeight = target.heightPx
            )
        )
        assertTrue(
            BitmapDecodeSizing.calculateInSampleSize(
                width = 8000,
                height = 6000,
                targetWidth = target.widthPx,
                targetHeight = target.heightPx
            ) >= 2
        )
    }

    @Test
    fun `export fails without loading when image uri is blank`() = runBlocking {
        var loaded = false
        val result = runExportWithResource<String>(
            imageUri = "   ",
            loadResource = {
                loaded = true
                "bitmap"
            },
            releaseResource = {},
            action = {}
        )

        assertTrue(result.isFailure)
        assertTrue(!loaded)
    }

    @Test
    fun `export fails cleanly when resource decoding returns null`() = runBlocking {
        var released = false
        val result = runExportWithResource<String>(
            imageUri = "content://muding/missing.png",
            loadResource = { null },
            releaseResource = { released = true },
            action = {}
        )

        assertTrue(result.isFailure)
        assertTrue(!released)
    }

    @Test
    fun `export always releases loaded resource on both success and failure`() = runBlocking {
        var releasedOnSuccess = false
        val successResult = runExportWithResource(
            imageUri = "content://muding/ok.png",
            loadResource = { "bitmap_ok" },
            releaseResource = { releasedOnSuccess = true },
            action = {}
        )
        assertTrue(successResult.isSuccess)
        assertTrue(releasedOnSuccess)

        var releasedOnFailure = false
        val failureResult = runExportWithResource(
            imageUri = "content://muding/fail.png",
            loadResource = { "bitmap_fail" },
            releaseResource = { releasedOnFailure = true },
            action = { throw IllegalStateException("写入失败") }
        )
        assertTrue(failureResult.isFailure)
        assertTrue(releasedOnFailure)
    }
}
