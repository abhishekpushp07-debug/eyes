package studio.engine

import studio.engine.ClockStory.LATE
import studio.engine.ClockStory.NOW
import studio.engine.ClockStory.QUESTION
import studio.engine.ClockStory.ask
import studio.engine.ClockStory.chat
import studio.engine.ClockStory.line
import studio.engine.ClockStory.otherChat
import studio.engine.ClockStory.seconds
import studio.engine.ClockStory.session
import studio.engine.director.DirectorSnapshot
import studio.engine.director.Pace
import studio.engine.director.TimePolicy
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Time survives a phone that is put away, and the player may take it out of the story. */
internal class TimePolicyTest {
    private val choose = Input.Choose(QUESTION, NOW)
    private val expired = listOf<Input>(Input.Timeout(QUESTION, LATE))
    private val pack = ClockStory.pack(listOf(Op.Enter(chat), line("Tell me."), ask), seconds(FUSE_S))

    @Test
    fun aSaveAtSecondFiveOfEightLeavesThree() {
        val saved = ClockedLoop(pack).asked().dies { rest(FUSE - LEFT) }
        assertEquals(DirectorSnapshot.Clocks(QUESTION, LEFT * EXTENDED, FUSE * EXTENDED), saved.clocks)
        ClockedLoop(pack, saved).use { v ->
            assertEquals(FUSE to LEFT, v.screen.deadline?.let { it.totalMs to it.remainingMs })
            v.rest(LEFT - TICK)
            assertEquals(emptyList(), v.expiries)
            v.rest(TICK)
            assertEquals(ONCE, v.expiries.size)
            assertTrue(ClockStory.flags[LATE] in v.world.flags)
        }
    }

    @Test
    fun aSaveWithoutClocksIsRestoredAsBefore() {
        val saved = ClockedLoop(pack).asked().dies { rest(FUSE - LEFT) }
        ClockedLoop(pack, saved.copy(clocks = null)).use { v ->
            assertEquals(FUSE, v.screen.deadline?.remainingMs)
            v.rest(FUSE)
            assertEquals(ONCE, v.expiries.size)
        }
    }

    @Test
    fun aKillInTheLastMillisecondExpiresOnceAndAtOnce() {
        SaveRig(AtomicStore(MemoryFileSpace()), source = SamplePacks { _, _ -> ClockStory.title to pack }).use { rig ->
            var session = rig.open()
            listOf(Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(chat)).forEach(session::intent)
            rig.time.advance(FUSE - TICK)
            session.intent(Intent.Pause)
            rig.time.advance(AWAY)
            rig.close(session)
            session = rig.open()
            assertEquals(emptyList(), session.journal.inputs.toList())
            assertEquals(
                TICK,
                session.state.value.director.deadline
                    ?.remainingMs,
            )
            session.intent(Intent.Focus(chat))
            rig.time.advance(TICK)
            assertEquals(expired, session.journal.inputs.toList())
            rig.time.advanceUntilIdle()
            rig.close(session)
            session = rig.open()
            rig.time.advanceUntilIdle()
            assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
            rig.close(session)
        }
    }

    @Test
    fun untimedWaitsForEverUntilHeLetsItPass() {
        asking().use { v ->
            v.advance(FUSE - LEFT)
            var passed = letPass(v)
            assertEquals(emptyList(), v.inputs, "Where a clock runs, only the clock ends a question")
            assertEquals(false, passed)
            v.director.setTimePolicy(TimePolicy.Untimed)
            v.advance(AWAY)
            assertEquals(emptyList(), v.inputs)
            assertEquals(LEFT to null, v.screen.deadline?.let { it.remainingMs to it.untilMs })
            val stale = v.director.state.value
            passed = letPass(v)
            assertEquals(true, passed)
            assertEquals(expired, v.inputs)
            assertTrue(ClockStory.flags[LATE] in v.director.world.flags)
            v.director.letPass(stale) { passed = it }
            v.advanceUntilIdle()
            assertEquals(false, passed)
            assertEquals(expired, v.inputs)
        }
    }

    /** Settings that cover the phone take the clock away and give it back. */
    @Test
    fun fiftyChangesInTheMiddleOfAQuestionTakeNothingAndGiveNothing() {
        asking().use { v ->
            repeat(CHANGES) {
                v.advance(ODD)
                v.director.setTimePolicy(TimePolicy.Untimed)
                v.advance(AWAY)
                v.director.setTimePolicy(TimePolicy.Extended)
                v.advance(EXTENDED * ODD)
                v.director.setTimePolicy(TimePolicy.Standard)
            }
            v.advance(NOTHING)
            val left = FUSE - CHANGES * (ODD + ODD)
            assertEquals(left, v.screen.deadline?.remainingMs)
            v.advance(left - TICK)
            assertEquals(emptyList(), v.inputs)
            v.advance(TICK)
            assertEquals(expired, v.inputs)
        }
    }

    @Test
    fun onlyTheQuestionOnTheScreenCanBeLetPass() {
        asking(ClockStory.pack(listOf(Op.Enter(chat), ask), seconds(null))).use { v ->
            v.director.setTimePolicy(TimePolicy.Untimed)
            v.advance(NOTHING)
            assertEquals(false, letPass(v), "It never had a time that could pass")
        }
        session(pack).use { v ->
            v.director.setTimePolicy(TimePolicy.Untimed)
            v.now(Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(otherChat))
            assertEquals(false, letPass(v))
            v.now(Intent.Focus(chat))
            assertEquals(true, letPass(v))
        }
    }

    /** He turns the clocks on again while his thumb is on the way. */
    @Test
    fun thePolicyOfTheMomentDecidesNotTheOneHeSaw() {
        asking().use { v ->
            v.director.setTimePolicy(TimePolicy.Untimed)
            v.advance(NOTHING)
            val seen = v.director.state.value
            var passed: Boolean? = null
            v.director.setTimePolicy(TimePolicy.Standard)
            v.director.letPass(seen) { passed = it }
            v.advance(NOTHING)
            assertEquals(false, passed)
            assertEquals(emptyList(), v.inputs)
            v.advance(FUSE)
            assertEquals(expired, v.inputs)
        }
    }

    @Test
    fun aSettingHoldsForEveryEpisodeAfterIt() {
        session(pack).use { v ->
            v.director.setTimePolicy(TimePolicy.Extended)
            v.now(Intent.StartEpisode(ONCE), Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(chat))
            assertEquals(TimePolicy.Extended to FUSE * EXTENDED, v.screen.timePolicy to v.screen.deadline?.remainingMs)
            v.advance(FUSE * EXTENDED - TICK)
            v.now(Intent.Play(choose))
            assertEquals(listOf<Input>(choose), v.inputs)
        }
    }

    private fun letPass(v: ClockedSession): Boolean? {
        var passed: Boolean? = null
        v.director.letPass(v.director.state.value) { passed = it }
        v.advance(NOTHING)
        return passed
    }

    /** The question stands in front of the player at millisecond zero. */
    private fun asking(story: EpisodePack = pack): ClockedSession =
        session(story).also { it.now(Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(chat)) }

    private companion object {
        const val NOTHING = 0L
        const val TICK = 1L
        const val ONCE = 1
        const val EXTENDED = 3L
        const val CHANGES = 50
        const val ODD = 7L
        const val FUSE_S = 8
        const val FUSE = 8_000L
        const val LEFT = 3_000L
        const val AWAY = 600_000L
    }
}
