package studio.engine

import studio.engine.ClockStory.QUESTION
import studio.engine.ClockStory.ask
import studio.engine.ClockStory.chat
import studio.engine.ClockStory.line
import studio.engine.ClockStory.seconds
import studio.engine.ClockStory.title
import studio.engine.director.DirectorState
import studio.engine.director.Gate
import studio.engine.director.Pace
import studio.engine.director.RevealLoop
import studio.engine.director.TimePolicy
import studio.engine.world.World
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The director alone: who may run its clock, and that it calls out once. */
internal class DeadlineLoopTest {
    private val calls = mutableListOf<Pair<Int, Long>>()
    private val pack = ClockStory.pack(listOf(Op.Enter(chat), line("Tell me."), ask), seconds(FUSE_S))

    @Test
    fun extendedLastsThreeTimesAsLong() {
        loop(policy = TimePolicy.Extended).use { v ->
            assertEquals(LONG to LONG, v.deadline())
            v.advance(LONG - TICK)
            assertEquals(emptyList(), calls)
            v.advance(AWAY)
            assertEquals(listOf(QUESTION to LONG), calls)
        }
    }

    @Test
    fun aChangeToExtendedAtSecondFourLeavesTwelve() {
        loop().use { v ->
            v.advance(HALF)
            v.director.setTimePolicy(TimePolicy.Extended)
            v.advance(NONE)
            assertEquals(LONG to LONG_HALF, v.deadline())
            assertEquals(TimePolicy.Extended, v.director.state.value.timePolicy)
            v.advance(LONG_HALF)
            assertEquals(listOf(QUESTION to HALF + LONG_HALF), calls)
        }
    }

    @Test
    fun untimedStandsStillAndGivesBackWhatWasLeft() {
        loop().use { v ->
            v.advance(HALF)
            v.director.setTimePolicy(TimePolicy.Untimed)
            v.advance(AWAY)
            assertEquals(FUSE to HALF, v.deadline())
            assertNull(
                v.director.state.value.deadline
                    ?.untilMs,
            )
            v.director.pause()
            v.director.setTimePolicy(TimePolicy.Extended)
            v.advance(AWAY)
            assertEquals(LONG to LONG_HALF, v.deadline())
            v.director.setTimePolicy(TimePolicy.Standard)
            v.director.resume()
            v.advance(HALF - TICK)
            assertEquals(emptyList(), calls)
            v.advance(TICK)
            assertEquals(QUESTION, calls.single().first)
        }
    }

    @Test
    fun hurryAndPaceDoNotTouchIt() {
        loop().use { v ->
            for (pace in Pace.entries) {
                v.director.setPace(pace)
                v.director.hurry()
                v.advance(TICK)
            }
            v.advance(AWAY)
            assertEquals(listOf(QUESTION to FUSE), calls)
        }
    }

    @Test
    fun theLockScreenAGateAndARecapStandInFrontOfIt() {
        val open = listOf<RevealLoop.() -> Unit>({ unlock() }, { clearGate() }, { dismissRecap() })
        for ((front, release) in listOf("lock", "gate", "recap").zip(open)) {
            calls.clear()
            // No chat to open: only the thing in front of the question can keep its clock from running.
            val scene = ClockStory.pack(listOf(ask), seconds(FUSE_S))
            val gate = Gate(Long.MAX_VALUE, "Later").takeIf { front == "gate" }
            loop(scene, locked = front == "lock", gate = gate, recap = front == "recap", focus = null).use { v ->
                v.advance(AWAY)
                assertNull(v.director.state.value.deadline)
                v.director.release()
                v.advance(FUSE - TICK)
                assertEquals(FUSE to FUSE, v.deadline())
                assertEquals(emptyList(), calls)
                v.advance(TICK)
                assertEquals(listOf(QUESTION to AWAY + FUSE), calls)
            }
        }
    }

    @Test
    fun aRestoredQuestionWithoutASavedClockStartsAgain() {
        val point =
            loop().use { v ->
                v.advance(HALF)
                v.director.snapshot().copy(clocks = null)
            }
        val step = CheckedVm.run(pack, World.start(title, pack))
        VirtualDirector(
            { scope, clock ->
                RevealLoop(scope, title, pack, clock, restored = point, expire = { calls += it to clock.monotonicMs() })
            },
            { it.state },
        ).use { v ->
            v.director.onStep(step)
            v.advance(AWAY)
            assertEquals(listOf(QUESTION to FUSE), calls)
        }
    }

    private fun VirtualDirector<RevealLoop, DirectorState>.deadline(): Pair<Long, Long>? =
        director.state.value.deadline
            ?.let { it.totalMs to it.remainingMs }

    @Suppress("LongParameterList")
    private fun loop(
        story: EpisodePack = pack,
        policy: TimePolicy = TimePolicy.Standard,
        locked: Boolean = false,
        gate: Gate? = null,
        recap: Boolean = false,
        focus: OpContext? = chat,
    ): VirtualDirector<RevealLoop, DirectorState> {
        val step = CheckedVm.run(story, World.start(title, story))
        return VirtualDirector(
            { scope, clock ->
                val expire = { index: Int -> calls += index to clock.monotonicMs() }
                RevealLoop(scope, title, story, clock, locked = locked, gate = gate, expire = expire)
            },
            { it.state },
        ).also {
            it.director.setPace(Pace.INSTANT)
            it.director.setTimePolicy(policy)
            it.director.focus(focus)
            it.director.beginStep(step, emptyMap(), recap, null)
            it.advance(NONE)
        }
    }

    private companion object {
        const val NONE = 0L
        const val TICK = 1L
        const val FUSE_S = 8
        const val FUSE = 8_000L
        const val HALF = 4_000L
        const val LONG = 24_000L
        const val LONG_HALF = 12_000L
        const val AWAY = 600_000L
    }
}
