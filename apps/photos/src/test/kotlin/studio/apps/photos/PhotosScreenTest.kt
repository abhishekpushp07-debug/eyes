package studio.apps.photos

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.PhoneId
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames
import studio.ui.testkit.ViewHand
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** The pages of the app in the hand of a player who goes to and fro. Every tile says its own name. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@Suppress("MagicNumber") // Rows of a grid, days of May and places on the glass.
internal class PhotosScreenTest {
    private val frames = ViewFrames()
    private val many = List(90) { shot("p$it", 28 - it / 9) }
    private var seat by mutableStateOf(Seat())
    private var page by mutableStateOf(gallery(many, mapOf("family" to many.indices.toList())))

    private fun shot(
        id: String,
        day: Int,
    ): Picture = picture(id, day).run { copy(held = held.copy(frames = persistentListOf(frame(id, day, alt = id)))) }

    @Test
    fun `the grid and an album come back to the row he left`() =
        shown {
            scroll(60)
            val left = tiles()
            press(ALBUMS)
            press(FAMILY)
            assertEquals("p0", tiles().first())
            scroll(40)
            val inside = tiles()
            press(BACK)
            press(FAMILY)
            assertEquals(inside, tiles())
            press(BACK)
            press(BACK)
            assertEquals(left, tiles())
        }

    @Test
    fun `the way to the bin is there although no album is and leads back through the list`() {
        page = gallery(listOf(shot("p0", 9)))
        shown { assertEquals(emptyList(), named(ALBUMS)) }
        page = gallery(listOf(shot("p0", 9)), bin = listOf(shot("p1", 3).thrown(1)))
        shown {
            press(ALBUMS)
            press(BIN)
            assertTrue("p1, 1 day left" in said())
            press(BACK)
            assertEquals(1, named(BIN).size)
        }
    }

    @Test
    fun `a picture he turned to lies whole on the page when he puts it back`() =
        shown {
            press(tiles().last())
            repeat(5) { swipe() }
            val open = checkNotNull(seat.visit.open).picture
            press(BACK)
            val tile = named(open).single().boundsInRoot
            assertEquals(tile.width, tile.height, "All of it can be seen")
        }

    @Test
    fun `a picture that arrives moves no row and turns no page`() =
        shown {
            scroll(60)
            val left = tiles()
            page = gallery(listOf(shot("new", 29)) + many)
            frames.advance(100)
            assertEquals(left, tiles())
            press(left[4])
            page = gallery(listOf(shot("newer", 30), shot("new", 29)) + many)
            frames.advance(1_200)
            assertEquals(Open(left[4]), seat.visit.open)
            assertEquals(listOf(left[4]), tiles(Role.Image))
            press(BACK)
            assertTrue(left[4] in tiles())
        }

    @Test
    fun `another phone in the hand opens at its own newest picture`() =
        shown {
            scroll(60)
            val left = tiles()
            val first = seat
            page = gallery(List(90) { shot("q$it", 28 - it / 9) })
            seat = Seat()
            frames.advance(100)
            assertEquals("q0", said().first { it.startsWith("q") })
            page = gallery(many)
            seat = first
            frames.advance(100)
            assertEquals(left, tiles())
        }

    /** The key of his real phone does what the arrow does: one step, and the last one belongs to the phone. */
    @Test
    fun `the back key goes one step at a time and then leaves the app`() =
        shown {
            press(ALBUMS)
            press(FAMILY)
            press(tiles().first())
            val way = List(4) { pressed() }
            assertEquals(listOf(Place.Album("family"), Place.Albums, Place.Newest, null), way)
        }

    /** What he does not see he does not hear either, or he would open a page that he believes to be closed. */
    @Test
    fun `an open picture keeps the page under it silent`() =
        shown {
            press("p4")
            assertEquals(emptyList(), tiles())
            assertEquals(emptyList(), named(ALBUMS))
            press(BACK)
            assertTrue("p4" in tiles())
        }

    @Test
    fun `a closed album says so and is no button`() {
        page = gallery(listOf(shot("p0", 9)), mapOf("secret" to null, "family" to listOf(0)))
        shown {
            press(ALBUMS)
            assertTrue("secret, locked" in said())
            assertEquals(emptyList(), named("secret, locked"))
            assertEquals(1, named("family, 1 photo").size)
        }
    }

    /** Twelve albums are more than this glass holds. The one he comes out of still lies under his finger. */
    @Test
    fun `the list of albums stands where he left it`() {
        page = gallery(listOf(shot("p0", 9)), (0..11).associate { "album $it" to emptyList() })
        shown {
            press(ALBUMS)
            assertEquals(emptyList(), named("album 11"))
            scroll(11)
            press("album 11")
            press(BACK)
            assertEquals(1, named("album 11").size)
        }
    }

    @Test
    fun `each phone keeps its own seat until the story is played anew`() {
        val seats = Seats()
        val own = seats.of(1, PhoneId("own"))
        own.move { it.go(Place.Albums) }
        assertEquals(Visit(), seats.of(1, PhoneId("spare")).visit)
        assertSame(own, seats.of(1, PhoneId("own")))
        assertEquals(Visit(), seats.of(2, PhoneId("own")).visit)
    }

    /** One press on the back key of the phone, and where he stands then. Null: the app let it through. */
    private fun ComposeView.pressed(): Place? {
        val keys = (context as ComponentActivity).onBackPressedDispatcher
        if (!keys.hasEnabledCallbacks()) return null
        keys.onBackPressed()
        frames.advance(200)
        return seat.visit.place
    }

    private fun shown(play: ComposeView.() -> Unit) =
        frames.mount { view ->
            seat = Seat()
            view.setContent {
                StudioTheme(dark = false, reduceMotion = true) {
                    CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                        photosScreen(page, seat, PaintedPictures)
                    }
                }
            }
            frames.advance(64)
            (view.getChildAt(0) as RootForTest).measureAndLayoutForTest()
            view.play()
        }

    private fun ComposeView.scroll(row: Int) {
        val list = nodes().single { SemanticsActions.ScrollToIndex in it.config }
        assertEquals(true, list.config[SemanticsActions.ScrollToIndex].action?.invoke(row))
        frames.advance(100)
    }

    private fun ComposeView.swipe() {
        val hand = ViewHand(this)
        hand.down(Offset(300f, 344f))
        hand.moves(Offset(60f, 350f))
        hand.up()
        frames.advance(1_200)
    }

    private fun ComposeView.press(label: String) {
        assertEquals(
            true,
            named(label)
                .single()
                .config[SemanticsActions.OnClick]
                .action
                ?.invoke(),
        )
        frames.advance(200)
    }

    /** Whatever can be pressed under this name. */
    private fun ComposeView.named(label: String) =
        nodes().filter { node ->
            SemanticsActions.OnClick in node.config && label in node.said() + node.read()
        }

    private fun ComposeView.tiles(role: Role = Role.Button) =
        nodes()
            .filter { it.config.getOrNull(SemanticsProperties.Role) == role && it.layoutInfo.isPlaced }
            .flatMap { it.said() }
            .filter { it.matches(Regex("""p\d+""")) }

    private fun SemanticsNode.read() = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

    private fun ComposeView.said() = nodes().flatMap { it.said() }

    private fun SemanticsNode.said() = config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()

    private fun ComposeView.nodes() =
        (getChildAt(0) as RootForTest).semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)

    private companion object {
        const val ALBUMS = "Albums"
        const val FAMILY = "family, 90 photos"
        const val BIN = "Recently deleted, 1 photo"
        const val BACK = "Back"
    }
}
