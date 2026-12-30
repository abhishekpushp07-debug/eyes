package studio.app.book3

import android.os.SystemClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.FrameApp
import studio.app.RootState
import studio.app.SlicePlayer
import studio.app.TestPacks
import studio.app.action
import studio.app.labels
import studio.engine.session.PackSource
import studio.engine.session.SessionStatus
import studio.engine.sitting.SittingReader
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.TitleId
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class HearingApp : FrameApp() {
    override fun source(): PackSource = TestPacks(listOf(TitleId("p70")))
}

/** The practice hearing as a player meets it: from the shelf, through the real phone, by touch. */
@Suppress("MagicNumber") // Moments of one evening.
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = HearingApp::class, qualifiers = "w360dp-h640dp-xhdpi")
internal class P70WiringTest {
    @get:Rule val frames = ActivityFrames()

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

    /** The room waits under its name while he goes through his phone, and what he takes there is in his hand when he is back. */
    @Test
    fun heFetchesALineFromHisPhoneAndComesBackWithIt() =
        fetches(Target.File(AssetId("register")), "4471 · in, shelf C") {
            for (step in listOf("Home", "Files", "Night register, page 40")) goTo(step)
            press(
                "a line",
                nodes().first { node ->
                    node.labels().any { SHELF in it && it != ROOM } &&
                        node.action() != null
                },
            )
            settle(STILL)
        }

    /** What he has kept is one tap nearer. */
    @Test
    fun heFetchesAPaperHeHasKept() =
        fetches(Target.Pin(PinId("P02")), "Night register") {
            for (step in listOf("Evidence items: 5", "Night register")) goTo(step)
        }

    private fun SlicePlayer.goTo(step: String) {
        tap(step, step)
        settle(STILL)
        photo("way-${step.substringBefore(':')}")
    }

    /** The [paper] lies among the exhibits, and what he meant in it stands on the record. */
    private fun fetches(
        paper: Target,
        words: String,
        way: SlicePlayer.() -> Unit,
    ) = play {
        until("What do you ask her?")
        press("all papers", nodes().first { TABLE in it.labels() && it.action() != null })
        settle(STILL)
        photo("away")
        assertTrue(ROOM in seen() && TABLE !in seen(), "${seen()}")
        way()
        tap("use it", "Use in argument")
        settle(STILL)
        photo("back")
        assertTrue("Lay it down" in seen(), "${seen()}")
        press("lay it down", nodes().single { "Lay it down" in it.labels() && it.action() != null })
        advanceUntil("the quiet is over") { SittingReader(session).view(state)?.exhibits?.isNotEmpty() == true }
        assertEquals(paper, assertNotNull(SittingReader(session).view(state)).exhibits.single().item)
        assertTrue(done().any { words in it }, "${done()}")
    }

    /** The bar brings him back with empty hands. */
    @Test
    fun heComesBackWithoutAnything() =
        play {
            until("What do you ask her?")
            press("all papers", nodes().first { TABLE in it.labels() && it.action() != null })
            press("back to the room", nodes().first { ROOM in it.labels() && it.action() != null })
            settle(STILL)
            assertTrue(TABLE in seen() && "Who else has a key to the shutter?" in seen())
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

    /** What the player has done, as the record has it. */
    private fun SlicePlayer.done() =
        SittingReader(session)
            .view(state)
            ?.record
            ?.lines
            .orEmpty()
            .filter { it.mark != null }
            .map { it.text }

    private fun play(walk: SlicePlayer.() -> Unit) =
        SlicePlayer(frames).use { player ->
            with(player) {
                advanceUntil("catalog") { host.startup.value != null }
                tap("shelf", "The Last Word")
                tap("play", "Play")
                advanceUntil("player") { host.state.value is RootState.InTitle && host.title.value != null }
                rest()
                walk()
            }
        }

    private fun SlicePlayer.offers(words: String) =
        nodes().firstOrNull { node -> node.labels().any { words in it } && node.action() != null }

    private fun SlicePlayer.seen(): Set<String> = nodes().flatMapTo(mutableSetOf()) { it.labels() }

    private fun SlicePlayer.rest() {
        reachDecision()
        settle(STILL)
    }

    /** What the engine is told is what the finger does: the words are pressed where they stand. */
    private fun SlicePlayer.touch(words: String) {
        val before = state.committedInputs
        press(words, nodes().first { node -> node.labels().any { words in it } && node.action() != null })
        advanceUntil(words) { state.committedInputs > before }
        rest()
    }

    private fun SlicePlayer.answerWithWords(option: String?) {
        offers(AS_WRITTEN)?.let { press(AS_WRITTEN, it) }
        if (option != null && option in seen()) return touch(option)
        val now = state
        val index =
            now.interaction
                ?.options
                ?.lastOrNull { !it.tried }
                ?.index
        val input = if (index == null) Input.Send else Input.Choose(assertNotNull(now.interaction).index, index)
        session.playFrom(now, input) { _, _ -> }
        settle(STILL)
        rest()
    }

    private fun SlicePlayer.until(prompt: String) {
        repeat(WHOLE) {
            if (state.interaction?.prompt == prompt) return
            answerWithWords(
                state.interaction
                    ?.options
                    ?.first()
                    ?.label,
            )
        }
        error("Never asked: $prompt")
    }

    private fun SlicePlayer.lay(paper: String) {
        val before = state.committedInputs
        press(
            "the paper on the table",
            nodes().last { node ->
                node.labels().any { paper in it } &&
                    node.action() != null
            },
        )
        photo("in-hand")
        press("lay it down", nodes().single { "Lay it down" in it.labels() && it.action() != null })
        advanceUntil("the quiet is over") { state.committedInputs > before }
        rest()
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
        const val TABLE = "All papers"
        const val ROOM = "Parcel 4471, the depot against T. Rusk"
        const val SHELF = "4471"
        const val WHOLE = 40
        const val STILL = 60
        const val AS_WRITTEN = "As in the story"
        const val ALLOWED_MS = 8_000L
        const val LONGER = 3
        const val LAST_MOMENT_MS = 300L
        const val FRAME_MS = 16L
    }
}
