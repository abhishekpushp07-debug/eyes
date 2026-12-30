package studio.app.book3

import android.content.res.Configuration
import android.os.SystemClock
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.RootState
import studio.app.SlicePlayer
import studio.app.action
import studio.app.labels
import studio.app.tapAt
import studio.engine.session.SessionStatus
import studio.engine.sitting.SittingReader
import studio.script.model.ir.Presentation
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The practice hearing as a player meets it: from the shelf, through the real phone, by touch. */
@Suppress("MagicNumber") // Moments of one evening.
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = HearingApp::class, qualifiers = "w360dp-h640dp-xhdpi")
internal class P70WiringTest {
    @get:Rule val frames = ActivityFrames()

    private fun play(walk: SlicePlayer.() -> Unit) = inTheHearing(frames, walk)

    @Test
    fun theRoomStandsFromItsFirstWordToItsLast() =
        play {
            val reader = SittingReader(session)
            val asked = mutableListOf<String?>()
            while (state.status == SessionStatus.PLAYING && asked.size < WHOLE) {
                offers(AS_WRITTEN)?.let {
                    press(AS_WRITTEN, it)
                    settle(STILL)
                }
                if (reader.view(state) != null) {
                    asked += state.interaction?.prompt
                    // While somebody draws breath there is one word under his thumb, and no paper.
                    val breath = offers("Object") != null
                    val at = "${state.interaction?.prompt} ${state.director.mode}"
                    assertEquals(!breath, TABLE in seen(), "The room at $at: ${seen()}")
                    assertEquals(!breath, "Counter receipt" in seen(), "His papers from the first word: ${seen()}")
                    photo("room-${asked.size}")
                } else {
                    assertFalse(TABLE in seen())
                }
                answerWithWords(
                    state.interaction
                        ?.options
                        ?.lastOrNull { !it.tried }
                        ?.label,
                )
            }
            assertEquals<List<String?>>(QUESTIONS, asked)
        }

    @Test
    fun hePutsAPaperDownWhileHeIsAskedSomethingElse() =
        play {
            val reader = SittingReader(session)
            until("What do you ask her?")
            val asked = assertNotNull(state.interaction)
            assertEquals(Presentation.CARD, asked.present)
            assertTrue("Who else has a key to the shutter?" in seen())
            photo("asked")
            lay("Counter receipt")
            photo("answered")
            assertEquals("R-1", assertNotNull(reader.view(state)).exhibits.first().mark)
            assertEquals(asked.index, state.interaction?.index)
            assertTrue(
                "She almost laughs." in seen() && seen().any { "It runs fast. Everyone knows it runs fast." in it },
            )
            touch("Who else has a key to the shutter?")
            val record = assertNotNull(reader.view(state)).record.lines
            assertTrue(
                record.any { "Who else has a key to the shutter?" in it.text } &&
                    record.any { "It goes home on my belt." in it.text },
            )
        }

    /** With large letters the only answer that goes on lies under the edge. He pulls it up and touches it. */
    @Test
    @Config(qualifiers = "w360dp-h568dp-xhdpi")
    fun largeLettersDoNotHoldHimInTheRoom() = goesOnWith(1.5f)

    @Test
    @Config(qualifiers = "w360dp-h568dp-xhdpi")
    fun theLargestLettersDoNotHoldHimInTheRoom() = goesOnWith(2f)

    private fun goesOnWith(letters: Float) =
        play {
            until("What do you ask her?")
            val config = Configuration(activity.resources.configuration).apply { fontScale = letters }
            owner.configurationChange(config).visible()
            advanceUntil("back in the room") { host.state.value is RootState.InTitle && host.title.value != null }
            rest()
            advanceUntil("asked again") { "What do you ask her?" in seen() }
            settle(STILL)
            assertTrue(
                "What do you ask her?" in seen(),
                "${state.interaction?.prompt} ${state.director.mode} ${seen()}",
            )
            val page =
                nodes()
                    .filter { SemanticsProperties.VerticalScrollAxisRange in it.config }
                    .maxBy { it.boundsInWindow.bottom }
            assertEquals(true, page.config[SemanticsActions.ScrollBy].action?.invoke(0f, 5_000f))
            settle(STILL)
            photo("say-nothing-$letters")
            val last = nodes().single { "Say nothing" in it.labels() && it.action() != null }
            val least = 48 * last.layoutInfo.density.density
            assertTrue(last.boundsInWindow.height >= least, "${last.boundsInWindow}")
            assertTrue(TABLE in seen(), "${seen()}")
            activity.tapAt(last.boundsInWindow.center, "say nothing") { settle(1) }
            advanceUntil("it goes on") { state.interaction?.prompt != "What do you ask her?" }
        }

    /** Three times as long, and his word still counts a moment before the end. */
    @Test
    fun aWordInTheLastMomentStopsTheBreath() =
        breath("Three times as long") {
            val clock = assertNotNull(state.director.deadline)
            assertEquals(ALLOWED_MS * LONGER, clock.totalMs)
            val now = SystemClock.elapsedRealtime()
            settle(((assertNotNull(clock.untilMs) - now - LAST_MOMENT_MS) / FRAME_MS).toInt())
            press("object", assertNotNull(offers("Object"), "${seen()}"))
            advanceUntil("the word is taken") { state.committedInputs > 0 && "Objection" in done() }
        }

    @Test
    fun whoSaysNothingLetsItPass() =
        breath(AS_WRITTEN) {
            assertFalse("Let it pass" in seen())
            settle((ALLOWED_MS / FRAME_MS).toInt() + STILL)
            assertTrue("No objection" in done(), "${done()}")
        }

    @Test
    fun withoutAClockTheBreathWaitsForHim() =
        breath("Without a clock") {
            settle((ALLOWED_MS / FRAME_MS).toInt() * 2)
            assertTrue(done().isEmpty() && offers("Object") != null)
            press("let it pass", assertNotNull(offers("Let it pass"), "${seen()}"))
            advanceUntil("it passes") { "No objection" in done() }
        }

    /** Before his first clock the phone asks him how he wants to play. Then the witness draws breath. */
    private fun breath(
        way: String,
        act: SlicePlayer.() -> Unit,
    ) = play {
        until("She breathes in. Do you let her answer?")
        press(way, assertNotNull(offers(way), "${seen()}"))
        settle(STILL)
        act()
    }

    private companion object {
        val QUESTIONS =
            listOf(
                "She breathes in. Do you let her answer?",
                "What do you ask her?",
                "Anything else for this witness?",
                "What carries it?",
                "Which paper do you sign?",
            )
        const val ALLOWED_MS = 8_000L
        const val LONGER = 3
        const val LAST_MOMENT_MS = 300L
        const val FRAME_MS = 16L
    }
}
