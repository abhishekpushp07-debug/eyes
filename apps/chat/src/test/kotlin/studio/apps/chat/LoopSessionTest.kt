package studio.apps.chat

import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.PhotoPage
import studio.apps.chat.media.sessionLoop
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.world.Item
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.pack.PackCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Synthetic operation indices, lengths and viewport.
internal class LoopSessionTest {
    private val fixture = MediaSessionFixture(mixedAlbum = true)
    private val source = fixture.pack
    private val size = IntSize(320, 224)
    private val slot = Slot()

    private fun episode(): EpisodePack {
        val ops = source.ops.toMutableList()
        val message = ops[3] as Op.Say
        ops[3] = message.copy(body = Body.Media("video.loop", seconds = 1))
        val refs = source.header.assetRefs.filterNot { it.id == "wide" }
        val pack = EpisodePack(source.header, ops).withAssets(false, refs)
        return checkNotNull(PackCodec.V1.decode(PackCodec.V1.encode(pack)).getOrNull())
    }

    @Test
    fun reducedRowsStayStaticAndOldPagesCannotReadAfterDetach() {
        val pack = episode()
        fixture.playing(pack).use { time ->
            val owner = time.director
            owner.intent(Intent.SetPace(Pace.INSTANT))
            time.advance(0)
            owner.intent(
                Intent.Unlock(
                    owner.state.value.director.notices
                        .single(),
                ),
            )
            time.advanceUntilIdle()
            val graph = InstalledChat(owner, fixture.title, pack, slot)
            val media = assertNotNull(graph.services.media(graph.host))
            val row =
                owner.state.value.view
                    .items(fixture.context)
                    .single() as Item.Bubble
            val page = PhotoPage(fixture.thread, row, 0)
            val loops = assertNotNull(media.loops)
            assertTrue(loops === graph.services.media(graph.host)?.loops)
            assertNull(loops.bind(media.photos, PhotoPage(fixture.thread, row, 1), size))
            val bound = assertNotNull(loops.bind(media.photos, page, size))
            withConversation(content = { sessionLoop(media, page, size, reduced = true) }) { view ->
                assertTrue("real" in view.mediaLabels())
                assertEquals(0, slot.reads)
            }
            assertNotNull(bound.bytes())
            graph.host.close()
            assertNull(bound.bytes())
            assertEquals(1, slot.reads)
        }
    }

    private class Slot :
        SessionPhotosTest.RecordingImages(),
        ChatLoopAssets {
        var reads = 0
        override val loopWorker = Dispatchers.Default

        override fun reserveLoop(bytes: Long) = false

        override fun releaseLoop(bytes: Long) = Unit

        override fun readLoop(asset: AssetRef): ByteArray {
            assertEquals("real", asset.id)
            reads++
            return byteArrayOf()
        }
    }
}
