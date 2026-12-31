package studio.surfaces.timeline

import android.os.SystemClock
import android.view.MotionEvent
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.script.model.words.P67Words
import studio.ui.testkit.audit.readAloud
import kotlin.math.abs
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What the thumb finds at the foot of the tool. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class NightToolTest {
    private val story = LineStory()
    private val given = mutableListOf<Handed>()
    private val book =
        with(LineStory) {
            story.keep(SEEN, BOOK, RANG, TOLD)
            NightBook(story.frame.playback).also { it.lay(story.board(), Words.of("en")) }
        }
    private val view = checkNotNull(book.view)
    private val axis get() = checkNotNull(view.axis)

    @AfterTest
    fun close() = story.close()

    @Test
    fun theArrowsGoAStepAroundWhatHeHoldsAndStopAtTheEnds() =
        tool {
            assertTrue(isOff("Further") && !isOff("Closer"))
            view.marks.touch(view.plan.rows().first { it is NightRow.Bare })
            val at = checkNotNull(view.marks.silence).at
            val (scale, y) = axis.scale to axis.y(at)
            press("Closer")
            assertTrue(axis.scale > scale && abs(axis.y(at) - y) < ONE, "$y ${axis.y(at)}")
            assertTrue(!isOff("Further"))
            repeat(MANY) { press("Closer") }
            assertTrue(isOff("Closer"))
            repeat(MANY) { press("Further") }
            assertTrue(isOff("Further") && axis.isWhole)
        }

    @Test
    fun whileAClockTurnsNothingCanBeShown() =
        tool {
            assertTrue(!says("Show this"))
            view.marks.touch(view.plan.rows().first { it is NightRow.Bare })
            pass()
            assertTrue(says("Show this") && !isOff("Show this"))
            view.take(view.night.dials.single())
            pass()
            assertTrue(isOff("Show this"))
            press("Show this")
            assertTrue(given.isEmpty())
        }

    /** Decision 85: what lies wholly under something that can be pressed is not read, and the tree does not tell. */
    @Test
    fun everythingInTheTreeIsReadAloud() =
        tool {
            repeat(ONE + ONE) {
                val tree =
                    nodes(merged = true)
                        .map {
                            (
                                it.config.getOrNull(
                                    SemanticsProperties.ContentDescription,
                                ) ?: it.names
                            ).joinToString()
                        }.filter(String::isNotEmpty)
                assertEquals(tree.sorted(), screen.readAloud().sorted())
                assertTrue("When" in tree)
                press(if (says("List")) "List" else "Line")
            }
        }

    /** Who does not see the clock hears what a touch on it does: it shows where somebody told him. */
    @Test
    fun aClockSaysThatItLeadsToWhereHeWasTold() =
        tool {
            val clock = nodes(merged = true).first { it.isCalled("Gate book, 7 minutes fast") }
            assertEquals(Words.of("en").text(P67Words.CLOCK_TOLD), clock.config[SemanticsActions.OnClick].label)
        }

    /** The phone takes the tool away from under his finger. What is new must not wait for a finger that is gone. */
    @Test
    fun aFingerThatWasTakenAwayHoldsNothing() {
        var open by mutableStateOf(true)
        Glass(still = true).show({ if (open) nightTool(book, question = null, NightDeeds()) }) {
            at(MotionEvent.ACTION_DOWN, screen.width / HALF, screen.height / HALF, SystemClock.uptimeMillis())
            assertTrue(book.touched)
            open = false
            pass()
            assertTrue(!book.touched)
        }
    }

    @Test
    fun oneThingOrTheSameTwiceIsNoAnswer() {
        val things = view.plan.lanes.flatMap { it.things }
        assertEquals(null, things.take(ONE).handed())
        assertEquals(null, listOf(things.first(), things.first()).handed())
        assertEquals(null, things.take(ONE + ONE + ONE).handed())
        assertEquals(LineStory.pair, things.filter { it.fact.lane.value == "mina" }.handed()?.target)
    }

    @Test
    fun whoFindsTheScreenByTouchGetsTheListUntilHeChooses() {
        val manager = RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java)
        shadowOf(manager).setTouchExplorationEnabled(true)
        tool {
            assertTrue(says("Line") && !says("List"))
            press("Line")
            assertTrue(says("List") && book.asList == false)
        }
    }

    @Test
    fun aPileSaysHowManyThingsItHas() =
        Glass(still = true).show({ nightBoard(NightView(NightSamples.papers).also(::pile)) }) {
            assertTrue(nodes().any { it.config.getOrNull(SemanticsProperties.PaneTitle) == "2 things here" })
        }

    private fun pile(view: NightView) {
        view.marks.touch(
            Touched.Knotted(
                view.plan.lanes
                    .flatMap { it.things }
                    .take(ONE + ONE),
            ),
        )
    }

    private fun tool(test: Glass.() -> Unit) =
        Glass(still = true).show({ nightTool(book, NightQuestion("When"), NightDeeds(give = { given += it })) }, test)

    private fun Glass.isOff(words: String): Boolean =
        nodes(merged = true).any { words in it.names && SemanticsProperties.Disabled in it.config }

    private companion object {
        const val ONE = 1
        const val MANY = 12
        const val HALF = 2f
    }
}
