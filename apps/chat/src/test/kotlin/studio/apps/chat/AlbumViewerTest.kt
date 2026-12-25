package studio.apps.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.IntSize
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.apps.chat.media.AlbumKind
import studio.apps.chat.media.OpenedAlbum
import studio.apps.chat.media.PhotoBounds
import studio.apps.chat.media.PhotoPlace
import studio.apps.chat.media.ZoomState
import studio.apps.chat.media.albumViewer
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A page of an album is held like a single photo: enlarged, pushed, turned, pulled away to its own tile. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Suppress("MagicNumber") // Pixels of the tiles, travel of the finger and frames.
internal class AlbumViewerTest {
    private val middle = Offset(180f, 320f)
    private val places =
        listOf(PhotoPlace(PhotoBounds(20f, 400f, 100f, 100f)), PhotoPlace(PhotoBounds(130f, 400f, 100f, 100f)))
    private val pictures = List(2) { ZoomState(IntSize(640, 480), IntSize(360, 640)) }
    private val images = arrayOfNulls<LayoutCoordinates>(2)
    private lateinit var pager: PagerState
    private var closed = 0

    @Test
    fun anEnlargedPageKeepsTheFingerAndASmallOneTurns() =
        show { view ->
            view.doubleTap()
            assertEquals(2f, pictures[0].geometry.scale)
            view.drag(dx = -200f)
            assertEquals(0, pager.currentPage)
            assertTrue(pictures[0].layer.offset.x < 0f)
            view.doubleTap()
            assertEquals(1f, pictures[0].geometry.scale)
            view.drag(dx = -200f)
            assertEquals(1, pager.settledPage)
            assertEquals(0, closed)
        }

    @Test
    fun aPageThatIsPulledAwayFliesIntoItsOwnTile() =
        show { view ->
            assertTrue(places[0].away)
            view.drag(dx = -200f)
            view.drag(dy = 250f, rest = 0)
            assertEquals(listOf(false, true), places.map { it.away })
            var last = 0f
            repeat(40) {
                if (closed == 0) last = checkNotNull(images[1]).boundsInRoot().center.x
                view.settleChat(1)
            }
            assertEquals(1, closed)
            assertEquals(180f, last, 6f)
            assertTrue(places.none { it.away })
        }

    private fun show(inspect: (ComposeView) -> Unit) =
        withConversation(content = {
            StudioTheme {
                val album = OpenedAlbum(pictures, 0, AlbumKind.PHOTO, places)
                albumViewer(album, { closed++ }, controls = { pages, _ -> SideEffect { pager = pages } }) { page ->
                    Box(Modifier.fillMaxSize().background(Color.Red).onPlaced { images[page] = it })
                }
            }
        }) { view ->
            view.settleChat(40)
            inspect(view)
        }

    private fun ComposeView.doubleTap() {
        TimelineFinger(this, middle).lift()
        settleChat(4)
        TimelineFinger(this, middle).lift()
        settleChat(60)
    }

    private fun ComposeView.drag(
        dx: Float = 0f,
        dy: Float = 0f,
        rest: Int = 60,
    ) {
        val finger = TimelineFinger(this, middle)
        repeat(10) { finger.moveBy(dy / 10, dx / 10) }
        finger.lift()
        settleChat(rest)
    }
}
