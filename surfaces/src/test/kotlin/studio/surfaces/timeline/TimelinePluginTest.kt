package studio.surfaces.timeline

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.script.model.ir.Target
import studio.surfaces.search.SearchFeedback
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The tool in a running story, on a phone of 360 by 640 dp. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class TimelinePluginTest {
    private val story = LineStory().apply { with(LineStory) { keep(YARD, DARK, SEEN, BOOK, RANG) } }
    private val plugin = timelineSurface(story.session, story.pack)
    private val given = mutableListOf<Target>()
    private val misses = mutableListOf<SessionState>()
    private val feedback = SearchFeedback(story.session).choices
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
    fun theBracketAsksForTheClockHeForgotAndIsRightOnceItIsTurned() =
        tool {
            silence()
            press(SHOW)
            assertEquals(ONE to NONE, misses.size to given.size)
            assertTrue(says(ASKS) && !says(FAST))
            assertTrue(nodes(merged = true).any { ASKS in it.names && SemanticsProperties.LiveRegion in it.config })
            press(RIGHT)
            assertTrue(says(FAST) && !says(ASKS))
            press(SHOW)
            assertEquals(listOf<Target>(LineStory.right), given)
            assertEquals(ONE, misses.size)
        }

    @Test
    fun aPairAndTheRowsOfTheListHandInTheSame() =
        tool {
            threadAt("21:29")
            press(SHOW)
            press(RIGHT)
            press(LIST)
            press(BOTH)
            assertTrue(!says(SHOW))
            press(BOTH)
            press(SHOW)
            assertTrue(action(BOTH, SHOW)())
            press(BARE)
            press(SHOW)
            assertTrue(action(BARE, SHOW)())
            val (pair, right) = listOf<Target>(LineStory.pair, LineStory.right)
            assertEquals(listOf(pair, pair, pair, right, right), given)
            assertEquals(NONE, misses.size)
        }

    /** Decision 124. That it goes to no other question and to no other line is the business of [StoryGoesOnTest]. */
    @Test
    fun aPictureThatHasPassedTakesNothingOutOfHisHand() =
        tool {
            press(LIST)
            press(RIGHT)
            val old = action(BARE, SHOW)
            story.keep(LineStory.TOLD)
            assertTrue(old())
            assertEquals(ONE to NONE, given.size to misses.size)
            pass()
            assertTrue(action(BARE, SHOW)())
            assertEquals(listOf<Target>(LineStory.right, LineStory.right), given)
        }

    @Test
    fun theOptionsComeAfterThreeMisses() =
        tool {
            silence()
            repeat(MISSES) { count ->
                assertEquals(NONE, feedback.options(story.frame).size, "after $count")
                press(SHOW)
            }
            assertTrue(feedback.options(story.frame).isNotEmpty())
        }

    @Test
    fun withoutAQuestionHeLooksAndHandsInNothing() {
        val other = checkNotNull(story.frame.interaction).copy(prompt = "Something else")
        tool(SurfaceRequest(plugin.kind, other)) {
            silence()
            assertTrue(says("19 minutes") || says(LIST))
            assertTrue(!says(SHOW) && !says(QUESTION) && !says(other.prompt))
            press(LIST)
            press("Nothing from 21:10 to 21:29, 19 minutes")
            assertTrue(!says(SHOW))
        }
    }

    /** The board of what he has kept opens it so. The clock he turns there is turned when he is asked. */
    @Test
    fun withoutAQuestionAThingOpensItsPaperAndTheNightStaysHis() {
        val opened = mutableListOf<Target>()
        Glass().show({ if (open) plugin.Night { source, _ -> opened += source } }) {
            press(RIGHT)
            press(LIST)
            press(BOTH)
            assertTrue(!says("Open") && !says(SHOW))
            press(BOTH)
            press(CALL)
            press("Open")
            assertTrue(action(CALL, "Open")())
            assertEquals(
                List(ONE + ONE) {
                    story
                        .board()
                        .entries
                        .last()
                        .source
                },
                opened,
            )
            assertTrue(LineStory.RANG in opened.first().toString())
        }
        tool { assertTrue(says(BOTH)) }
    }

    @Test
    fun itOpensOnTheLatestNightAndLaterWhereHeWas() =
        tool {
            press(LIST)
            assertTrue(says(BOTH_PRINTED) && !says(OLD))
            press(RIGHT)
            press("28 Feb")
            assertTrue(says(OLD) && !says(BARE))
            open = false
            pass()
            assertTrue(!says(OLD))
            open = true
            pass()
            assertTrue(says(OLD))
            press("14 Mar")
            assertTrue(says(BARE))
        }

    @Test
    fun backPutsTheSlipAwayBeforeTheTool() =
        tool {
            threadAt("21:29")
            assertTrue(nodes().any { node -> node.names.any { LineStory.SEEN in it && "East gate" in it } })
            back()
            assertTrue(nodes().none { node -> node.names.any { LineStory.SEEN in it && "East gate" in it } })
            assertTrue(says(QUESTION))
        }

    @Test
    fun theTouchIsShownOnceAndHisFingerEndsIt() {
        tool(still = true) {
            assertTrue(says(COACH))
            story.settle()
            assertTrue(plugin.kind in story.frame.viewState.coached)
            silence()
            assertTrue(!says(COACH))
            open = false
            pass()
            open = true
            pass()
            assertTrue(!says(COACH))
        }
        tool(still = true, plugin = timelineSurface(story.session, story.pack)) { assertTrue(!says(COACH)) }
    }

    @Test
    fun aTitleThatShowsNoGestureShowsNone() =
        tool(still = true, plugin = timelineSurface(story.session, story.pack, coached = false)) {
            assertTrue(!says(COACH))
        }

    /** He had pressed, and the story could not hear him yet. Then he began anew, and the same question stands there again. */
    @Test
    fun anAnswerThatStillWaitsDoesNotGoIntoTheNextPlayback() =
        tool {
            press(RIGHT)
            silence()
            story.tell(Intent.Pause)
            press(SHOW)
            assertTrue(given.isEmpty())
            story.begin()
            pass()
            assertEquals(NONE, story.frame.interaction?.index)
            assertTrue(given.isEmpty() && misses.isEmpty() && "did not go in" !in told(), told())
        }

    private fun tool(
        request: SurfaceRequest = SurfaceRequest("timeline", checkNotNull(story.frame.interaction)),
        still: Boolean = false,
        plugin: SurfacePlugin = this.plugin,
        test: Glass.() -> Unit,
    ) {
        val miss = { frame: SessionState ->
            misses += frame
            feedback.missed(frame)
        }
        Glass(still).show({
            CompositionLocalProvider(LocalAnswerMiss provides miss) { if (open) plugin.Surface(request, host) }
        }, test)
    }

    /** Touches the bare thread between the two things that were said of her. */
    private fun Glass.silence() = threadAt("21:19")

    private fun Glass.threadAt(time: String) {
        story.settle()
        val spot = minas(time)
        press(spot.x, spot.y)
        pass()
    }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val MISSES = 3
        const val SHOW = "Show this"
        const val LIST = "List"
        const val QUESTION = "When did nobody see her?"
        const val FAST = "Gate book, 7 minutes fast"
        const val RIGHT = "Gate book, Set it right"
        const val ASKS = "Is the time of the Gate book right?"
        const val COACH = "Touch where the line is bare"
        const val CALL = "The desk phone rang at quarter past, 21:15, Chat with Kit"
        const val BARE = "Nothing from 21:10 to 21:22, 12 minutes"
        const val BOTH = "21:22: Yard, and East gate too"
        const val BOTH_PRINTED = "21:29: Yard, and East gate too"
        const val OLD = "Nothing from 21:00 to 21:40, 40 minutes"
    }
}
