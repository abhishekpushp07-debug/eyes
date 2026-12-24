package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.PhotoPage
import studio.apps.chat.media.SessionPhotos
import studio.apps.chat.media.albumGrid
import studio.apps.chat.media.sessionPhotos
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.AppId
import studio.script.model.ir.AssetRef
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.PhotoSlot
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.shell.PhoneNavigator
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
    fun onlyThisAttachedPlaybackCanBindThePictureSlot() {
        episode.playing().use { time ->
            episode.unlock(time)
            val services =
                object : PhotoServices {
                    override val images: PhotoSlot = slot
                }
            val host = SessionPhoneHost(time.director, episode.title, NoNavigation, services) {}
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

    private fun first(time: MediaSession): Item =
        time.director.state.value.view
            .items(episode.context)
            .single()

    private fun photos(time: MediaSession) = SessionPhotos(time.director, episode.pack, episode.cast, slot)

    private class RecordingImages : PhotoSlot {
        val viewers = mutableListOf<String>()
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
            asset: AssetRef,
            sizePx: IntSize,
            modifier: Modifier,
            contentDescription: String?,
        ) {
            assertTrue(!contentDescription.isNullOrBlank())
            Box(modifier.semantics { this.contentDescription = asset.id })
        }
    }
}

private object NoNavigation : PhoneNavigator<Unit, Unit> {
    override fun open(
        app: AppId,
        route: Unit,
    ): Unit = error("Unexpected open")

    override fun push(route: Unit): Unit = error("Unexpected push")

    override fun back(): Unit = error("Unexpected back")

    override fun home(): Unit = error("Unexpected home")

    override fun showSurface(request: Unit): Unit = error("Unexpected surface")
}
