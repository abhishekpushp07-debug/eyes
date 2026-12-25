package studio.apps.chat

import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.launch
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.PhotoPage
import studio.script.model.ContactKind
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // The viewport and page indices identify independent album pages.
internal class ImageFailureCallbackTest {
    private val album = MediaSessionFixture(mixedAlbum = true)
    private val size = IntSize(320, 224)

    @Test
    fun onlyActivePackedAssetsMayStopRetriesAndReplaceTheExistingReservation() {
        album.playing().use { time ->
            album.unlock(time)
            val graph = InstalledChat(time.director, album.title, album.pack)
            val pictures = assertNotNull(graph.services.media(graph.host)).photos
            val row =
                time.director.state.value.view
                    .items(album.context)
                    .single()
            val page = PhotoPage(album.thread, row, 0)
            val assets = pictures.pages(album.thread, row)
            val slot = graph.images as SessionPhotosTest.RecordingImages
            val report = assertNotNull(slot.onImageUnavailable)
            report(assets[1])
            report(assets.first().copy(id = "other"))
            assertEquals(0, graph.services.unavailableAssets)
            withConversation(content = { pictures.thumbnail(page, size) }) { view ->
                assertTrue("real" in view.mediaLabels())
                repeat(2) { report(assets.first()) }
                view.layoutChat()
                assertEquals(1, graph.services.unavailableAssets)
                assertFalse("real" in view.mediaLabels())
                assertTrue("Unavailable" in view.mediaLabels())
            }
            graph.services.images.prefetch(assets.first(), size)
            time.scope.launch { graph.services.images.prefetchViewer(assets.first(), size) }
            time.advanceUntilIdle()
            assertEquals(1, slot.prefetched.size)
            assertTrue(slot.viewers.isEmpty())
            graph.host.close()
            assertNull(slot.onImageUnavailable)
            report(assets.first())
            assertEquals(1, graph.services.unavailableAssets)
        }
    }

    @Test
    fun aBrokenPictureOfAPlaceLeavesTheDrawnMap() {
        val sender =
            album.cast.contacts
                .first { it.kind == ContactKind.PERSON }
                .id
        val place = Op.Say(sender, Body.Media("location.pin", caption = "Back gate"))
        val picture = AssetRef("real", "image", false, hash = album.title.assets["real"], op = 1)
        val pack =
            EpisodePack(album.pack.header, listOf(Op.Enter(album.context), place, Op.Lock("Done", true)))
                .withAssets(false, listOf(picture))
                .withHashes()
        album.playing(pack).use { time ->
            val visit = TimelinePassage(album, time, pack)
            time.advance(0L)
            visit.open()
            visit.reveal(1)
            visit.mount { view, graph ->
                view.settleChat(24)
                assertTrue("real" in view.mediaLabels())
                assertNotNull((graph.images as ChatImageErrors).onImageUnavailable)(picture)
                view.settleChat(4)
                val labels = view.mediaLabels()
                assertTrue("Back gate" in labels)
                assertFalse("real" in labels || "Unavailable" in labels, labels.toString())
            }
        }
    }
}
