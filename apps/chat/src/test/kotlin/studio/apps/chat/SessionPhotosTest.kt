package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.LocalPhotoViewer
import studio.apps.chat.media.MediaLines
import studio.apps.chat.media.PhotoPage
import studio.apps.chat.media.SessionArtwork
import studio.apps.chat.media.SessionPhotos
import studio.apps.chat.media.albumGrid
import studio.apps.chat.media.mediaSender
import studio.apps.chat.media.sessionPhotos
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ir.AssetRef
import studio.script.model.ir.EpisodePack
import studio.ui.phone.plugin.PhoneImage
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.PhotoSlot
import studio.ui.phone.plugin.SessionPhoneHost
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Synthetic screen bounds, page addresses and pixel sizes.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class SessionPhotosTest {
    private val episode = MediaSessionFixture(mixedAlbum = true)
    private val window = IntSize(640, 480)
    private val slot = RecordingImages()

    @Test
    fun aThumbnailAndTheSameFullImageDeclareSeparateLifetimes() {
        episode.playing().use { time ->
            episode.unlock(time)
            val photos = photos(time)
            val item = PhotoPage(episode.thread, first(time), 0)
            withConversation(content = {
                photos.thumbnail(item, window)
                photos.fullImage(item, window, Modifier)
            }) { view ->
                view.layoutChat()
                assertEquals(setOf(false, true), slot.lifetimes.toSet())
            }
        }
    }

    @Test
    fun onlyThisAttachedPlaybackCanBindThePictureSlot() {
        episode.playing().use { time ->
            episode.unlock(time)
            val services =
                object : PhotoServices {
                    override val images: PhotoSlot = slot
                }
            val host = SessionPhoneHost(time.director, episode.title, NoPhotoNavigation, services) {}
            assertNotNull(host.sessionPhotos(time.director, episode.pack))
            episode.playing().use { other ->
                episode.unlock(other)
                assertNull(host.sessionPhotos(other.director, episode.pack))
            }
            host.close()
            assertNull(host.sessionPhotos(time.director, episode.pack))
        }
    }

    @Test
    fun detachingAnOtherwiseLiveSessionClearsTheAlbumAndCancelsViewerWork() {
        episode.playing().use { time ->
            episode.unlock(time)
            val services =
                object : PhotoServices {
                    override val images: PhotoSlot = slot
                }
            val host = SessionPhoneHost(time.director, episode.title, NoPhotoNavigation, services) {}
            val photos = assertNotNull(host.sessionPhotos(time.director, episode.pack))
            slot.suspendViewer = true
            time.scope.launch { photos.observe(episode.thread, window) { window } }
            time.advanceUntilIdle()
            val old = first(time)
            withConversation(content = {
                albumGrid(2, {}) { page ->
                    photos.thumbnail(PhotoPage(episode.thread, old, page), window)
                }
            }) { view ->
                assertTrue("real" in view.mediaLabels())
                assertTrue("PLACEHOLDER" in view.mediaLabels())
                assertEquals(listOf("real"), slot.viewers)
                host.close()
                view.layoutChat()
                time.advanceUntilIdle()
                assertEquals(1, slot.cancelled)
                assertFalse("real" in view.mediaLabels())
                assertFalse("PLACEHOLDER" in view.mediaLabels())
                time.director.intent(Intent.Play(Input.Send))
                time.advanceUntilIdle()
                view.layoutChat()
                assertEquals(listOf("real"), slot.viewers)
                assertEquals(1, slot.prefetched.size)
            }
        }
    }

    @Test
    fun onlyRevealedRealPagesAreMeasuredAndWarmedAcrossSuccessiveVmBatches() {
        episode.playing().use { time ->
            val photos = photos(time)
            val reads = mutableListOf<String>()
            time.scope.launch {
                photos.observe(episode.thread, window) { asset ->
                    reads.add(asset.id)
                    window
                }
            }
            time.advanceUntilIdle()
            assertTrue(reads.isEmpty())
            episode.unlock(time)
            assertEquals(listOf("real"), reads)
            assertEquals(reads, slot.viewers)
            assertTrue(slot.prefetched.isEmpty())
            time.director.intent(Intent.Play(Input.Send))
            time.advanceUntilIdle()
            assertEquals(listOf("real", "second"), reads)
            assertEquals(reads, slot.viewers)
        }
    }

    @Test
    fun reusingAnAssetAcrossRevealedRowsPrefetchesEachMountedSizeOnce() {
        val pack = repeatedPicturePack()
        episode.playing(pack).use { time ->
            val photos = SessionPhotos(time.director, pack, episode.cast, slot)
            val reads = mutableListOf<String>()
            time.scope.launch {
                photos.observe(episode.thread, window) { asset ->
                    reads.add(asset.id)
                    window
                }
            }
            episode.unlock(time)
            val first = first(time)
            val later = mutableStateOf<Item?>(null)
            withConversation(content = {
                Column {
                    photos.thumbnail(PhotoPage(episode.thread, first, 0), window)
                    later.value?.let { photos.thumbnail(PhotoPage(episode.thread, it, 0), window) }
                }
            }) { view ->
                view.layoutChat()
                assertEquals(1, view.mediaLabels().count { it == "real" })
                time.director.intent(Intent.Play(Input.Send))
                time.advanceUntilIdle()
                later.value = time.director.state.value.view.items(episode.context).last()
                view.layoutChat()
                assertEquals(2, view.mediaLabels().count { it == "real" })
                assertEquals(listOf("real" to IntSize(320, 224)), slot.prefetched)
                assertEquals(listOf("real"), slot.viewers)
                assertEquals(slot.viewers, reads)
            }
        }
    }

    private fun repeatedPicturePack(): EpisodePack {
        val original = episode.pack.header.assetRefs.single { it.id == "real" }
        val refs = episode.pack.header.assetRefs.map {
            if (it.id == "second") it.copy(id = original.id, hash = original.hash) else it
        }
        return episode.pack.withAssets(false, refs).withHashes()
    }

    @Test
    fun restartCancelsInFlightViewersAndRetiresAllOldPagesEvenAfterUnlock() {
        episode.playing().use { time ->
            val photos = photos(time)
            slot.suspendViewer = true
            time.scope.launch { photos.observe(episode.thread, window) { window } }
            episode.unlock(time)
            val old = first(time)
            val bounds = mutableStateOf(IntSize(324, 230))
            withConversation(content = {
                albumGrid(2, {}) { page ->
                    photos.thumbnail(PhotoPage(episode.thread, old, page), bounds.value)
                }
            }) { view ->
                view.layoutChat()
                assertTrue("real" in view.mediaLabels())
                assertTrue("PLACEHOLDER" in view.mediaLabels())
                bounds.value = IntSize(326, 231)
                view.layoutChat()
                assertEquals(listOf("real" to IntSize(320, 224)), slot.prefetched)
                assertEquals(listOf("real"), slot.viewers)
                time.director.intent(Intent.StartEpisode(episode.pack.header.episode))
                time.advanceUntilIdle()
                view.layoutChat()
                assertEquals(1, slot.cancelled)
                assertFalse("real" in view.mediaLabels())
                assertFalse("PLACEHOLDER" in view.mediaLabels())
                episode.unlock(time)
                view.layoutChat()
                assertEquals(old, first(time))
                assertFalse("real" in view.mediaLabels())
                assertFalse("PLACEHOLDER" in view.mediaLabels())
                assertEquals(1, slot.prefetched.size)
                assertEquals(listOf("real", "real"), slot.viewers)
            }
        }
    }

    @Test
    fun unknownDimensionsAndForeignEditionsNeverScheduleViewerWork() {
        episode.playing().use { time ->
            val foreign = SessionPhotos(time.director, episode.pack.withContentHash("different"), episode.cast, slot)
            time.scope.launch { foreign.observe(episode.thread, window) { error("Foreign pack accessed") } }
            time.scope.launch { photos(time).observe(episode.thread, window) { null } }
            episode.unlock(time)
            val item = first(time)
            withConversation(content = {
                foreign.thumbnail(PhotoPage(episode.thread, item, 0), window)
                photos(time).thumbnail(PhotoPage(episode.thread, item, 2), window)
            }) { view ->
                view.layoutChat()
                assertTrue(slot.viewers.isEmpty())
                assertTrue(slot.prefetched.isEmpty())
                assertFalse("real" in view.mediaLabels())
            }
        }
    }

    @Test
    fun unknownSenderStaysMaskedInSpokenPhotoFallbackPlaceholderAndQuote() {
        val hidden = MediaSessionFixture(mixedAlbum = true, unknown = true)
        hidden.playing().use { time ->
            hidden.unlock(time)
            val view = time.director.state.value.view
            val item = view.items(hidden.context).single()
            val images = RecordingImages(speakLabel = true)
            val photos = SessionPhotos(time.director, hidden.pack, hidden.cast, images)
            val artwork = SessionArtwork(time.director, hidden.pack, hidden.cast)
            val lines = MediaLines(view, hidden.cast, hidden.words)
            assertEquals("•• 42", artwork.resolve(hidden.thread, item, 1)?.card?.sender)
            assertEquals("•• 42", lines.quote(hidden.thread, item, Color.Blue)?.model?.sender)
            withConversation(content = {
                photos.thumbnail(PhotoPage(hidden.thread, item, 0), window)
            }) { mounted ->
                mounted.layoutChat()
                val labels = mounted.mediaLabels()
                assertTrue(labels.any { "•• 42" in it })
                assertFalse(labels.any { "Artist" in it })
            }
        }
    }

    @Test
    fun unknownContactInOrdinaryThreadCannotExposeRawName() {
        val sender = episode.cast.contacts.single { it.kind != ContactKind.ME }
        val unknown = Contact(sender.id, sender.name, kind = ContactKind.UNKNOWN_NUMBER)
        val cast = Cast(listOf(unknown), episode.cast.threads)
        assertEquals("••••", cast.mediaSender(episode.thread, sender.id))
        assertEquals(sender.name, episode.cast.mediaSender(episode.thread, sender.id))
    }

    private fun first(time: MediaSession): Item =
        time.director.state.value.view
            .items(episode.context)
            .single()

    private fun photos(time: MediaSession) = SessionPhotos(time.director, episode.pack, episode.cast, slot)

    internal open class RecordingImages(
        private val speakLabel: Boolean = false,
    ) : PhotoSlot,
        ChatImageErrors {
        override var onImageUnavailable: ((AssetRef) -> Unit)? = null
        val viewers = mutableListOf<String>()
        val lifetimes = mutableListOf<Boolean>()
        val prefetched = mutableListOf<Pair<String, IntSize>>()
        var suspendViewer = false
        var cancelled = 0

        override fun thumbnailSize(bounds: IntSize): IntSize = IntSize(320, 224)

        override fun viewerSize(
            window: IntSize,
            source: IntSize,
        ): IntSize = source

        override suspend fun prefetchViewer(
            asset: AssetRef,
            sizePx: IntSize,
        ) {
            viewers.add(asset.id)
            if (suspendViewer) {
                try {
                    awaitCancellation()
                } finally {
                    cancelled++
                }
            }
        }

        override fun prefetch(
            asset: AssetRef,
            sizePx: IntSize,
        ) {
            prefetched.add(asset.id to sizePx)
        }

        @Composable
        @Suppress("ktlint:standard:function-naming") // Matches the ImageSlot contract.
        override fun Image(
            asset: PhoneImage,
            sizePx: IntSize,
            modifier: Modifier,
            contentDescription: String?,
        ) {
            val viewer = LocalPhotoViewer.current
            lifetimes.add(viewer)
            if (!viewer) assertTrue(!contentDescription.isNullOrBlank())
            val label = if (speakLabel) checkNotNull(contentDescription) else asset.ref.id
            Box(modifier.semantics { this.contentDescription = label })
        }
    }
}
