@file:Suppress("MagicNumber") // Numbers of lines, counted by hand.

package studio.surfaces

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import studio.engine.director.DirectorState
import studio.engine.director.TimePolicy
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.Sitting
import studio.surfaces.hearing.BreathTime
import studio.surfaces.hearing.HearingPlugin
import studio.surfaces.hearing.breathOf
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The objection as the player meets it, in the real session. He has all the time where no clock is named. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ObjectionMountedTest {
    @Test
    fun oneTouchStopsTheAnswer() =
        room {
            pick(OBJECT)
            assertEquals(listOf(WORD), chosen)
            assertEquals(listOf("Theo: $ASKS", "Ada: Objection", "Kit: Ask her."), hearing.said())
            assertEquals(emptyList(), offers(), "It is over")
            assertStillInTheRoom()
        }

    @Test
    fun whoeverLetsItPassHearsTheAnswer() =
        room {
            pick(PASS)
            assertEquals(listOf(SILENCE), chosen)
            assertEquals(listOf("Theo: $ASKS", "Ada: ${hearing.passed}", "Nell: It was him."), hearing.said())
            assertEquals(emptyList(), offers(), "It is over")
            assertStillInTheRoom()
        }

    /** The writer's words say why he should object. Nobody may read them there, with his eyes or with his ears. */
    @Test
    fun theGroundIsNotGivenAway() =
        room {
            assertEquals(listOf(PASS, OBJECT), offers())
            val read = screen.readAloud()
            assertTrue(read.containsAll(listOf(OBJECT, PASS, "Line 2: the answer is about to come.")), "$read")
            val all = read + screen.nodes().flatMap { listOf(it.label, it.description) }
            assertTrue(all.none { "never said" in it || "Let her" in it || PROMPT in it }, "$all")
        }

    /** The phone did not take his word, whatever the reason. He must not sit before a dead button. */
    @Test
    fun aWordThatWasNotTakenCanBeSaidAgain() =
        room(deaf = 1) {
            pick(OBJECT)
            assertEquals(listOf(PASS, OBJECT), offers(), "The question is still open")
            val again =
                screen
                    .nodes()
                    .first { it.label == OBJECT }
                    .config[SemanticsActions.OnClick]
                    .action
            assertEquals(false, again?.invoke(), "Twice in one moment is once")
            assertEquals(listOf(WORD), chosen)
            screen.advance(A_WHILE)
            pick(OBJECT)
            assertEquals(listOf(WORD, WORD), chosen)
            assertEquals("Ada: Objection", hearing.said()[1])
        }

    /** One button cannot say which of two objections he means, and without an end nobody would ever get to speak. */
    @Test
    fun whatIsNoSingleWordIsAskedInWords() {
        val two = listOf(OptionDef("Object. He leads her"), OptionDef("Object. She was not there"), PASSES)
        val questions =
            listOf(
                objection(two, silence = two.lastIndex),
                objection(silence = null),
                objection(listOf(STOPS), silence = null),
            )
        for (question in questions) {
            room(question) { assertEquals(listOf(PROMPT), screen.nodes().map { it.label }.filter(String::isNotEmpty)) }
        }
    }

    /** His word would answer whatever is asked at that moment. */
    @Test
    fun whatIsAskedWithAnotherToolIsNotStoppedWithAWord() {
        val def = InteractionDef(Presentation.TOOL, "exhibit", Resolution.COMMIT, PROMPT, null, listOf(STOPS, PASSES))
        room(HearingQuestion(def, Sitting.MoveKind.OBJECTION, objection().note)) { assertEquals(emptyList(), offers()) }
    }

    /** His word counts until the very end, and three times the time is there to be used. */
    @Test
    fun aWordInTheLastMomentCounts() =
        onTheClock {
            pass(left - FRAME)
            assertEquals(listOf(OBJECT), offers())
            pick(OBJECT)
            assertEquals(listOf(WORD), chosen)
            pass(A_WHILE)
            assertEquals(listOf("Theo: $ASKS", "Ada: Objection", "Kit: Ask her."), hearing.said())
            assertStillInTheRoom()
        }

    /** The witness does not wait for him. */
    @Test
    fun atTheEndTheAnswerIsOnTheRecord() =
        onTheClock {
            pass(left - FRAME)
            assertEquals(listOf("Theo: $ASKS"), hearing.said())
            pass(A_WHILE)
            assertEquals(listOf("Theo: $ASKS", "Ada: ${hearing.passed}", "Nell: It was him."), hearing.said())
            assertEquals(emptyList(), offers())
            assertEquals(emptyList(), chosen, "The story has gone on by itself")
            assertStillInTheRoom()
        }

    @Test
    fun hisTimeIsWhatTheDirectorSays() {
        val still = TimePolicy.Deadline(FIRST, totalMs = WHOLE, remainingMs = LEFT, closesAt = null)
        val clock = DirectorState(deadline = still.copy(untilMs = END))
        assertEquals(BreathTime(WHOLE, LEFT, untilMs = END), clock.breathOf(FIRST))
        val away = clock.copy(deadline = still)
        assertEquals(BreathTime(WHOLE, LEFT), away.breathOf(FIRST), "It stands still while the phone is put away")
        val waits = listOf(clock.copy(timePolicy = TimePolicy.Untimed), clock.copy(deadline = null))
        assertEquals(listOf(true, true), waits.map { it.breathOf(FIRST).untimed })
        assertEquals(true, clock.breathOf(FIRST + 1).untimed, "That is the time of another question")
    }

    private class Room(
        val hearing: HearingSession,
        private val deaf: Int,
        private val timed: Boolean,
    ) : SurfaceHost<Target> {
        lateinit var screen: SpokenScreen
        val chosen = mutableListOf<Int>()

        val left get() =
            checkNotNull(
                hearing.state.director.deadline
                    ?.untilMs,
            ) - hearing.nowMs

        /** The story keeps the time of the phone, which goes on a little with every picture. */
        fun pass(ms: Long) {
            val end = hearing.nowMs + ms
            while (hearing.nowMs < end) {
                screen.advance(minOf(FRAME, end - hearing.nowMs))
                hearing.advance((SystemClock.elapsedRealtime() - hearing.nowMs).coerceAtLeast(0))
            }
        }

        fun offers() = seen().filter { it.clickable && it.label in listOf(OBJECT, PASS) }.map { it.label }

        /** The page is not taken away from him for the moment in which the room answers. */
        fun assertStillInTheRoom() {
            val seen = seen()
            assertTrue(seen.any { ASKS in it.description } && seen.none { PROMPT in it.label })
        }

        /** Looking takes no time where a clock runs. */
        private fun seen() = if (timed) screen.initialNodes() else screen.nodes()

        fun pick(word: String) {
            if (!timed) screen.advance(A_WHILE)
            val button = seen().single { it.clickable && it.label == word }
            assertEquals(
                true,
                button.config[SemanticsActions.OnClick].action?.invoke(),
                "'$word' did not take his touch",
            )
        }

        override fun choose(optionIndex: Int) {
            chosen += optionIndex
            if (chosen.size > deaf) hearing.choose(optionIndex)
        }

        override fun submit(target: Target) = error("Nothing is laid down here")

        override fun dismiss() = error("Nobody left")
    }

    private fun room(
        question: HearingQuestion = objection(),
        deaf: Int = 0,
        policy: TimePolicy = TimePolicy.Untimed,
        play: Room.() -> Unit,
    ) = HearingSession(
        listOf(spoken("Theo: \"$ASKS\"", "10:04")),
        listOf(question, HearingQuestion(plainQuestion())),
        policy = policy,
        startMs = SystemClock.elapsedRealtime(),
    ).use { hearing ->
        ShadowSystemClock.advanceBy(Duration.ofMillis(hearing.nowMs - SystemClock.elapsedRealtime()))
        val room = Room(hearing, deaf, timed = policy != TimePolicy.Untimed)
        val plugin = HearingPlugin(hearing.session, hearing.cast, emptyList(), InWords)
        val request = SurfaceRequest("objection", checkNotNull(hearing.state.interaction))
        spokenScreen({ hearingDesk { plugin.Surface(request, room) } }) {
            room.screen = this
            val _ = if (policy == TimePolicy.Untimed) nodes() else initialNodes()
            room.play()
        }
    }

    private fun onTheClock(play: Room.() -> Unit) {
        for ((policy, whole) in listOf(TimePolicy.Standard to WHOLE, TimePolicy.Extended to WHOLE * 3)) {
            room(policy = policy) {
                assertEquals(
                    whole,
                    hearing.state.director.deadline
                        ?.totalMs,
                )
                play()
            }
        }
    }

    private object InWords : SurfacePlugin {
        override val kind = "card"

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = Text(request.interaction.prompt)
    }

    private companion object {
        const val FIRST = 0
        const val WORD = 0
        const val SILENCE = 1
        const val FRAME = 16L
        const val A_WHILE = 1_200L
        const val WHOLE = 8_000L
        const val LEFT = 3_000L
        const val END = 90_000L
        const val DEADLINE = 8
        const val ASKS = "So it was the driver you saw at the gate?"
        const val PROMPT = "She breathes in. Do you let her answer?"
        val OBJECT = words("hearing.breath.object")
        val PASS = words("hearing.breath.pass")
        val PASSES = OptionDef("Let her answer", outcome = listOf(spoken("Nell: \"It was him.\"", "10:05")))
        val STOPS = OptionDef("Object. She never said that", outcome = listOf(spoken("Kit: \"Ask her.\"", "10:05")))

        fun HearingSession.said() =
            view.record.lines
                .take(
                    LINES,
                ).map { line -> "${line.by?.let { who -> cast.contacts.first { it.id == who }.name }}: ${line.text}" }

        const val LINES = 3

        fun objection(
            options: List<OptionDef> = listOf(STOPS, PASSES),
            silence: Int? = SILENCE,
        ): HearingQuestion {
            val note: JsonObject =
                buildJsonObject {
                    put("deadline", DEADLINE)
                    if (silence != null) put("onTimeout", silence)
                }
            val def = InteractionDef(Presentation.TOOL, "objection", Resolution.COMMIT, PROMPT, null, options)
            return HearingQuestion(def, Sitting.MoveKind.OBJECTION, note)
        }
    }
}
