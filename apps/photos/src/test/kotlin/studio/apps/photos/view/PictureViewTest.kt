package studio.apps.photos.view

import android.view.MotionEvent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.photos.Gallery
import studio.apps.photos.Open
import studio.apps.photos.PaintedPictures
import studio.apps.photos.Seat
import studio.apps.photos.gallery
import studio.apps.photos.photosScreen
import studio.apps.photos.picture
import studio.kernel.AssetId
import studio.script.model.Words
import studio.script.model.ir.ImageRegion
import studio.script.model.story.PictureFacts
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.kit.tokens.MotionTokens
import studio.ui.phone.media.ImagePoint
import studio.ui.phone.media.PhotoBounds
import studio.ui.phone.media.SheetAnswers
import studio.ui.testkit.ViewFrames
import studio.ui.testkit.ViewHand
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Real fingers on an open picture. The page is 360 by 640, so a wide picture fills its width. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@Suppress("MagicNumber") // Places on the glass and on a picture.
internal class PictureViewTest {
    private val frames = ViewFrames()
    private val words = Words.of("en")
    private val seat = Seat()
    private val answers = mutableListOf<Pair<AssetId, String?>>()
    private val middle = Offset(180f, 344f)

    @Test
    fun `an enlarged picture keeps the finger and one at rest turns`() =
        opened(gallery(listOf(picture("a", 9), picture("b", 9), picture("c", 9))), "a") {
            swipe(this)
            assertEquals(Open("b"), seat.visit.open)
            val hand = ViewHand(this)
            hand.down(Offset(160f, 344f))
            hand.second(Offset(200f, 344f), MotionEvent.ACTION_POINTER_DOWN)
            hand.moves(Offset(60f, 344f), other = Offset(300f, 344f))
            hand.second(Offset(300f, 344f), MotionEvent.ACTION_POINTER_UP)
            hand.up()
            frames.advance(400)
            swipe(this)
            swipe(this)
            assertEquals(Open("b"), seat.visit.open)
        }

    @Test
    fun `a region answers only the frame it is seen in`() {
        val clock = ImageRegion("clock", "circle", listOf(0.5, 0.5, 0.1), "Clock")
        val burst = picture("a", 9, frames = 2, regions = listOf(clock))
        // The frames below take their room from the page.
        val middle = middle.copy(y = 308f)
        opened(gallery(listOf(burst)), "a", asked = true) {
            tap(middle)
            assertEquals(1, buttons(CONFIRM).size)
            seat.move { it.look(Open("a", 1)) }
            frames.advance(400)
            assertEquals(0, buttons(CONFIRM).size)
            tap(middle)
            press(CONFIRM)
            tap(Offset(60f, 280f))
            press(CONFIRM)
            assertEquals(listOf(AssetId("a-1") to "clock", AssetId("a-1") to null), answers)
        }
    }

    @Test
    fun `without a question a marked picture says nothing`() {
        val clock = ImageRegion("clock", "circle", listOf(0.5, 0.5, 0.1), "Clock")
        opened(gallery(listOf(picture("a", 9, regions = listOf(clock)))), "a") {
            val before = said()
            tap(middle)
            assertEquals(before, said())
            assertEquals(0, buttons(CONFIRM).size)
            assertEquals(emptyList(), nodes().flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() })
        }
    }

    @Test
    fun `reduced motion opens without a flight`() {
        val tile = PhotoBounds(120f, 200f, 120f, 120f)
        val wide = ImagePoint(400f, 200f)
        assertEquals(PhotoBounds(130f, 235f, 100f, 50f), Flight(MotionTokens.Default.sendFly) { tile }.from(wide, 10f))
        val still = Flight(MotionTokens.Reduced.sendFly) { tile }
        assertNull(still.from(wide, 10f))
        assertEquals(1f, still.progress, "It is there from the first frame on")
        assertNull(Flight(MotionTokens.Default.sendFly) { null }.from(wide, 10f))
    }

    @Test
    fun `a picture flies out of its own tile and back into the tile of the one he turned to`() =
        frames.mount { view ->
            val tiles = mutableListOf<String>()
            val tile = { picture: String -> PhotoBounds(120f, 200f, 120f, 120f).also { tiles += picture } }
            val table = Table(PaintedPictures, { null }, tile, StoryLinks(), seat::move)
            val rows = gallery(listOf(picture("a", 9), picture("b", 9), picture("c", 9))).newest
            seat.move { it.look(Open("b")) }
            view.setContent {
                StudioTheme(reduceMotion = false) {
                    CompositionLocalProvider(LocalStudioLexicon provides words) {
                        seat.visit.open?.let { pictureDeck(rows, it, table) }
                    }
                }
            }
            frames.advance(32)
            (view.getChildAt(0) as RootForTest).measureAndLayoutForTest()
            frames.advance(400)
            assertEquals(setOf("b"), tiles.toSet())
            swipe(view)
            assertEquals(Open("c"), seat.visit.open)
            tiles.clear()
            view.back()
            frames.advance(400)
            assertEquals(setOf("c"), tiles.toSet())
            assertNull(seat.visit.open)
        }

    @Test
    fun `whoever puts a picture back is not asked for its place any more`() =
        opened(gallery(listOf(picture("a", 9))), "a", asked = true, still = false) {
            tap(middle)
            assertEquals(1, buttons(CONFIRM).size)
            back()
            frames.advance(48)
            assertEquals(Open("a"), seat.visit.open, "It is still on its way")
            assertEquals(0, buttons(CONFIRM).size)
        }

    @Test
    fun `the details of a burst are read and answered for the frame that is seen`() {
        val read = mutableListOf<AssetId>()
        val told = mutableListOf<Pair<AssetId, PictureFacts.Field>>()
        val links = StoryLinks(sheet = { SheetAnswers { field -> told.add(it to field) } }, read = { read += it })
        opened(gallery(listOf(picture("a", 9, frames = 2))), "a", links = links) {
            seat.move { it.look(Open("a", 1)) }
            frames.advance(400)
            press("Details")
            frames.advance(900)
            press("Made")
            frames.advance(900)
            press(CONFIRM)
            val seen = AssetId("a-1")
            assertEquals(listOf(seen to PictureFacts.Field.MADE) to listOf(seen), told to read)
        }
    }

    /** He has looked through the frames of one burst, and the next one lies there with the frame that is seen. */
    @Test
    fun `the strip of the next burst shows its own frame`() =
        opened(gallery(listOf(picture("a", 9, frames = 40), picture("b", 9, frames = 40))), "a") {
            fun chosen() = nodes().count { it.config.getOrNull(SemanticsProperties.Selected) == true }
            assertEquals(1, chosen())
            val strip = nodes().last { SemanticsActions.ScrollToIndex in it.config }
            assertEquals(true, strip.config[SemanticsActions.ScrollToIndex].action?.invoke(39))
            frames.advance(200)
            assertEquals(0, chosen(), "control: he has scrolled it away")
            swipe(this)
            assertEquals(Open("b"), seat.visit.open)
            assertEquals(1, chosen(), "The frame he sees is not in the strip")
        }

    @Suppress("LongParameterList") // A test names only what it is about.
    private fun opened(
        gallery: Gallery,
        open: String,
        asked: Boolean = false,
        still: Boolean = true,
        links: StoryLinks =
            StoryLinks({ asset: AssetId, region: String? -> answers += asset to region }.takeIf { asked }),
        play: ComposeView.() -> Unit,
    ) = frames.mount { view ->
        view.setContent {
            StudioTheme(reduceMotion = still) {
                CompositionLocalProvider(LocalStudioLexicon provides words) {
                    photosScreen(gallery, seat, PaintedPictures, links)
                }
            }
        }
        frames.advance(64)
        (view.getChildAt(0) as RootForTest).measureAndLayoutForTest()
        seat.move { it.look(Open(open)) }
        frames.advance(400)
        view.play()
    }

    private fun swipe(view: ComposeView) {
        val hand = ViewHand(view)
        hand.down(Offset(300f, 344f))
        hand.moves(Offset(60f, 350f))
        hand.up()
        frames.advance(1200)
    }

    /** Long enough for the second tap that never comes, and for the row that asks once more. */
    private fun ComposeView.tap(at: Offset) {
        ViewHand(this).tap(at)
        frames.advance(900)
    }

    private fun ComposeView.press(label: String) {
        assertTrue(buttons(label).single().invoke())
        frames.advance(200)
    }

    private fun ComposeView.back() {
        val button = nodes().single { "Back" in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
        assertEquals(true, button.config[SemanticsActions.OnClick].action?.invoke())
    }

    private fun ComposeView.nodes() =
        (getChildAt(0) as RootForTest).semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)

    private fun ComposeView.said() = nodes().mapNotNull { it.config.getOrNull(SemanticsProperties.ContentDescription) }

    private fun ComposeView.buttons(label: String): List<() -> Boolean> =
        nodes().mapNotNull { node ->
            val named = node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == label } == true
            node.config
                .getOrNull(SemanticsActions.OnClick)
                ?.action
                ?.takeIf { named }
        }

    private companion object {
        const val CONFIRM = "Confirm"
    }
}
