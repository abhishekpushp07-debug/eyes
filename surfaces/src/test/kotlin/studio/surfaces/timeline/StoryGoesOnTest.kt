package studio.surfaces.timeline

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.script.model.ir.Target
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Decision 124: the story goes on under his hand, and what he holds or hands in outlives its next picture. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class StoryGoesOnTest {
    private val story = LineStory(questions = ONE + ONE).apply { keep(LineStory.SEEN, LineStory.BOOK) }
    private val plugin = timelineSurface(story.session, story.pack, coached = false)
    private val given = mutableListOf<Target>()
    private val misses = mutableListOf<SessionState>()
    private var open by mutableStateOf(true)
    private val host =
        object : SurfaceHost<Target> {
            override fun submit(target: Target) {
                given += target
            }

            override fun choose(optionIndex: Int) = Unit

            override fun dismiss() = Unit
        }

    @AfterTest
    fun close() = story.close()

    @Test
    fun whatHeShowsGoesInAlsoWhenTheStoryPublishesInThatMoment() =
        tool {
            press(RIGHT)
            bracket()
            val button = click(SHOW)
            story.publish()
            button()
            press(LIST)
            val row = action(BARE, SHOW)
            story.publish()
            assertTrue(row())
            assertEquals(listOf<Target>(LineStory.right, LineStory.right), given)
            assertTrue(misses.isEmpty() && refusals().isEmpty())
        }

    @Test
    fun aStoryInTheMiddleOfSomethingHearsHimAfterwards() =
        tool {
            press(RIGHT)
            bracket()
            story.tell(Intent.Pause)
            repeat(ONE + ONE) { click(SHOW)() }
            assertTrue(given.isEmpty())
            story.tell(Intent.Resume)
            pass()
            assertEquals(listOf<Target>(LineStory.right), given)
        }

    /** Both questions want the same silence. The first one is answered somewhere else while he still thinks. */
    @Test
    fun hisAnswerNeverGoesToTheNextQuestionAndHeIsTold() =
        tool {
            press(RIGHT)
            bracket()
            val late = click(SHOW)
            story.moveOn()
            late()
            pass()
            assertEquals(ONE, story.frame.interaction?.index)
            assertTrue(given.isEmpty() && misses.isEmpty())
            assertEquals(listOf(PASSED), refusals())
            press(LIST)
            assertTrue(refusals().isEmpty())
        }

    @Test
    fun anAnswerThatWentInIsNotRefusedAfterwards() =
        tool {
            press(RIGHT)
            bracket()
            val twice = click(SHOW)
            twice()
            story.moveOn()
            twice()
            pass()
            assertEquals(listOf<Target>(LineStory.right), given)
            assertTrue(refusals().isEmpty())
        }

    @Test
    fun whatStandsOnHisLineNoMoreIsRefusedAloud() =
        tool {
            press(RIGHT)
            press(LIST)
            val pair = action(BOTH, SHOW)
            story.drop(LineStory.BOOK)
            assertTrue(pair())
            pass()
            assertTrue(given.isEmpty() && misses.isEmpty())
            assertEquals(listOf(CHANGED), refusals())
            story.keep(LineStory.BOOK)
            pass()
            assertTrue(action(BOTH, SHOW)())
            pass()
            assertEquals(listOf<Target>(LineStory.pair), given)
            assertTrue(refusals().isEmpty())
        }

    /** The same question stands there again, and he has begun anew. */
    @Test
    fun anAnswerOfAnEarlierPlaybackGoesNowhere() =
        tool {
            press(RIGHT)
            bracket()
            val late = click(SHOW)
            story.begin()
            assertEquals(ZERO, story.frame.interaction?.index)
            late()
            pass()
            assertTrue(given.isEmpty() && misses.isEmpty() && refusals().isEmpty())
        }

    @Test
    fun whatHeHoldsStaysInHisHandWhenSomethingNewComesIn() =
        tool {
            press(RIGHT)
            bracket()
            story.keep(LineStory.RANG)
            pass()
            press(SHOW)
            press(LIST)
            assertEquals(listOf(BARE), chosen())
            press(BOTH)
            val row = heard(BOTH)
            story.keep(LineStory.TOLD)
            pass()
            assertEquals(PAIR, chosen())
            // The row is the same one for a reader who stands on it.
            assertEquals(row, heard(BOTH))
            open = false
            pass()
            open = true
            pass()
            assertEquals(PAIR, chosen())
            press(SHOW)
            assertEquals(listOf(LineStory.right, LineStory.pair), given)
        }

    @Test
    fun aPressIsNotTornBySomethingNew() =
        tool {
            press(RIGHT)
            bracket()
            under(place(SHOW).center) { it }
            assertEquals(listOf<Target>(LineStory.right), given)
            assertTrue(says(SHOW))
        }

    @Test
    fun aBracketUnderHisFingerIsNotTornBySomethingNew() =
        tool {
            under(minas("21:19")) { it + Offset(ONE.toFloat(), ONE.toFloat()) }
            assertTrue(says(SHOW))
        }

    @Test
    fun aClockUnderHisFingerIsNotTornBySomethingNew() =
        tool {
            val handle = place(FAST).center
            under(handle + Offset(PULL, NONE), from = handle) { it - Offset(PULL + PULL + PULL, NONE) }
            assertTrue(says("$FAST, now set right"))
        }

    /** Three rows of the desk, and then two more over them. */
    @Test
    @Config(qualifiers = "w360dp-h400dp-mdpi")
    fun theListStaysWhereHeReads() {
        story.drop(LineStory.BOOK)
        story.keep(LineStory.RANG)
        story.keepCall()
        story.keepRow()
        tool {
            press(LIST)
            val scroll = nodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.ScrollBy)?.action }
            assertTrue(scroll(NONE, FAR))
            pass()
            val there = place(CAR).top
            story.keep(LineStory.BOOK)
            pass()
            assertEquals(there, place(CAR).top)
            open = false
            pass()
            open = true
            pass()
            assertEquals(there, place(CAR).top)
        }
    }

    private fun tool(test: Glass.() -> Unit) {
        val request = SurfaceRequest(plugin.kind, checkNotNull(story.frame.interaction))
        val miss: (SessionState) -> Unit = { misses += it }
        Glass(still = true).show({
            CompositionLocalProvider(LocalAnswerMiss provides miss) { if (open) plugin.Surface(request, host) }
        }, test)
    }

    private fun Glass.bracket() {
        val spot = minas("21:19")
        press(spot.x, spot.y)
        pass()
    }

    /** A finger comes down, something he keeps falls into the night, and the finger goes on to [end] and is lifted. */
    private fun Glass.under(
        spot: Offset,
        from: Offset = spot,
        end: (Offset) -> Offset,
    ) {
        val down = SystemClock.uptimeMillis()
        at(MotionEvent.ACTION_DOWN, from.x, from.y, down)
        at(MotionEvent.ACTION_MOVE, spot.x, spot.y, down)
        story.keep(LineStory.TOLD)
        pass()
        assertTrue(!says(NEW))
        val last = end(spot)
        at(MotionEvent.ACTION_MOVE, last.x, last.y, down)
        at(MotionEvent.ACTION_UP, last.x, last.y, down)
        pass()
        assertTrue(says(NEW))
    }

    /** What his thumb would do now, to be done later. */
    private fun Glass.click(words: String): () -> Unit {
        val node = nodes(merged = true).first { it.isCalled(words) }
        val act = checkNotNull(node.config[SemanticsActions.OnClick].action)
        return { assertTrue(act()) }
    }

    private fun Glass.heard(row: String): Int = nodes(merged = true).first { it.isCalled(row) }.id

    private fun Glass.chosen(): List<String> =
        nodes(merged = true)
            .filter { it.config.getOrNull(SemanticsProperties.Selected) == true }
            .map { it.names.first() }

    /** What he hears of an answer that did not go in. */
    private fun Glass.refusals(): List<String> =
        nodes(merged = true)
            .filter { SemanticsProperties.LiveRegion in it.config }
            .flatMap { it.names }
            .filter { "did not go in" in it }

    private companion object {
        const val ZERO = 0
        const val ONE = 1
        const val NONE = 0f
        const val PULL = 40f
        const val FAR = 2_000f
        const val SHOW = "Show this"
        const val LIST = "List"
        const val NEW = "Kit"
        const val FAST = "Gate book, 7 minutes fast"
        const val RIGHT = "Gate book, Set it right"
        const val PASSED = "That question has passed. Your answer did not go in."
        const val CHANGED = "The line has changed. Your answer did not go in."
        const val BARE = "Nothing from 21:10 to 21:22, 12 minutes"
        const val BOTH = "21:22: Yard, and East gate too"
        const val CAR = "Car in, 21:32, Gate book"
        val PAIR =
            listOf(
                "I saw her at ten past nine, 21:10, Yard, Chat with Kit",
                "The book says half past nine, 21:29 on paper, Really 21:22, East gate, Chat with Kit",
                BOTH,
            )
    }
}
