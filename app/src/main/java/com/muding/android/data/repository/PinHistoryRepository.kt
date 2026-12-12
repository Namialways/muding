package com.muding.android.data.repository

import android.content.Context
import com.muding.android.domain.usecase.PinHistoryMetadata
import com.muding.android.domain.usecase.PinHistoryRecord
import com.muding.android.domain.usecase.PinHistorySourceType
import com.muding.android.domain.usecase.PinHistoryStore

interface PinHistoryRepository {
    fun save(
        imageUri: String,
        annotationSessionId: String?,
        sourceType: PinHistorySourceType,
        metadata: PinHistoryMetadata = PinHistoryMetadata()
    ): String
    fun update(
        id: String,
        imageUri: String,
        annotationSessionId: String?,
        sourceType: PinHistorySourceType,
        metadata: PinHistoryMetadata = PinHistoryMetadata(),
        protectedAssetUri: String? = null
    ): String = save(
        imageUri = imageUri,
        annotationSessionId = annotationSessionId,
        sourceType = sourceType,
        metadata = metadata
    )
    fun list(): List<PinHistoryRecord>
    fun get(id: String): PinHistoryRecord?
    fun setFavorite(id: String, favorite: Boolean): Boolean = false
    fun delete(id: String)
    fun clearUnfavorited() = clear()
    fun clear()
    fun prune(maxCount: Int, maxDays: Int)
    fun visibleDirectoryPath(): String
}

class FilePinHistoryRepository(
    private val context: Context
) : PinHistoryRepository {

    override fun save(
        imageUri: String,
        annotationSessionId: String?,
        sourceType: PinHistorySourceType,
        metadata: PinHistoryMetadata
    ): String {
        return PinHistoryStore.put(context, imageUri, annotationSessionId, sourceType, metadata)
    }

    override fun update(
        id: String,
        imageUri: String,
        annotationSessionId: String?,
        sourceType: PinHistorySourceType,
        metadata: PinHistoryMetadata,
        protectedAssetUri: String?
    ): String {
        return PinHistoryStore.update(
            context = context,
            id = id,
            imageUri = imageUri,
            annotationSessionId = annotationSessionId,
            sourceType = sourceType,
            metadata = metadata,
            protectedAssetUri = protectedAssetUri
        )
    }

    override fun list(): List<PinHistoryRecord> = PinHistoryStore.list(context)

    override fun get(id: String): PinHistoryRecord? = PinHistoryStore.get(context, id)

    override fun setFavorite(id: String, favorite: Boolean): Boolean {
        return PinHistoryStore.setFavorite(context, id, favorite)
    }

    override fun delete(id: String) {
        PinHistoryStore.delete(context, id)
    }

    override fun clearUnfavorited() {
        PinHistoryStore.clearUnfavorited(context)
    }

    override fun clear() {
        PinHistoryStore.clear(context)
    }

    override fun prune(maxCount: Int, maxDays: Int) {
        PinHistoryStore.prune(context, maxCount, maxDays)
    }

    override fun visibleDirectoryPath(): String {
        return PinHistoryStore.visibleDirectoryPath(context)
    }
}
