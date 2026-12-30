package studio.surfaces.place

import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.SemanticsActions
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.place.Places.Ask
import studio.surfaces.StoreRoomPlace
import studio.surfaces.clickable
import studio.surfaces.description

/** A phone that cannot read the picture of a stand draws the floor in its place, and it is answered in just the same. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class LostPicturesTest {
    private val place = StoreRoomPlace.named

    private fun label(stand: String) = place.stands.first { it.id == stand }.label

    private fun open(
        tier: PlaceTier,
        ask: Ask,
        picture: suspend (String) -> ImageBitmap?,
        play: PlaceDesk.() -> Unit,
    ) {
        val hand = TestHand(place, PlaceState(tier, Whereabouts(Showing.ROOM, "a", "ground")), ask)
        PlaceDesk.open(
            hand,
            page = { media ->
                PlaceScreen(place, remember(media) { PlaceMedia(media.scene) { picture(it.value) } }, hand) {}
            },
            play = play,
        )
    }

    /** Only the drawing has an action for each of its pins. */
    private fun PlaceDesk.drawn() = nodes().any { SemanticsActions.CustomActions in it.config }

    private fun PlaceDesk.seen() =
        nodes()
            .filter { !it.clickable }
            .map { it.description }
            .filter { it.isNotEmpty() }
            .distinct()

    @Test
    fun everyQuestionIsAnsweredOnTheDrawing() {
        for (tier in PlaceTier.entries) {
            open(tier, Ask.TOUCH, { null }) {
                assertTrue("$tier", drawn())
                touch(place.label, hand.plan("square"))
                assertEquals("$tier", "square", hand.state.thing)
                press(label("c"))
                assertTrue("$tier", drawn() && label("c") in chosen())
                assertEquals("$tier", "c" to true, hand.state.at.stand to hand.state.stood)
            }
            open(tier, Ask.TAPE, { null }) {
                for ((stand, ends) in mapOf("b" to listOf("crate-a", "crate-b"), "d" to listOf("hatch-b", "hatch-c"))) {
                    press(label(stand))
                    for (end in ends) touch(place.label, hand.plan(end))
                    assertEquals("$tier", ends, hand.state.tape)
                }
                assertEquals("$tier", HATCH, hand.reading?.centimetres)
            }
        }
    }

    @Test
    fun nobodySeesTheDrawingWhileAPictureIsRead() {
        for (tier in PlaceTier.entries - PlaceTier.FULL) {
            val late = CompletableDeferred<Unit>()
            open(tier, Ask.TOUCH, { name -> late.await().let { StoreRoomPlace.image(name) } }) {
                repeat(A_FEW) {
                    assertFalse("$tier", drawn())
                    pass(ONE_FRAME)
                }
                late.complete(Unit)
                repeat(A_FEW) {
                    pass(ONE_FRAME)
                    assertFalse("$tier", drawn())
                }
                assertEquals("$tier", listOf(label("a")), seen())
            }
        }
    }

    @Test
    fun theDrawingStaysUntilThereIsAPicture() {
        val late = CompletableDeferred<Unit>()
        val picture: suspend (String) -> ImageBitmap? = { name ->
            if ("-a" in name) null else late.await().let { StoreRoomPlace.image(name) }
        }
        open(PlaceTier.STILL, Ask.TOUCH, picture) {
            press(label("b"))
            assertTrue("nothing is there yet", drawn())
            late.complete(Unit)
            pass()
            assertFalse(drawn())
            assertEquals(listOf(label("b")), seen())
        }
    }

    @Test
    fun aModelNeedsNoPicture() =
        open(PlaceTier.FULL, Ask.TOUCH, { null }) {
            assertTrue(drawn())
            firstFrame()
            assertFalse(drawn())
            model.fail("the driver is gone")
            pass()
            assertTrue(drawn())
        }

    private companion object {
        const val A_FEW = 20
        const val HATCH = 70
        const val ONE_FRAME = 16L
    }
}
