package studio.surfaces.timeline

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.script.model.ir.Target
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfaceRequest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What he has laid out lies in the save of the title and is there again when the phone has built everything anew (decision 133). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class NightMemoryTest {
    private val story = LineStory().apply { with(LineStory) { keep(YARD, DARK, SEEN, BOOK, RANG) } }
    private var tool by mutableStateOf<TimelineSurface?>(null)
    private var asked by mutableStateOf(true)
    private val given = mutableListOf<Target>()
    private val host =
        object : SurfaceHost<Target> {
            override fun submit(target: Target) {
                given += target
            }

            override fun choose(optionIndex: Int) = Unit

            override fun dismiss() = Unit
        }

    private val pocket = Pocket()

    @AfterTest
    fun close() = story.close()

    @Test
    fun theClockTheBracketAndTheListLieThereAgain() =
        laid {
            press(RIGHT)
            bracket()
            rebuilt()
            assertTrue(says(FAST) && LONG in inked())
            press(SHOW)
            assertEquals(listOf<Target>(LineStory.right), given)
            press(LIST)
            rebuilt()
            assertTrue(says(BARE) && says(THREADS))
        }

    @Test
    fun aPairAndAnOlderNightLieThereAgain() =
        laid {
            val spot = minas("21:29")
            press(spot.x, spot.y)
            pass()
            assertTrue(says(SHOW))
            rebuilt()
            press(SHOW)
            assertTrue(LineStory.BOOK in given.single().toString())
            press(LIST)
            press(OLDER)
            rebuilt()
            assertTrue(says(OLD) && !says(BARE))
            press(LATER)
            assertTrue(says(PRINTED))
        }

    @Test
    fun heStandsAsCloseAsBefore() =
        laid {
            press(CLOSER)
            val near = times()
            rebuilt()
            assertEquals(near, times())
            press(FURTHER)
            assertTrue(near != times())
        }

    /**
     * The night glides on when his finger has left it. The phone goes into his pocket then and is ended there: nothing takes
     * the tool down before.
     */
    @Test
    fun whereTheNightCameToRestIsSavedWhenThePhoneIsPutAway() =
        laid(still = false) {
            press(CLOSER)
            story.settle()
            val lifted = story.frame.viewState.player.night
            pocket.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            story.settle()
            val rests = story.frame.viewState.player.night
            assertTrue(rests != null && rests != lifted, "$rests, and when his finger left it $lifted")
            rebuilt()
            assertEquals(rests, story.frame.viewState.player.night, "What a tool that is taken down leaves behind")
        }

    /** The board of his evidence and the question are one night, also when the tool was built anew between them. */
    @Test
    fun theQuestionFindsWhatHeLaidOutOnTheBoard() {
        asked = false
        laid {
            press(RIGHT)
            asked = true
            rebuilt()
            assertTrue(says(FAST))
            asked = false
            rebuilt()
            assertTrue(says(FAST))
        }
    }

    /** The line lies open while the phone goes into his pocket. His files are shut for that time, and the row was one of them. */
    @Test
    fun anHourInHisPocketTakesNothingOutOfHisHand() =
        laid {
            story.keepRow()
            pass()
            press(LIST)
            press(SEVENTEEN)
            for (intent in listOf(Intent.Pause, Intent.Resume)) {
                story.tell(intent)
                pass()
            }
            assertTrue(says(SEVENTEEN) && says(SHOW), told())
            rebuilt()
            assertTrue(says(SEVENTEEN) && says(SHOW))
        }

    /** What he let go of while the phone was away is not in his hand, and the rest does not move to its place. */
    @Test
    fun whatIsGoneIsNotInHisHand() =
        laid {
            press(RIGHT)
            bracket()
            away { story.drop(LineStory.SEEN) }
            assertTrue(says(FAST) && !says(SHOW))
            story.keep(LineStory.SEEN)
        }

    /** He had marked seventeen bare minutes. A call that he keeps later stands in the middle of them. */
    @Test
    fun whatFallsIntoHisSilenceIsToldToHim() {
        for (open in listOf(true, false)) {
            laid {
                story.keepRow()
                pass()
                press(LIST)
                press(SEVENTEEN)
                assertTrue(says(SHOW) && !says(FILLED))
                if (open) story.keepCall() else away(story::keepCall)
                pass()
                assertTrue(says(FILLED) && !says(SEVENTEEN), told())
                assertTrue(spoken().any { "21:26" in it } && nodes(merged = true).any(::isTold))
                press(BARE_BEFORE)
                assertTrue(!says(FILLED), "he has gone on")
            }
            story.begin()
            with(LineStory) { story.keep(RANG) }
        }
    }

    private fun isTold(node: SemanticsNode) = FILLED in node.names && SemanticsProperties.LiveRegion in node.config

    @Test
    fun aStoryBegunAgainHasAnEmptyHand() =
        laid {
            press(RIGHT)
            bracket()
            story.begin()
            with(LineStory) { story.keep(SEEN, BOOK) }
            pass()
            assertTrue(says(RIGHT) && !says(FAST) && !says(SHOW))
            rebuilt()
            assertTrue(says(RIGHT) && !says(FAST) && !says(SHOW))
        }

    private fun laid(
        still: Boolean = true,
        test: Glass.() -> Unit,
    ) {
        tool = timelineSurface(story.session, story.pack)
        Glass(still).show({
            val now = tool
            CompositionLocalProvider(LocalLifecycleOwner provides pocket) {
                key(now) {
                    val question =
                        story.session.state
                            .collectAsState()
                            .value.interaction
                    if (now != null && asked && question != null) {
                        now.Surface(SurfaceRequest(now.kind, question), host)
                    } else {
                        now?.Night { _, _ -> }
                    }
                }
            }
        }, test)
    }

    /** The settings, the library, another phone in his hand: the tool that comes back is a new one. */
    private fun Glass.rebuilt() = away {}

    private fun Glass.away(meanwhile: () -> Unit) {
        tool = null
        pass()
        story.settle()
        meanwhile()
        tool = timelineSurface(story.session, story.pack)
        pass()
    }

    private fun Glass.inked() = written().map { it.words }

    private fun Glass.times() = inked().filter(TIME::matches)

    private fun Glass.bracket() {
        val spot = minas("21:19")
        press(spot.x, spot.y)
        pass()
        assertTrue(says(SHOW))
    }

    /** The phone as Android sees it: in his hand, and then in his pocket. */
    private class Pocket : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
        override val lifecycle: Lifecycle get() = registry
    }

    private companion object {
        val TIME = Regex("\\d\\d:\\d\\d")
        const val SHOW = "Show this"
        const val LIST = "List"
        const val THREADS = "Line"
        const val CLOSER = "Closer"
        const val FURTHER = "Further"
        const val FAST = "Gate book, 7 minutes fast, now set right"
        const val RIGHT = "Gate book, Set it right"
        const val LONG = "12 minutes"
        const val BARE = "Nothing from 21:10 to 21:22, 12 minutes"
        const val PRINTED = "21:29: Yard, and East gate too"
        const val OLD = "Nothing from 21:00 to 21:40, 40 minutes"
        const val OLDER = "28 Feb"
        const val LATER = "14 Mar"
        const val SEVENTEEN = "Nothing from 21:15 to 21:32, 17 minutes"
        const val BARE_BEFORE = "Nothing from 21:15 to 21:26, 11 minutes"
        const val FILLED = "17 minutes were bare. Now something stands here."
    }
}
