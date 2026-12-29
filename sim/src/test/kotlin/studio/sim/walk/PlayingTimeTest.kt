package studio.sim.walk

import kotlinx.coroutines.CoroutineDispatcher
import org.junit.Test
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.Rng
import studio.sim.LiveSession
import studio.sim.Move
import studio.sim.MoveKind
import studio.sim.Policy
import studio.sim.Stop
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The arithmetic on made-up lines, and the practice titles against a robot that really sits there and waits. */
@Suppress("MagicNumber") // Words, milliseconds and minutes, written where they are read.
internal class PlayingTimeTest {
    private fun session(plan: WalkPlan) =
        VirtualDirector<TitleSession, SessionState>(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, plan.title, plan.pack, clock, carry = plan.before, dispatcher = dispatcher)
            },
            { it.state },
        )

    private fun timed(plan: WalkPlan): PlayingTime =
        session(plan).use { time -> PlayingTime.of(plan, time.director, time::advance) }

    /** The same road once more, but now he takes his time before every answer. Milliseconds until the end. */
    private fun waited(
        plan: WalkPlan,
        time: PlayingTime,
        reader: Reader,
    ): Double =
        session(plan).use { clock ->
            fun rest(index: Int) = time.stretches[index].rest(reader).run { read + thought }
            val patient =
                Policy { _, given, _ ->
                    clock.advance(rest(given.size).roundToLong())
                    Move(plan.beats[given.size].input, MoveKind.SEND)
                }
            val player = LiveSession(clock.director, plan.title, plan.pack, clock::advance, carry = plan.before)
            val stop = player.run(patient, Rng(1)).stop
            assertEquals(Stop.ENDED, stop, "${plan.title.manifest.id} ${plan.pack.header.episode} $reader")
            clock.nowMs + rest(plan.beats.size)
        }

    @Test
    fun `the numbers of every practice title are those of a robot that really waits`() {
        for (inputs in WalkSample.practice()) {
            val first = WalkPlan.of(inputs.title, inputs.episodes.first())
            for (plan in inputs.episodes.drop(1).runningFold(first) { plan, episode -> plan.next(episode) }) {
                val time = timed(plan)
                System.out.appendLine("${inputs.title.manifest.id.value} ${time.report()} ${time.of(Reader.USUAL)}")
                for (reader in Reader.entries) {
                    val real = waited(plan, time, reader)
                    val told = time.of(reader).all * 60_000
                    assertTrue(abs(real - told) <= real / 10, "${inputs.title.manifest.id} $reader $real $told")
                }
                val all = Reader.entries.map { time.of(it).all }
                assertEquals(all.sorted(), all)
            }
        }
    }

    private fun rest(
        reader: Reader,
        vararg shown: Shown,
        waitsAt: Long = 0,
    ) = Stretch(shown.toList(), waitsAt).rest(reader).read / 1_000

    @Test
    fun `he reads while the story goes on, and only the rest keeps it waiting`() {
        val line = Shown(0, 0, words = 200)
        assertEquals(listOf(10.0, 30.0, 70.0), Reader.entries.map { rest(it, line, waitsAt = 30_000) })
        assertEquals(0.0, rest(Reader.USUAL, line, waitsAt = 60_000))
        val next = Shown(50_000, 50_000, words = 100)
        assertEquals(40.0, rest(Reader.USUAL, line, next, waitsAt = 50_000))
        assertEquals(0.0, rest(Reader.USUAL, Shown(0, 60_000, words = 200), waitsAt = 60_000))
        assertEquals(60.0, rest(Reader.USUAL, Shown(60_000, 60_000, words = 200), waitsAt = 60_000))
    }

    @Test
    fun `a sound is as long for everybody, and a clock leaves nobody more than it has`() {
        val sound = Shown(0, 0, words = 0, soundMs = 20_000)
        assertEquals(listOf(20.0, 20.0, 20.0), Reader.entries.map { rest(it, sound) })
        val asked = Asked(words = 20, thinkMs = 5_000, limitMs = 8_000)
        val answers = Reader.entries.map { Stretch(emptyList(), 0, asked).rest(it) }
        assertEquals(listOf(Rest(4_000.0, 3_000.0), Rest(6_000.0, 2_000.0), Rest(8_000.0, 0.0)), answers)
    }

    @Test
    fun `an episode outside the writer's range is named with what is missing`() {
        val time = PlayingTime(3, listOf(Stretch(emptyList(), 600_000)))
        assertEquals("Episode 3: 10 minutes, 10 for a quick reader and 10 for a slow one.", time.report(8..12))
        assertTrue(time.report(12..20).endsWith("2 too short for 12..20."))
        assertTrue(time.report(4..9).endsWith("1 too long for 4..9."))
    }
}
