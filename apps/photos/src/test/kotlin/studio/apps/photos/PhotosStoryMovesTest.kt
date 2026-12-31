package studio.apps.photos

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.script.model.story.Photo
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The story adds pictures and takes them away while he is elsewhere or looks at the page. The page stays under his finger. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@Suppress("MagicNumber") // Rows of a grid, days of May and places on the glass.
internal class PhotosStoryMovesTest {
    private val frames = ViewFrames()
    private val many = List(90) { shot("p$it", 28 - it / 9) }
    private val seat = Seat()
    private var there by mutableStateOf(true)
    private var page by mutableStateOf(gallery(many))

    private fun shot(
        id: String,
        day: Int,
    ): Picture = picture(id, day).run { copy(held = held.copy(frames = persistentListOf(frame(id, day, alt = id)))) }

    @Test
    fun `he comes back to the same place, to the dot`() =
        shown {
            pull(350f)
            val left = tiles
            away {}
            assertEquals(left, tiles)
        }

    /** He never scrolled. The picture that came with a message of a new day is what he opens the app for. */
    @Test
    fun `whoever stood at the top finds a picture of a new day there`() =
        shown {
            assertEquals("p0", tiles.keys.first())
            away { page = gallery(listOf(shot("p99", 29)) + many) }
            assertEquals("p99", tiles.keys.first(), "$said")
        }

    /** The last picture of the album goes, and he is put before the list. Later a new one lies in it. */
    @Test
    fun `an album that comes back does not open by itself`() {
        page = gallery(many, mapOf("family" to listOf(0), "work" to listOf(1)))
        shown {
            press(ALBUMS)
            press("family, 1 photo")
            page = gallery(many.drop(1), mapOf("work" to listOf(0)))
            wait(100)
            page = gallery(many, mapOf("family" to listOf(0), "work" to listOf(1)))
            wait(100)
            assertEquals(1, buttons("work, 1 photo").size, "He has touched nothing: $said")
        }
    }

    /** Beside the running time of a film nothing can be pressed. The tiles that lie under it take the finger. */
    @Test
    fun `a finger under a film opens no other picture`() {
        page = gallery(listOf(picture("film", 29, Photo.Kind.CLIP, clip = clip("film", 12))) + many)
        shown {
            press("Clip, 0:12")
            val time =
                nodes.last {
                    it.config
                        .getOrNull(SemanticsProperties.Text)
                        ?.single()
                        ?.text == "0:12"
                }
            tap(time.boundsInRoot.centerLeft + Offset(8f, 0f))
            assertEquals("film", seat.visit.open?.picture)
        }
    }

    /** "Albums" is wider than "Details", and lies under it. */
    @Test
    @Config(fontScale = 2f)
    fun `a finger beside the details does not fall through to the page below`() {
        page = gallery(many, mapOf("family" to listOf(0)))
        shown {
            val below = buttons(ALBUMS).single().boundsInRoot
            press("p0")
            val above = buttons("Details").single().boundsInRoot
            assertTrue(below.left < above.left, "$below lies wholly under $above")
            tap(Offset((below.left + above.left) / 2, above.center.y))
            assertEquals("p0", open, "$said, $below under $above")
        }
    }

    /** The page only makes room for a picture that did not lie whole on it. */
    @Test
    fun `a picture that he looks at and puts back leaves the page as it was`() =
        shown {
            pull(350f)
            val left = tiles
            press(left.keys.elementAt(4))
            back()
            assertEquals(left, tiles)
        }

    @Test
    fun `a picture he turned back to does not lie half under the header`() =
        shown {
            pull(90f)
            assertTrue(tiles.getValue("p1").run { height < width }, "Half of it is gone: $tiles")
            press("p3")
            repeat(2) { swipe(Offset(60f, 344f), Offset(300f, 350f)) }
            assertEquals("p1", open)
            back()
            assertTrue(tiles.getValue("p1").run { height == width }, "$tiles")
        }

    @Test
    fun `a picture that is taken away moves no other under his finger`() =
        shown {
            pull(1_200f)
            val left = tiles
            page = gallery(many.drop(1))
            wait(100)
            assertEquals(left, tiles)
        }

    /** He looks at the album when its last picture goes. The list stands there, and one step leads out of it. */
    @Test
    fun `one step back leads out of the list that he was put before`() {
        page = gallery(many, mapOf("family" to listOf(0), "work" to listOf(1)))
        shown {
            press(ALBUMS)
            press("family, 1 photo")
            assertEquals(emptyList(), buttons(ALBUMS), "The way in stands on the first page alone")
            page = gallery(many.drop(1), mapOf("work" to listOf(0)))
            wait(100)
            assertEquals(1, buttons("work, 1 photo").size, "$said")
            back()
            assertEquals(1, buttons(ALBUMS).size, "$said")
        }
    }

    /** It is never pushed forward: whoever listens to the list hears it last. */
    @Test
    fun `the bin lies behind every album, and each line is a button`() {
        page = gallery(many, mapOf("family" to listOf(0), "work" to listOf(1)), listOf(shot("p99", 3).thrown(1)))
        shown {
            press(ALBUMS)
            val lines = listOf("family, 1 photo", "work, 1 photo", BIN).map { buttons(it).single() }
            assertEquals(lines, lines.sortedBy { it.boundsInRoot.top })
            assertEquals(setOf(Role.Button), lines.map { it.config.getOrNull(SemanticsProperties.Role) }.toSet())
        }
    }

    @Test
    fun `the bin empties while he looks into it`() {
        page = gallery(many.take(1), bin = listOf(shot("p99", 3).thrown(0)))
        shown {
            press(ALBUMS)
            press(BIN)
            assertTrue("p99, Only today" in said)
            page = gallery(many.take(1))
            wait(100)
            assertTrue("Nothing here" in said, "$said")
            back()
            assertEquals(1, buttons("Recently deleted").size, "It has no number any more: $said")
            back()
            assertEquals(emptyList(), buttons(ALBUMS), "There is nothing behind it any more")
            assertFalse(holdsBack, "The next step belongs to the phone")
        }
    }

    @Test
    fun `a day goes by, and the voice says what stands above the picture`() {
        page = gallery(emptyList(), bin = listOf(shot("p99", 3).thrown(2)))
        seat.move { it.go(Place.Bin) }
        shown {
            assertTrue(said.containsAll(listOf("2 days left", "p99, 2 days left")), "$said")
            page = gallery(emptyList(), bin = listOf(shot("p99", 3).thrown(1)))
            wait(100)
            assertTrue(said.containsAll(listOf("1 day left", "p99, 1 day left")), "$said")
        }
    }

    /** An empty field would look like a picture that is still coming. */
    @Test
    fun `a picture that was never painted has a sign in its place`() {
        page = gallery(listOf(picture("p0", 9, placeholder = true)))
        shown {
            val middle = buttons("Photo").single().boundsInRoot.run { Rect(center, 14f) }
            assertTrue(ink(middle) > 0)
        }
    }

    /** He leaves the app, something happens, and he opens it again. */
    private fun GalleryHand.away(happens: () -> Unit) {
        there = false
        wait(100)
        happens()
        there = true
        wait(100)
    }

    private fun shown(play: GalleryHand.() -> Unit) =
        frames.mount { view ->
            view.setContent {
                StudioTheme(dark = false, reduceMotion = true) {
                    CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                        if (there) photosScreen(page, seat, PaintedPictures)
                    }
                }
            }
            frames.advance(100)
            GalleryHand(view, frames::advance).play()
        }

    private companion object {
        const val ALBUMS = "Albums"
        const val BIN = "Recently deleted, 1 photo"
    }
}
