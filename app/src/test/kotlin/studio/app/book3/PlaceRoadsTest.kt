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

    @Test
    fun whoNeverFindsTheLengthTakesAWrittenAnswer() =
        walk {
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
            phone.tap("out", "Back")
            rest()
            assertTrue(offered(), "three lengths and he is still alone")
            phone.tap("offer", OFFER)
            rest()
            phone.tap("written answer", "The hatch, side to side")
            nextQuestion()
            assertTrue(phone.reads("And the crate is bigger than that"))
        }

    private fun PlaceWalker.offered(): Boolean = phone.reads(OFFER)

    private companion object {
        const val OFFER = "Show options"
    }
}
