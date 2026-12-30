package studio.surfaces

import android.view.MotionEvent
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.LexKeys
import studio.script.model.Words
import studio.script.model.ir.Target
import studio.script.model.words.P54Words
import studio.surfaces.WallHands.Companion.FRAME
import studio.surfaces.WallHands.Companion.HIGH
import studio.surfaces.card.HeavyChoice
import studio.surfaces.wall.WallState
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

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

    /** What scrolls would be cut off here: a button that is half away is not as high as a finger. */
    @Test
    fun withTheLargestLettersAWholeHoleCanBeKeptAndGivenAndPutAwayInEveryLanguage() {
        for ((language, letters) in listOf("hi-Latn" to 2f, "hi" to 2f, "en" to 2f, "en" to TOO_LARGE)) {
            hands {
                val state = WallState(WallSample.wrong()).apply { set(clock.wall.feeds[3], 4 * MINUTE) }
                show(state, give = given::add, keep = given::add, language = language, letters = letters)
                state.mark(state.lanes.holes.single())
                val words = Words.of(language)
                val (keep, give) = listOf(words.text(P54Words.KEEP_HOLE, "count" to "3"), words.text(P54Words.GIVE))
                val places = listOf(keep, give).map { find(it).boundsInRoot }
                assertTrue(places.all { it.height >= 48 && it.bottom <= HIGH }, "$language, $letters: $places")
                assertFalse(places[0].overlaps(places[1]), "$places")
                val hole = words.text(P54Words.HOLE, "from" to "22:15", "to" to "22:18")
                assertTrue(nodes().any { it.said == hole && SemanticsActions.ScrollBy in it.config }, "it scrolls")
                tap(words.text(LexKeys.EVIDENCE_REMOVE))
                assertNull(state.marked)
                assertFalse(nodes().any { it.said == give }, "$language, $letters")
            }
        }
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
        const val MINUTE = 60_000L

        /** No phone has them. Only the words about the hole give way. */
        const val TOO_LARGE = 2.2f
    }
}
