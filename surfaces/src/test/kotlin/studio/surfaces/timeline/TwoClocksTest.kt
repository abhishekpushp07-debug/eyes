package studio.surfaces.timeline

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A register that runs ahead and a book that runs behind, both in a hurry. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class TwoClocksTest {
    private fun night() =
        NightView(
            night(
                "tea 20:50 /mina",
                "row 21:02 %register /mina",
                "walk 21:40 %book /mina",
                "last 22:30 /mina",
                "cab 21:33 %book /otto",
                "bed 23:58 %book /otto",
                dials = listOf("register -7", "book 10"),
            ),
        )

    /** The second clock is pressed long before the first one lies still. */
    @Test
    fun aClockThatIsPressedMeanwhileDoesNotTakeTheOtherBack() {
        val view = night()
        TouchedBoard(view).play {
            press(MINUS, UPPER)
            assertEquals("register", view.turns.turning?.dial)
            press(PLUS, LOWER)
            assertEquals("book", view.turns.turning?.dial)
            pass(SETTLES)
            assertEquals("20:50 20:55 21:50 22:30 21:43 00:08", view.times())
            press(PLUS, UPPER)
            pass(SETTLES)
            assertEquals("20:50 21:02 21:50 22:30 21:43 00:08", view.times())
        }
    }

    /** However soon the tool closes, the clock stands where he has put it. */
    @Test
    fun theToolMayCloseAtAnyMomentOfTheWay() {
        for (frames in FEW..MANY step FEW) {
            val view = night()
            TouchedBoard(view).play {
                press(PLUS, LOWER)
                repeat(frames) { frame() }
                open = false
                pass(SETTLES)
                assertNull(view.turns.turning)
                assertEquals(setOf("book"), view.plan.turned, "$frames frames")
            }
        }
    }

    /** One end of the bracket hangs on the register and the other one on the book. */
    @Test
    fun aBracketBetweenTwoClocksGoesWithBoth() {
        for (still in listOf(false, true)) {
            val view = night()
            TouchedBoard(view, still).play {
                val lane = view.plan.lanes.first()
                val quiet = lane.silences.single { it.after.note.dial == "register" }
                view.marks.open(SilenceMark(lane.lane.id, quiet, quiet.after.to + FEW))
                val ways = listOf(MINUS to UPPER, PLUS to LOWER, PLUS to UPPER, MINUS to LOWER)
                val said =
                    ways.joinToString(" ") { (x, y) ->
                        press(x, y)
                        pass(SETTLES)
                        val mark = assertNotNull(view.marks.silence)
                        assertEquals(mark.gap.minutes, mark.minutes)
                        "${mark.minutes}"
                    }
                assertEquals("45 55 48 38", said)
            }
        }
    }

    /** However long he rests on a clock, it only shows where it says so. */
    @Test
    fun aRestingFingerTurnsNothing() {
        val view = night()
        TouchedBoard(view).play {
            val down = SystemClock.uptimeMillis()
            at(MotionEvent.ACTION_DOWN, MIDDLE, UPPER, down)
            pass(A_WHILE)
            at(MotionEvent.ACTION_UP, MIDDLE, UPPER, down)
            pass(SETTLES)
            assertTrue(view.plan.turned.isEmpty())
            val told = assertNotNull(view.marks.holding.dial)
            assertEquals("register", told.id)
        }
    }

    @Test
    fun whoDoesNotSeeTheClockTurnsItToo() {
        val view = night()
        Glass().show({ nightBoard(view, Modifier.fillMaxSize()) }) {
            for ((does, turned) in listOf("Set it right" to setOf("register"), "Put it back" to emptySet())) {
                assertTrue(action(if (turned.isEmpty()) "$FAST, now set right" else FAST, does)())
                pass()
                assertEquals(turned, view.plan.turned)
            }
        }
    }

    private fun NightView.times() =
        plan.things.joinToString(" ") {
            it.fact.at.clock
                .format()
        }

    private companion object {
        const val UPPER = 24f
        const val LOWER = 72f
        const val MIDDLE = 200f
        const val MINUS = 24f
        const val PLUS = 336f
        const val FEW = 4
        const val MANY = 24
        const val A_WHILE = 900L
        const val SETTLES = 400L
        const val FAST = "Gate register, 7 minutes fast"
    }
}
