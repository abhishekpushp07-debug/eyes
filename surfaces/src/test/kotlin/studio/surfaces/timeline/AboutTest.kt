package studio.surfaces.timeline

import androidx.compose.ui.text.TextLayoutResult
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Some people do not look at a clock when something happens. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class AboutTest {
    private val kit get() = minuteOf("21:00").minutes

    @Test
    fun paleInkReachesOverTheMinutesThatMayBeMeant() {
        val view = NightView(night("door 20:00", "kit 21:00 ~10", "row 21:40-22:20 ~5", "boat 23:00"))
        TouchedBoard(view).play {
            val bare = ink(minuteOf("20:30").minutes)
            for (minute in listOf(kit - WITHIN, kit + WITHIN, minuteOf("21:37").minutes, minuteOf("22:23").minutes)) {
                assertNotEquals(bare, ink(minute))
            }
            val far = listOf(kit - BEYOND, kit + BEYOND, minuteOf("21:33").minutes, minuteOf("22:28").minutes)
            for (minute in far) assertEquals(bare, ink(minute))
            assertNotEquals(ink(kit), ink(kit + WITHIN))
        }
    }

    /** The word where there is room for it, and else a sign. The minute never stands alone. */
    @Test
    fun theThreadSaysItAlsoInANarrowColumn() {
        val talk = NightSentences(Words.of("hi-Latn"))
        val lines = arrayOf("door 20:00", "kit 21:00 ~10", "row 21:40 /otto", "car 21:50 /phone")
        val wide = NightView(night("door 20:00", "kit 21:00 ~10", speech = talk))
        TouchedBoard(wide).play { assertEquals(talk.about("21:00"), told(words.about(kit))) }
        TouchedBoard(NightView(night(*lines, speech = talk))).play { assertEquals("~21:00", told(words.about(kit))) }
    }

    @Test
    fun theBracketDoesNotCountWhatNobodyKnows() =
        TouchedBoard(NightView(NightSamples.about)).play {
            assertEquals("about 50 minutes", told(words.length(FIFTY, sure = false)).replace('\n', ' '))
            assertEquals("50 minutes", told(words.length(FIFTY)).replace('\n', ' '))
        }

    @Test
    fun theListTheSlipAndThePileSayIt() {
        val view = NightView(NightSamples.about)
        Glass(still = true).show({ nightList(view) }) {
            press("Kit heard her, about 21:00, yard, Kit heard her")
            assertTrue(says("about 21:00 · yard"))
            assertTrue(says("Nothing from 20:30 to about 21:00, about 30 minutes"))
        }
        val things =
            view.plan.lanes
                .first()
                .things
        view.marks.touch(Touched.Empty)
        TouchedBoard(view).play {
            view.marks.touch(Touched.Knotted(things.take(FEW)))
            pass(SETTLES)
            assertTrue(place("about 21:00").height > NONE)
        }
    }

    private fun told(text: TextLayoutResult): String = text.layoutInput.text.text

    private companion object {
        const val NONE = 0f
        const val WITHIN = 8.0
        const val BEYOND = 13.0
        const val FIFTY = 50
        const val FEW = 2
        const val SETTLES = 400L
    }
}
