package com.klipy.demoapp.data

import com.klipy.demoapp.presentation.features.conversation.model.MediaType
import com.klipy.sdk.model.Category
import com.klipy.sdk.model.MediaData
import com.klipy.sdk.model.MediaItem
import com.klipy.sdk.model.MediaRequestOptions
import com.klipy.sdk.model.MetaData
import com.klipy.sdk.model.ShareTriggerOptions
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import com.klipy.sdk.KlipyRepository as SdkRepository
import com.klipy.sdk.model.MediaType as SdkMediaType

class KlipySdkRepositoryTest {
    @Test fun sampleRetainsItsThreeMediaTabs() = runBlocking {
        val repository = KlipyRepositoryImpl(RecordingSdk())
        assertEquals(listOf(MediaType.GIF, MediaType.STICKER, MediaType.CLIP), repository.getAvailableMediaTypes())
    }

    @Test fun categoriesResetPagingAndKeepLabelsQueriesAndOptionalPreviews() = runBlocking {
        val sdk = RecordingSdk().apply {
            categories = Result.success(listOf(Category("Greetings", "hello", "https://example.invalid/hello.gif"), Category("Happy", "happy")))
        }
        val data = KlipyRepositoryImpl(sdk).getCategories(MediaType.GIF).getOrThrow()

        assertEquals(listOf(SdkMediaType.GIF), sdk.resets)
        assertEquals(listOf("recent", "trending", "hello", "happy"), data.map { it.query })
        assertEquals("Greetings", data[2].title)
        assertEquals("https://example.invalid/hello.gif", data[2].url)
        assertEquals("", data[3].url)
    }

    @Test fun mixedMediaAndAdPayloadsReachTheExistingGridWithoutAutomaticTracking() = runBlocking {
        val sdk = RecordingSdk().apply {
            media = Result.success(MediaData(listOf(
                MediaItem("gif", "Greeting", null, MetaData("https://example.invalid/thumb.gif", 120, 80), MetaData("https://example.invalid/full.gif", 600, 400), SdkMediaType.GIF),
                MediaItem("sticker", null, null, null, null, SdkMediaType.STICKER),
                MediaItem("clip", null, null, null, MetaData("https://example.invalid/video.mp4", 320, 240), SdkMediaType.CLIP),
                MediaItem("ad", null, null, MetaData("<html>Ad</html>", 320, 50), null, SdkMediaType.AD)
            ), 120, 0.25f))
        }
        var measurementUpdates = 0
        val data = KlipyRepositoryImpl(sdk) { measurementUpdates++ }.getMediaData(MediaType.GIF, "hello").getOrThrow()

        assertEquals(1, measurementUpdates)
        assertEquals(listOf(SdkMediaType.GIF to "hello"), sdk.requests)
        assertEquals(listOf(MediaType.GIF, MediaType.STICKER, MediaType.CLIP, MediaType.AD), data.mediaItems.map { it.mediaType })
        assertEquals("https://example.invalid/full.gif", data.mediaItems.first().highQualityMetaData?.url)
        assertEquals("<html>Ad</html>", data.mediaItems.last().lowQualityMetaData?.url)
        assertEquals(120, data.itemMinWidth)
        assertEquals(0.25f, data.adMaxResizePercentage)
        assertTrue(sdk.actions.isEmpty())
    }

    @Test fun sdkFailuresStayFailuresInsteadOfBecomingEmptyResults() = runBlocking {
        val failure = IOException("offline")
        val sdk = RecordingSdk().apply {
            categories = Result.failure(failure)
            media = Result.failure(failure)
        }
        val repository = KlipyRepositoryImpl(sdk)
        assertSame(failure, repository.getCategories(MediaType.STICKER).exceptionOrNull())
        assertSame(failure, repository.getMediaData(MediaType.STICKER, "happy").exceptionOrNull())
    }

    @Test fun explicitMediaActionsKeepTheirTypeSlugAndReason() = runBlocking {
        val sdk = RecordingSdk()
        val repository = KlipyRepositoryImpl(sdk)
        repository.triggerShare(MediaType.GIF, "hello").getOrThrow()
        repository.triggerView(MediaType.CLIP, "video").getOrThrow()
        repository.report(MediaType.STICKER, "wave", "inappropriate").getOrThrow()
        repository.hideFromRecent(MediaType.GIF, "hello").getOrThrow()
        assertEquals(listOf("share:GIF:hello", "view:CLIP:video", "report:STICKER:wave:inappropriate", "hide:GIF:hello"), sdk.actions)
    }

    private class RecordingSdk : SdkRepository {
        var categories: Result<List<Category>> = Result.success(emptyList())
        var media: Result<MediaData> = Result.success(MediaData.EMPTY)
        val resets = mutableListOf<SdkMediaType>()
        val requests = mutableListOf<Pair<SdkMediaType, String>>()
        val actions = mutableListOf<String>()
        override suspend fun getAvailableMediaTypes() = listOf(SdkMediaType.GIF, SdkMediaType.STICKER, SdkMediaType.CLIP, SdkMediaType.MEME, SdkMediaType.AD)
        override suspend fun getCategories(mediaType: SdkMediaType, options: MediaRequestOptions) = categories
        override suspend fun getMedia(mediaType: SdkMediaType, filter: String, options: MediaRequestOptions): Result<MediaData> {
            requests += mediaType to filter
            return media
        }
        override suspend fun getTrending(mediaType: SdkMediaType, options: MediaRequestOptions): Result<MediaData> = error("Use getMedia")
        override suspend fun search(mediaType: SdkMediaType, query: String, options: MediaRequestOptions): Result<MediaData> = error("Use getMedia")
        override suspend fun getRecent(mediaType: SdkMediaType, options: MediaRequestOptions): Result<MediaData> = error("Use getMedia")
        override suspend fun getItems(mediaType: SdkMediaType, ids: List<String>, slugs: List<String>): Result<MediaData> = error("Unused")
        override suspend fun triggerShare(mediaType: SdkMediaType, slug: String, options: ShareTriggerOptions): Result<Unit> {
            actions += "share:$mediaType:$slug"; return Result.success(Unit)
        }
        override suspend fun triggerView(mediaType: SdkMediaType, slug: String): Result<Unit> {
            actions += "view:$mediaType:$slug"; return Result.success(Unit)
        }
        override suspend fun report(mediaType: SdkMediaType, slug: String, reason: String): Result<Unit> {
            actions += "report:$mediaType:$slug:$reason"; return Result.success(Unit)
        }
        override suspend fun hideFromRecent(mediaType: SdkMediaType, slug: String): Result<Unit> {
            actions += "hide:$mediaType:$slug"; return Result.success(Unit)
        }
        override fun reset(mediaType: SdkMediaType) { resets += mediaType }
    }
}
