package studio.engine

import studio.engine.CallStory.Companion.asha
import studio.engine.CallStory.Companion.atHome
import studio.engine.CallStory.Companion.ended
import studio.engine.CallStory.Companion.event
import studio.engine.CallStory.Companion.inChat
import studio.engine.CallStory.Companion.onTheLine
import studio.engine.CallStory.Companion.ravi
import studio.engine.CallStory.Companion.says
import studio.engine.ClockStory.ask
import studio.engine.ClockStory.chat
import studio.engine.ClockStory.line
import studio.engine.ClockStory.seconds
import studio.engine.ClockStory.session
import studio.engine.ClockStory.stretch
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.director.RevealLoop
import studio.engine.director.TimePolicy
import studio.engine.session.CallState
import studio.engine.session.Intent
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Somebody really calls him in the middle of the story. That is his life, and it costs him nothing in here. */
@Suppress("MagicNumber") // Milliseconds in pairs: what was gone, and what he finds.
internal class RealCallTest {
    private val question = ClockStory.pack(listOf(Op.Enter(chat), line("Tell me."), ask), seconds(FUSE_S))

    @Test
    fun aQuestionHasAtLeastFiveSecondsForHimWhenHeIsBack() {
        // How much was gone, and what he finds.
        val finds = mapOf(1_000L to 7_000L, 3_000L to 5_000L, 3_001L to 5_000L, 7_999L to 5_000L)
        for ((gone, left) in finds) {
            session(question).use { v ->
                v.open()
                v.advance(gone)
                v.away(Intent.Return)
                assertEquals(left, assertNotNull(v.screen.deadline).remainingMs, "$gone gone")
                v.advance(left - TICK)
                assertEquals(emptyList(), v.inputs)
                v.advance(TICK)
                assertEquals(1, v.inputs.size)
            }
        }
    }

    /** Whoever only puts the phone away finds what he left. Five seconds of a question of four seconds are four. */
    @Test
    fun nobodyGetsMoreThanHeHadOrForNothing() {
        session(question).use { v ->
            v.open()
            v.advance(LATE)
            v.away(Intent.Resume)
            assertEquals(FUSE - LATE, assertNotNull(v.screen.deadline).remainingMs)
        }
        val short = ClockStory.pack(listOf(Op.Enter(chat), line("Tell me."), ask), seconds(SHORT_S))
        session(short).use { v ->
            v.open()
            v.advance(SHORT - TICK)
            v.away(Intent.Return)
            assertEquals(SHORT, assertNotNull(v.screen.deadline).remainingMs)
        }
    }

    /** Three times as long is for reading and thinking. Five seconds to look are five seconds for everybody. */
    @Test
    fun fiveSecondsAreFiveSecondsUnderEveryPolicy() {
        session(question).use { v ->
            v.director.setTimePolicy(TimePolicy.Extended)
            v.open()
            v.advance(FUSE * THREE_TIMES - TICK)
            v.away(Intent.Return)
            assertEquals(BACK, assertNotNull(v.screen.deadline).remainingMs)
        }
        session(question).use { v ->
            v.director.setTimePolicy(TimePolicy.Untimed)
            v.open()
            v.away(Intent.Return)
            v.advance(FUSE * THREE_TIMES)
            assertEquals(emptyList(), v.inputs)
        }
    }

    /** The app was ended meanwhile. He is back before it knows how much time he wants, and no clock runs until it does. */
    @Test
    fun fiveSecondsAreThereAlsoBeforeThePhoneKnowsHisSetting() {
        for (wanted in listOf(TimePolicy.Standard, TimePolicy.Extended)) {
            session(question).use { v ->
                v.open()
                v.advance(FUSE - TICK)
                v.director.setTimePolicy(TimePolicy.Untimed)
                v.away(Intent.Return)
                v.director.setTimePolicy(wanted)
                v.advance(NOTHING)
                assertEquals(BACK * wanted.allowance, assertNotNull(v.screen.deadline).remainingMs, "$wanted")
            }
        }
    }

    /** The evening may not end over a question that he has just got back. */
    @Test
    fun theEveningWaitsForHimToo() {
        val evening = ClockStory.evening(listOf(line("Now?", "21:09"), ask), stretch("21:10", CAP), seconds(FUSE_S))
        ClockedLoop(evening).asked().use { v ->
            v.rest(assertNotNull(v.screen.deadline).remainingMs - LAST)
            v.now { pause() }
            v.rest(AWAY)
            v.now { returned() }
            assertEquals(BACK, assertNotNull(v.screen.deadline).remainingMs)
            v.rest(BACK - TICK)
            assertEquals(emptyList(), v.expiries)
            v.rest(TICK)
            assertEquals(1, v.expiries.size)
        }
    }

    @Test
    fun whatSheWasSayingSheSaysAgain() {
        val talk = listOf(inChat, event("incoming"), onTheLine, ravi.says(LONG), asha.says("What?"), ended(), atHome)
        val whole = said(talk) { }
        assertEquals(whole, said(talk) { it.pass(PART) } + PART, "Nothing has called him away")
        assertEquals(
            whole,
            said(talk) {
                it.pass(PART)
                it.leaves { returned() }
            },
        )
        assertEquals(
            whole - PART,
            said(talk) {
                it.pass(PART)
                it.leaves { resume() }
            },
        )
    }

    /** What is left of her sentence after [before]. */
    private fun said(
        talk: List<Op>,
        before: (CallLoop) -> Unit,
    ): Long =
        CallLoop(CallStory(talk)).use { v ->
            v.untilRinging()
            v.answer()
            v.until { (call as? CallState.Connected)?.speaking != null }
            before(v)
            v.until { ready != null }
        }

    private fun CallLoop.leaves(comesBack: RevealLoop.() -> Unit) {
        now { pause() }
        assertEquals(DirectorMode.PAUSED, screen.mode)
        pass(AWAY)
        now(comesBack)
    }

    private fun ClockedSession.open() = now(Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(chat))

    private fun ClockedSession.away(comesBack: Intent) {
        now(Intent.Pause)
        advance(AWAY)
        now(comesBack)
    }

    private companion object {
        const val NOTHING = 0L
        const val TICK = 1L
        const val FUSE_S = 8
        const val FUSE = 8_000L
        const val SHORT_S = 4
        const val SHORT = 4_000L
        const val LATE = 7_000L
        const val BACK = 5_000L
        const val THREE_TIMES = 3
        const val LAST = 300L
        const val CAP = 60.0
        const val AWAY = 90_000L
        const val PART = 1_000L
        const val LONG = "One two three four five six seven eight nine ten eleven twelve thirteen fourteen."
    }
}
