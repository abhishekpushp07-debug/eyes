package studio.apps.photos

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.media.PhotoBounds
import studio.ui.phone.plugin.PhoneImage
import studio.ui.phone.plugin.PhotoSlot
import studio.ui.testkit.ViewFrames
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** What stands on a page of the app, and what the page asks the picture loader for. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@Suppress("MagicNumber") // Days of May and days that are left.
internal class PhotosPageTest {
    private val frames = ViewFrames()
    private val asked = mutableSetOf<String>()
    private val seat = Seat()
    private var page by mutableStateOf(gallery(emptyList()))

    /** Remembers who was asked for. */
    private val slot =
        object : PhotoSlot by PaintedPictures {
            @Composable
            override fun Image(
                asset: PhoneImage,
                sizePx: IntSize,
                modifier: Modifier,
                contentDescription: String?,
            ) {
                asked += asset.ref.id
                PaintedPictures.Image(asset, sizePx, modifier, contentDescription)
            }
        }

    private fun shot(
        id: String,
        day: Int,
    ): Picture = picture(id, day).run { copy(held = held.copy(frames = persistentListOf(frame(id, day, alt = id)))) }

    @Test
    fun `an empty bin does not say that this phone has no pictures yet`() =
        shown {
            assertTrue("No photos yet" in words())
            seat.move { it.go(Place.Bin) }
            frames.advance(100)
            assertTrue("Nothing here" in words())
            assertFalse("No photos yet" in words())
        }

    @Test
    fun `the bin says how long each picture still lies there`() {
        page = gallery(emptyList(), bin = listOf(29, 1, 0).mapIndexed { at, left -> picture("p$at", 3).thrown(left) })
        seat.move { it.go(Place.Bin) }
        shown { assertEquals(listOf("29 days left", "1 day left", "Only today"), words().drop(1)) }
    }

    /** The story closes or removes an album while he looks into it. He does not stay in a room that is gone. */
    @Test
    fun `an album that is gone puts him back before the list`() {
        val pictures = listOf(picture("p0", 9), picture("p1", 8))
        page = gallery(pictures, mapOf("family" to listOf(0), "work" to listOf(1)))
        seat.move { it.go(Place.Album("family")) }
        shown {
            assertTrue("family" in words())
            page = gallery(pictures, mapOf("family" to null, "work" to listOf(1)))
            frames.advance(100)
            assertTrue("Albums" in words(), "${words()}")
        }
    }

    @Test
    fun `a clip is asked for by its poster and a picture that was never painted by nobody`() {
        val film = picture("film", 9, clip = clip("poster", seconds = 12))
        page = gallery(listOf(film, picture("plain", 9), picture("missing", 9, placeholder = true)))
        shown { assertEquals(setOf("poster", "plain"), asked) }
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
            assertFalse("p3" in asked, "The bin does not call for a look")
        }
    }

    /** Above the grid stands the header, and on some phones the tape. A picture flies out of its tile, not out of them. */
    @Test
    fun `the grid knows where on the glass a tile lies`() {
        val tiles = Tiles(null)
        val rows = gallery(List(6) { shot("p$it", 9) }).newest
        shown({ Box(Modifier.padding(top = 100.dp)) { photoGrid(rows, tiles, slot, {}, {}) } }) {
            val seen = nodes().single { "p4" in it.said() }.boundsInRoot
            assertEquals(PhotoBounds(seen.left, seen.top, seen.width, seen.height), tiles.of("p4"))
        }
    }

    private fun shown(
        glass: @Composable () -> Unit = { photosScreen(page, seat, slot) },
        play: ComposeView.() -> Unit,
    ) = frames.mount { view ->
        view.setContent {
            StudioTheme(dark = false, reduceMotion = true) {
                CompositionLocalProvider(LocalStudioLexicon provides Words.of("en"), content = glass)
            }
        }
        frames.advance(100)
        view.play()
    }

    /** From top to bottom, and nothing that only a reader hears. */
    private fun ComposeView.words() = nodes().sortedBy { it.boundsInRoot.top }.flatMap { it.read() }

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

    private fun ComposeView.press(label: String) {
        val button = nodes().single { SemanticsActions.OnClick in it.config && label in it.said() + it.read() }
        assertEquals(true, button.config[SemanticsActions.OnClick].action?.invoke())
        frames.advance(200)
    }

    private fun SemanticsNode.read() = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

    private fun SemanticsNode.said() = config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()

    private fun ComposeView.nodes(): List<SemanticsNode> =
        (getChildAt(0) as RootForTest)
            .also { it.measureAndLayoutForTest() }
            .semanticsOwner
            .getAllSemanticsNodes(mergingEnabled = true)

    private companion object {
        const val ALBUMS = "Albums"
        const val BIN = "Recently deleted, 1 photo"
        const val TILE = 90
        const val DARK = 0.3f
    }
}
