package studio.app.book3

import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.SlicePlayer
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Ways beside the straight one, through the real screens. */
@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [Config.NEWEST_SDK],
    application = WalkApp::class,
    shadows = [DrawnModel::class],
    qualifiers = "w360dp-h640dp-mdpi",
)
internal class PlaceRoadsTest {
    @get:Rule
    val frames = ActivityFrames()

    private fun walk(play: PlaceWalker.() -> Unit) =
        SlicePlayer(frames).use { phone ->
            val walker = PlaceWalker(phone, WalkTier.ROUND)
            walker.start()
            walker.play()
        }

    private fun PlaceWalker.upToTheLength() {
        enter()
        go("A")
        finger(Spot.SQUARE)
        confirm()
        nextQuestion()
        enter()
        go("C")
        confirm()
        nextQuestion()
    }

    /** Three lengths that nobody asks about. */
    private fun PlaceWalker.missesThreeTimes() {
        upToTheLength()
        enter()
        go("A")
        for (corner in listOf(Spot.SQUARE_LEFT, Spot.SQUARE_FRONT, Spot.SQUARE_RIGHT)) {
            assertFalse(offered(), "too early")
            finger(corner)
            finger(Spot.WINDOW)
            confirm()
            rest()
        }
        assertTrue(offered(), "three lengths and he is still alone")
    }

    private fun PlaceWalker.takesTheWrittenAnswer() {
        phone.tap("offer", OFFER)
        rest()
        phone.tap("written answer", WRITTEN)
        nextQuestion()
        assertTrue(phone.reads("And the crate is bigger than that"))
    }

    @Test
    fun whoNeverFindsTheLengthTakesAWrittenAnswer() =
        walk {
            missesThreeTimes()
            phone.tap("out", "Back")
            rest()
            assertTrue(offered(), "outside it lies open too")
            takesTheWrittenAnswer()
        }

    /** He looks at the written answers, goes back to his tape, and takes one after all. He never leaves the room for it. */
    @Test
    fun theRoomItselfHasTheWrittenAnswer() =
        walk {
            missesThreeTimes()
            assertTrue(phone.reads(MEASURED))
            phone.tap("offer", OFFER)
            rest()
            assertTrue(phone.reads(WRITTEN) && !phone.reads(MEASURED))
            phone.tap("way back", "Back")
            rest()
            assertTrue(phone.reads(MEASURED) && !phone.reads(WRITTEN), "the room is as he left it")
            takesTheWrittenAnswer()
        }

    private fun PlaceWalker.offered(): Boolean = phone.reads(OFFER)

    private companion object {
        const val OFFER = "Show options"
        const val WRITTEN = "The hatch, side to side"

        /** What the tape says, whatever it reads. */
        const val MEASURED = " cm, "
    }
}
