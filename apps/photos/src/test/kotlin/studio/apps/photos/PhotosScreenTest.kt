package studio.apps.photos

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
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
import kotlin.test.assertNotEquals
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

    /** A reader jumps from day to day, as the eye does. */
    @Test
    fun `the page and each of its days are headings, and a picture without a day says so`() {
        val undated = picture("p2").run { copy(held = held.copy(frames = persistentListOf(frame("p2", alt = "p2")))) }
        page = gallery(listOf(shot("p0", 9), shot("p1", 8), undated))
        shown {
            assertEquals(listOf("Photos", "9 May 2031", "8 May 2031", "Date not recorded"), headings())
        }
    }

    /** Small signs, and no picture test sees one of them go: together they are fewer dots than it forgives. */
    @Test
    fun `the signs in the corners and beside the albums are drawn`() {
        val (one, two, three) = listOf(shot("p0", 9), shot("p1", 8), shot("p2", 7))
        val burst = one.copy(held = one.held.copy(frames = persistentListOf(one.held.cover, one.held.cover)))
        val albums = mapOf("all" to listOf(0, 1), "few" to listOf(2), "secret" to null)
        page = gallery(listOf(burst, two, three), albums, listOf(shot("p3", 3).thrown(1)))
        shown {
            assertTrue(ink("p0, 2 photos in one go", corner = 16) > 0, "A burst says how many it is")
            assertEquals(0, ink("p1", corner = 16))
            press(ALBUMS)
            val (secret, gone) = listOf("secret, locked", BIN).map { drawn(it) }
            assertNotEquals(secret.take(TILE), gone.take(TILE), "A lock is not a clock")
            assertTrue(ink("all, 2 photos", corner = 40) > 0)
            assertTrue(ink("few, 1 photo", corner = 40) > 0)
            assertEquals(0, ink("secret, locked", corner = 40), "Nobody learns how many")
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

    private fun ComposeView.headings() =
        nodes().filter { SemanticsProperties.Heading in it.config }.flatMap { it.read() }

    /** The dots of one thing on the page, column after column from the left. */
    private fun ComposeView.drawn(label: String): List<List<Int>> {
        val place = nodes().single { label in it.said() }.boundsInRoot
        val sheet = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }
        val rows = place.top.toInt() until minOf(place.bottom.toInt(), height)
        return (place.left.toInt() until place.right.toInt()).map { x -> rows.map { y -> sheet.getPixel(x, y) } }
    }

    /** How many dark dots lie in the last [corner] columns and rows of it. */
    private fun ComposeView.ink(
        label: String,
        corner: Int,
    ): Int =
        drawn(label).takeLast(corner).sumOf { column ->
            column.takeLast(corner).count { Color.luminance(it) < DARK }
        }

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
        const val TILE = 90
        const val DARK = 0.3f
    }
}
