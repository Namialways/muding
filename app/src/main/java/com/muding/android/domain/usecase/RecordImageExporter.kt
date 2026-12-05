package com.muding.android.domain.usecase

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.muding.android.data.image.BitmapDecodeSizing
import com.muding.android.data.image.ImageExportRepository
import com.muding.android.data.image.UriBitmapDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class RecordImageExporter(
    private val context: Context,
    private val imageExportRepository: ImageExportRepository
) {

    private val bitmapDecoder = UriBitmapDecoder(context.contentResolver)

    suspend fun saveToGallery(imageUri: String): Result<Unit> {
        return runExportWithResource(
            imageUri = imageUri,
            loadResource = { uriString -> decodeSampledBitmap(uriString) },
            releaseResource = { bitmap ->
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            },
            action = { bitmap ->
                val savedUri = imageExportRepository.saveToGallery(bitmap)
                if (savedUri == null) {
                    throw IllegalStateException("写入相册失败")
                }
            }
        )
    }

    suspend fun shareImage(imageUri: String): Result<Unit> {
        return runExportWithResource(
            imageUri = imageUri,
            loadResource = { uriString -> decodeSampledBitmap(uriString) },
            releaseResource = { bitmap ->
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            },
            action = { bitmap ->
                imageExportRepository.shareImage(bitmap)
            }
        )
    }

    private suspend fun decodeSampledBitmap(imageUri: String): Bitmap? = withContext(Dispatchers.IO) {
        val uri = resolveExportUri(imageUri) ?: return@withContext null
        bitmapDecoder.decodeSampled(
            uri = uri,
            target = exportDecodeTarget()
        )
    }

    private fun resolveExportUri(imageUri: String): Uri? {
        val trimmed = imageUri.trim()
        if (trimmed.isEmpty()) {
            return null
        }
        val parsed = Uri.parse(trimmed)
        if (parsed.scheme.isNullOrBlank()) {
            val file = File(trimmed)
            return if (file.exists()) Uri.fromFile(file) else null
        }
        return parsed
    }

    companion object {
        // BitmapDecodeSizing 以 target * 2 为降采样阈值：2048 目标保证 4096px 内无损、超大图自动采样防 OOM
        private const val EXPORT_DECODE_TARGET_PX = 2048

        internal fun exportDecodeTarget(): BitmapDecodeSizing.DecodeTarget {
            return BitmapDecodeSizing.DecodeTarget(
                widthPx = EXPORT_DECODE_TARGET_PX,
                heightPx = EXPORT_DECODE_TARGET_PX
            )
        }
    }
}

internal suspend fun <T> runExportWithResource(
    imageUri: String,
    loadResource: suspend (String) -> T?,
    releaseResource: (T) -> Unit,
    action: suspend (T) -> Unit
): Result<Unit> = runCatching {
    val trimmed = imageUri.trim()
    if (trimmed.isEmpty()) {
        throw IllegalStateException("图片路径为空")
    }
    val resource = loadResource(trimmed)
        ?: throw IllegalStateException("无法读取图片文件")
    try {
        action(resource)
    } finally {
        releaseResource(resource)
    }
}
