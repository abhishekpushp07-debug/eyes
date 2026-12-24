package studio.sim

import org.junit.Test
import studio.engine.director.Pace
import studio.kernel.Rng
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class SessionBotTest {
    @Test
    fun miniAndOpeningReachTheLockWithoutStalls() {
        runOpening(LocalSimulation.mini, MINI_RUNS)
        runOpening(LocalSimulation.reference, REFERENCE_RUNS)
    }

    private fun runOpening(
        data: CompiledInputs,
        runs: Int,
    ) {
        val timings =
            List(runs) { index ->
                runLiveSession(data, index.toLong(), Pace.INSTANT).virtualMs
            }
        System.out.appendLine("Virtual durations for $runs runs in ms: ${timings.joinToString()}")
    }

    @Test
    fun followsNewestNoticeComposesAndChoosesWithoutTouchingAWorld() {
        val durations = mutableSetOf<Long>()
        repeat(RUNS) { seed ->
            var time = ZERO_LONG
            var stage = ZERO
            val selected = mutableListOf<Int>()
            val bot =
                SessionBot<String, Int>(
                    state = {
                        when (stage) {
                            ZERO -> frame(ZERO, notices = listOf("a"))
                            ONE -> frame(ONE, notices = listOf("b", "c"))
                            TWO -> frame(TWO, ready = THREE)
                            THREE -> frame(THREE, moves = listOf(Move(FOUR, MoveKind.CHOOSE)))
                            else -> frame(FOUR, stop = Stop.ENDED)
                        }
                    },
                    advance = { time += it },
                    unlock = {
                        assertEquals("a", it)
                        stage++
                    },
                    focus = { if (it == "c") stage++ },
                    play = {
                        selected.add(it)
                        stage++
                    },
                )
            val result = bot.run(FirstRight(), Rng(seed.toLong()))
            assertEquals(Stop.ENDED, result.stop)
            assertEquals(listOf(THREE, FOUR), selected)
            assertEquals(time, result.virtualMs)
            durations.add(time)
        }
        assertEquals(setOf(DIRECT_TIME, WANDER_TIME), durations)
    }

    @Test
    fun aReadyComposerAtTheDeadlineIsProgress() {
        var time = ZERO_LONG
        var sent = false
        val bot =
            SessionBot<String, Int>(
                state = {
                    val ready = ONE.takeIf { time >= DEADLINE }
                    frame(ONE, ready = ready, stop = Stop.ENDED.takeIf { sent })
                },
                advance = { time += it },
                unlock = { error("unexpected") },
                focus = { error("unexpected") },
                play = { sent = true },
            )
        val result = bot.run(FirstRight(), Rng(ONE_LONG))
        assertEquals(Stop.ENDED, result.stop)
        assertEquals(DEADLINE, result.virtualMs)
    }

    @Test
    fun stallIsMeasuredFromTheLastReveal() {
        var time = ZERO_LONG
        val bot =
            SessionBot<String, Int>(
                state = { frame(if (time >= FIRST_REVEAL) ONE else ZERO) },
                advance = { time += it },
                unlock = { error("unexpected") },
                focus = { error("unexpected") },
                play = { error("unexpected") },
            )
        val result = bot.run(FirstRight(), Rng(ONE_LONG))
        assertEquals(Stop.SOFT_LOCK, result.stop)
        assertEquals(STALL_TIME, result.virtualMs)
        assertTrue(result.revealed == ONE)
    }

    private fun frame(
        seq: Int,
        notices: List<String> = emptyList(),
        ready: Int? = null,
        moves: List<Move<Int>> = emptyList(),
        stop: Stop? = null,
    ) = SessionFrame(seq, SessionAttention(seq == ZERO, notices), ready, moves, stop)
}

private const val DEADLINE = 300_000L
private const val DIRECT_TIME = 2000L
private const val FIRST_REVEAL = 1500
private const val FOUR = 4
private const val ONE = 1
private const val MINI_RUNS = 200
private const val REFERENCE_RUNS = 100
private const val RUNS = 32
private const val STALL_TIME = 301_500L
private const val THREE = 3
private const val TWO = 2
private const val WANDER_TIME = 2250L
private const val ZERO = 0
private const val ZERO_LONG = 0L
private const val ONE_LONG = 1L
