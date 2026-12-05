package com.klipy.demoapp.data

import com.klipy.demoapp.domain.KlipyRepository
import com.klipy.demoapp.domain.models.Category
import com.klipy.demoapp.domain.models.MediaData
import com.klipy.demoapp.domain.models.MediaItem
import com.klipy.demoapp.domain.models.MetaData
import com.klipy.demoapp.presentation.features.conversation.model.MediaType
import com.klipy.sdk.KlipyRepository as SdkRepository
import com.klipy.sdk.model.MediaType as SdkMediaType
import com.klipy.sdk.model.MetaData as SdkMetaData

/** Keeps the demo UI models while all API calls and paging use the released SDK. */
class KlipyRepositoryImpl(
    private val sdk: SdkRepository,
    private val updateMeasurements: () -> Unit = {}
) : KlipyRepository {
    override suspend fun getAvailableMediaTypes(): List<MediaType> =
        sdk.getAvailableMediaTypes().mapNotNull { it.toDemoType() }

    override suspend fun getCategories(mediaType: MediaType): Result<List<Category>> {
        val type = mediaType.toSdkType()
        sdk.reset(type)
        return sdk.getCategories(type).map { categories ->
            listOf(
                Category("recent", "https://api.klipy.com/assets/images/category/recent.png", "recent"),
                Category("trending", "https://api.klipy.com/assets/images/category/trending.png", "trending")
            ) + categories.filterNot { it.query in setOf("recent", "trending") }.map {
                Category(title = it.title, url = it.previewUrl.orEmpty(), query = it.query)
            }
        }
    }

    override suspend fun getMediaData(mediaType: MediaType, filter: String): Result<MediaData> {
        updateMeasurements()
        return sdk.getMedia(mediaType.toSdkType(), filter).map { data ->
            MediaData(
                mediaItems = data.mediaItems.mapNotNull { item ->
                    val type = item.mediaType.toDemoType(includeAds = true) ?: return@mapNotNull null
                    MediaItem(item.id, item.title, item.blurPreview,
                        item.lowQualityMetaData?.toDemo(), item.highQualityMetaData?.toDemo(), type)
                },
                itemMinWidth = data.itemMinWidth,
                adMaxResizePercentage = data.adMaxResizePercentage
            )
        }
    }

    override suspend fun triggerShare(mediaType: MediaType, id: String): Result<Any> =
        sdk.triggerShare(mediaType.toSdkType(), id)
    override suspend fun triggerView(mediaType: MediaType, id: String): Result<Any> =
        sdk.triggerView(mediaType.toSdkType(), id)
    override suspend fun report(mediaType: MediaType, id: String, reason: String): Result<Any> =
        sdk.report(mediaType.toSdkType(), id, reason)
    override suspend fun hideFromRecent(mediaType: MediaType, id: String): Result<Any> =
        sdk.hideFromRecent(mediaType.toSdkType(), id)
}

private fun SdkMetaData.toDemo() = MetaData(url, width, height)
private fun MediaType.toSdkType(): SdkMediaType = when (this) {
    MediaType.GIF -> SdkMediaType.GIF
    MediaType.STICKER -> SdkMediaType.STICKER
    MediaType.CLIP -> SdkMediaType.CLIP
    MediaType.AD -> error("Ads are not a media API collection")
}
private fun SdkMediaType.toDemoType(includeAds: Boolean = false): MediaType? = when (this) {
    SdkMediaType.GIF -> MediaType.GIF
    SdkMediaType.STICKER -> MediaType.STICKER
    SdkMediaType.CLIP -> MediaType.CLIP
    SdkMediaType.AD -> if (includeAds) MediaType.AD else null
    SdkMediaType.MEME -> null // This demo's UI has three media tabs.
}
