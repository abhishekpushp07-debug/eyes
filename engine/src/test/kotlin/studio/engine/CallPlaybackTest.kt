package studio.engine

import studio.engine.CallStory.Companion.asha
import studio.engine.CallStory.Companion.atHome
import studio.engine.CallStory.Companion.ended
import studio.engine.CallStory.Companion.event
import studio.engine.CallStory.Companion.inChat
import studio.engine.CallStory.Companion.maa
import studio.engine.CallStory.Companion.onTheLine
import studio.engine.CallStory.Companion.option
import studio.engine.CallStory.Companion.ravi
import studio.engine.CallStory.Companion.says
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.NoticeKind
import studio.engine.director.Pace
import studio.engine.director.TimePolicy
import studio.engine.session.CallState
import studio.engine.vm.Input
import studio.engine.vm.WorldHash
import studio.engine.world.World
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Asha sits in her mother's chat when Ravi calls. */
internal class CallPlaybackTest {
    private val ringing = CallState.Ringing(ravi.id)
    private val pickedUp = CallState.Connected(ravi.id, NONE, null)
    private val before = listOf(inChat, event("incoming"), onTheLine)
    private val after = listOf(ended(), atHome, maa.says("Dinner?"))

    @Test
    fun aPhoneNobodyAnswersRingsOnAndTellsNothing() {
        CallLoop(CallStory(before + ravi.says("Come home") + after)).use { v ->
            v.untilRinging()
            v.now { hurry() }
            v.now { setPace(Pace.FAST) }
            v.pass(SIX_RINGS - CallLoop.TICK)
            assertNull(v.screen.nudge)
            v.pass(CallLoop.TICK)
            // From here on it rests in the status bar.
            assertEquals(CallLoop.line, v.screen.nudge?.context)
            v.pass(TEN_MINUTES)
            assertEquals(ringing to RING, v.call to v.screen.revealed)
            assertEquals(CallLoop.home, v.screen.focus)
            val notice = v.screen.notices.single()
            assertEquals(NoticeKind.CALL to "Ravi", notice.kind to notice.preview)
        }
    }

    @Test
    fun theFirstWordComesHalfASecondAfterTheAnswer() {
        CallLoop(CallStory(before + ravi.says(THIRTY_WORDS) + ravi.says("And") + asha.says("What?") + after)).use { v ->
            v.untilRinging()
            v.pass(TEN_MINUTES)
            v.answer()
            assertEquals(pickedUp, v.call)
            assertEquals(ANSWER, v.untilRow(FIRST_WORD))
            assertEquals(TWELVE_SECONDS, assertIs<CallState.Connected>(v.call).overMs)
            // The same voice goes on at once.
            assertEquals(TWELVE_SECONDS, v.untilRow(FIRST_WORD.inc()))
            assertTrue(v.seen.all { it.state.typing.isEmpty() })
        }
    }

    /** Nobody but the page under the call knows where he is, and that page has not moved. So he is there again. */
    @Test
    fun afterEveryCallHeIsWhereHeWas() {
        val words = listOf(onTheLine, ravi.says("Yes?"))
        for (call in listOf(
            listOf(event("dialing")) + words,
            listOf(event("incoming")) + words,
            listOf(event("incoming")),
        )) {
            CallLoop(CallStory(listOf(inChat) + call + after)).use { v ->
                // The number stands in his chat with Ravi: whoever calls from there is there.
                val place = if (event("dialing") in call) inChat.context else CallLoop.home
                v.now { focus(place) }
                v.until { this.call != CallState.Idle }
                v.answer()
                v.until { this.call is CallState.Ended }
                v.until { this.call == CallState.Idle }
                assertEquals<Any?>(place, v.screen.focus, "$call")
            }
        }
    }

    @Test
    fun aTapEndsTheWaitAndNeverTwoLines() {
        val words = listOf(ravi.says(THIRTY_WORDS), maaOnTheLine(), ravi.says(THIRTY_WORDS), ravi.says(THIRTY_WORDS))
        CallLoop(CallStory(before + words + after)).use { v ->
            v.untilRinging()
            v.answer()
            for (row in FIRST_WORD..<FIRST_WORD + words.size) {
                v.now { hurry() }
                assertEquals(row, v.screen.revealed)
                v.pass(ANSWER)
                assertEquals(row, v.screen.revealed)
            }
        }
    }

    @Test
    fun hisLineStandsReadyWhenSheHasSpokenAndNeedsOneTap() {
        val words = listOf(ravi.says("One two three"), asha.says("Four five"), ravi.says("Six"))
        CallLoop(CallStory(before + words + after)).use { v ->
            v.untilRinging()
            v.answer()
            v.untilRow(FIRST_WORD)
            assertEquals(THREE * WORD, v.until { ready != null })
            assertTrue(v.seen.all { it.state.composing == null })
            v.play(Input.Send)
            assertEquals(FIRST_WORD.inc(), v.screen.revealed)
            assertEquals(asha.id, assertIs<CallState.Connected>(v.call).speaking)
            // He has to say it before anybody can speak again.
            assertEquals(TWO * WORD + ANSWER, v.untilRow(FIRST_WORD.inc().inc()))
        }
    }

    @Test
    fun theClosedLineStaysAMomentAndTwoSecondsLaterTheChatGoesOn() {
        CallLoop(CallStory(before + ravi.says("One two") + after)).use { v ->
            v.untilRinging()
            v.answer()
            v.untilRow(FIRST_WORD)
            assertEquals(TWO * WORD, v.until { call is CallState.Ended })
            v.now { hurry() }
            assertEquals(CLOSED, v.until { call == CallState.Idle })
            assertEquals(CallLoop.home, v.screen.focus)
            assertEquals(TWO_SECONDS - CLOSED, v.until { typing.isNotEmpty() })
            v.until { mode == DirectorMode.ENDED }
        }
    }

    @Test
    fun aSpokenLineStaysAsLongAsHeHasAskedFor() {
        val words = listOf(ravi.says("One two"), ravi.says("Three"), asha.says("Four"), ravi.says("Five"))
        val story = CallStory(before + words + after)
        val worlds =
            TimePolicy.entries.map { policy ->
                CallLoop(story).use { v ->
                    v.now { setTimePolicy(policy) }
                    v.untilRinging()
                    v.answer()
                    // The breath before a word is the same for everybody.
                    assertEquals(ANSWER, v.untilRow(FIRST_WORD))
                    v.staysFor(TWO * WORD, policy) { revealed == FIRST_WORD.inc() }
                    v.staysFor(WORD, policy) { ready != null }
                    v.play(Input.Send)
                    v.staysFor(WORD, policy, ANSWER) { revealed == FIRST_WORD + THREE }
                    v.staysFor(WORD, policy) { call is CallState.Ended }
                    assertEquals(CLOSED, v.until { call == CallState.Idle })
                    WorldHash.of(v.finish())
                }
            }
        assertEquals(worlds.first(), worlds.distinct().single())
    }

    /** Three dots are a line like every other. They stay as long as a silence, or until he taps. */
    @Test
    fun aSilenceOnTheLineIsNotPassedOver() {
        val words = listOf(ravi.says("One two"), ravi.says("…"), ravi.says("Three"))
        for (policy in TimePolicy.entries) {
            CallLoop(CallStory(before + words + after)).use { v ->
                v.now { setTimePolicy(policy) }
                v.untilRinging()
                v.answer()
                v.untilRow(FIRST_WORD)
                v.staysFor(TWO * WORD, policy) { revealed == FIRST_WORD.inc() }
                v.staysFor(SILENCE, policy) { revealed == FIRST_WORD + TWO }
            }
        }
    }

    /** [ms] is the voice alone. What is added to it is a breath, and a tap takes both. */
    private fun CallLoop.staysFor(
        ms: Long,
        policy: TimePolicy,
        breath: Long = NONE,
        next: DirectorState.() -> Boolean,
    ) {
        val lasts = if (policy == TimePolicy.Extended) THREE * ms else ms
        assertEquals(lasts, assertIs<CallState.Connected>(call).overMs)
        if (policy != TimePolicy.Untimed) return assertEquals(lasts + breath, until(next))
        pass(TEN_MINUTES)
        assertFalse(screen.next())
        now { hurry() }
        assertTrue(screen.next())
    }

    @Test
    fun whoeverAsksForMoreTimeInTheMiddleOfALineHearsAllOfIt() {
        CallLoop(CallStory(before + ravi.says(THIRTY_WORDS) + ravi.says("And") + after)).use { v ->
            v.untilRinging()
            v.answer()
            v.untilRow(FIRST_WORD)
            v.pass(ANSWER)
            v.now { setTimePolicy(TimePolicy.Untimed) }
            v.now { setPace(Pace.FAST) }
            v.pass(TEN_MINUTES)
            v.now { setPace(Pace.NORMAL) }
            assertEquals(FIRST_WORD, v.screen.revealed)
            v.now { setTimePolicy(TimePolicy.Standard) }
            assertEquals(TWELVE_SECONDS, v.untilRow(FIRST_WORD.inc()))
        }
    }

    @Test
    fun whoeverLeavesTheCallMissesNothing() {
        CallLoop(CallStory(before + ravi.says("One") + ravi.says("Two") + after)).use { v ->
            v.untilRinging()
            v.answer()
            v.untilRow(FIRST_WORD)
            v.now { focus(CallLoop.chat) }
            v.pass(TEN_MINUTES)
            assertEquals(FIRST_WORD, v.screen.revealed)
            assertIs<CallState.Connected>(v.call)
            v.answer()
            v.untilRow(FIRST_WORD.inc())
        }
    }

    @Test
    fun aRestoredPhoneRingsAgainAndSaysHerLastLineAgain() {
        val story = CallStory(before + ravi.says(THIRTY_WORDS) + ravi.says("And") + after)
        val ring =
            CallLoop(story).use { v ->
                v.untilRinging()
                v.pass(TEN_MINUTES)
                v.loop.snapshot() to v.step
            }
        CallLoop(story, ring.first, ring.second).use { v ->
            assertEquals(ringing to DirectorMode.WAITING_FOCUS, v.call to v.screen.mode)
            assertEquals(
                "Ravi",
                v.screen.notices
                    .single()
                    .preview,
            )
            v.answer()
            v.untilRow(FIRST_WORD)
            v.pass(ANSWER)
            val half = v.loop.snapshot()
            CallLoop(story, half, v.step).use { again ->
                assertEquals(TWELVE_SECONDS, again.untilRow(FIRST_WORD.inc()))
            }
        }
    }

    @Test
    fun theWorldIsTheOneOfTheScriptAlone() {
        val options = listOf(option("Go", "GO", spoken = true), option("Stay", "STAY"))
        val words = listOf(asha.says("Hello?"), ravi.says("Go or stay?"), Op.Ask(NONE_YET), ravi.says("Good"))
        val story = CallStory(before + words + after, options)
        for (road in options.indices) {
            var alone = CheckedVm.run(story.pack, World.start(story.title, story.pack))
            for (input in listOf(Input.Send, Input.Choose(NONE_YET, road))) {
                alone = checkNotNull(CheckedVm.apply(story.pack, alone.world, input).getOrNull())
            }
            assertEquals(WorldHash.of(alone.world), CallLoop(story).use { WorldHash.of(it.finish(road)) })
        }
    }

    /** Somebody else in the room. A second voice on the line, half a second behind the first. */
    private fun maaOnTheLine(): Op = maa.says(THIRTY_WORDS)

    private companion object {
        const val NONE = 0L
        const val NONE_YET = 0
        const val RING = 1
        const val FIRST_WORD = 2
        const val TWO = 2
        const val THREE = 3
        const val WORD = 400L
        const val ANSWER = 500L
        const val SILENCE = 1_000L
        const val CLOSED = 1_800L
        const val TWO_SECONDS = 2_000L
        const val TWELVE_SECONDS = 12_000L
        const val SIX_RINGS = 18_000L
        const val TEN_MINUTES = 600_000L
        const val WORDS = 30
        val THIRTY_WORDS = List(WORDS) { "word" }.joinToString(" ")
    }
}
