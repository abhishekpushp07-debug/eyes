package studio.surfaces

import android.view.MotionEvent
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.ir.Target
import studio.surfaces.WallHands.Companion.FRAME
import studio.surfaces.card.HeavyChoice
import studio.surfaces.wall.WallState
import kotlin.test.assertEquals

/** The button under the way he took, to the frame. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@Suppress("MagicNumber") // How often it was given.
internal class HeldAnswerTest {
    private val given = mutableListOf<Target>()
    private val state =
        WallState(WallSample.clock(cameras = 4)).apply {
            walk.leave(front.exits.single())
            walk.choose(walk.behind.first())
        }

    @Test
    fun aFrameTooEarlyGivesNothing() =
        hands {
            show(state, give = given::add)
            press(HeavyChoice.HOLD_MS - FRAME) {}
            assertEquals(emptyList(), given)
            find("Confirm")
        }

    @Test
    fun heldLongEnoughItIsGivenOnceAndNotAskedAbout() =
        hands {
            show(state, give = given::add)
            press(HeavyChoice.HOLD_MS) { assertEquals(1, given.size, "the finger is still down") }
            assertEquals(1, given.size)
            find(GIVE)
            press(HeavyChoice.HOLD_MS) {}
            assertEquals(2, given.size, "held once more, it is given once more")
        }

    /** The clock of a hold begins with the first frame that is drawn under the finger. */
    private fun WallHands.press(
        ms: Long,
        down: () -> Unit,
    ) {
        val at = find(GIVE).boundsInRoot.center
        touch(MotionEvent.ACTION_DOWN, at)
        pass(FRAME)
        pass(ms)
        down()
        touch(MotionEvent.ACTION_UP, at)
        pass(FRAME)
    }

    private companion object {
        const val GIVE = "This is my answer"
    }
}
