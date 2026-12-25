package studio.apps.chat

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.IntSize
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.AlbumActions
import studio.apps.chat.media.AlbumKind
import studio.apps.chat.media.OpenedAlbum
import studio.apps.chat.media.PhotoPage
import studio.apps.chat.media.ZoomState
import studio.apps.chat.media.albumControls
import studio.apps.chat.media.albumViewer
import studio.apps.chat.media.pictureInfo
import studio.apps.chat.media.readPicture
import studio.engine.world.Item
import studio.script.model.ir.PictureDetails
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Two pages in the synthetic album, only the second matches the file action.
class AlbumDetailsTest {
    @Test
    fun onlyTheSettledPageCanAcknowledgeItsRevealedPicture() {
        val episode = MediaSessionFixture(mixedAlbum = true)
        val pack = episode.pictureAction("wide", details = PictureDetails(device = "Camera B"))
        episode.playing(pack).use { time ->
            episode.unlock(time)
            val graph = InstalledChat(time.director, episode.title, pack)
            val host = graph.host
            val photos = assertNotNull(graph.services.media(host)).photos
            val state = time.director.state.value
            val item = state.view.items(episode.context).single() as Item.Bubble
            val initial = PhotoPage(episode.thread, item, 0)
            assertEquals(listOf("real", "wide"), photos.pages(episode.thread, item).map { it.id })
            assertNull(host.pictureInfo(episode.thread, item))
            host.readPicture(episode.thread, item)
            host.readPicture(episode.thread, item, 2)
            host.readPicture(episode.thread, item.copy(seq = item.seq + 1), 1)
            time.advance(0L)
            assertEquals(assertNotNull(state.interaction), time.director.state.value.interaction)
            lateinit var pager: PagerState
            val pictures = List(2) { ZoomState(IntSize(640, 480), IntSize(360, 640)) }
            val album = OpenedAlbum(pictures, 0, AlbumKind.PHOTO)
            withConversation(content = {
                StudioTheme {
                    albumViewer(
                        album,
                        {},
                        controls = { pages, _ ->
                            SideEffect { pager = pages }
                            albumControls(host, photos, initial, pages, AlbumActions({}, {}))
                        },
                    ) {}
                }
            }) { view ->
                view.checkSwipe(pager, time)
            }
        }
    }

    private fun ComposeView.checkSwipe(
        pager: PagerState,
        time: MediaSession,
    ) {
        val expected = assertNotNull(time.director.state.value.interaction)
        val first =
            chatNodes().firstNotNullOf { node ->
                node.config
                    .getOrNull(SemanticsActions.OnClick)
                    ?.action
                    ?.takeIf { node.chatLabel() == "Info" }
            }
        assertTrue(first())
        layoutChat()
        time.advance(0L)
        assertFalse(chatTexts().any { "Camera B" in it })
        assertEquals(expected, time.director.state.value.interaction)
        pager.requestScrollToPage(1)
        layoutChat()
        assertEquals(1, pager.settledPage)
        assertFalse(first())
        time.advance(0L)
        assertEquals(expected, time.director.state.value.interaction)
        SemanticDriver(this).tap("Info")
        layoutChat()
        assertTrue(chatTexts().any { "Camera B" in it })
        time.advanceUntilIdle()
        assertNull(time.director.state.value.interaction)
        assertEquals(
            "Continue",
            time.director.state.value.director.ready
                ?.text,
        )
    }
}
