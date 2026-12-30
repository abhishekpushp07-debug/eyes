package studio.sim

import org.junit.Rule
import org.junit.Test
import studio.engine.director.Pace
import studio.engine.director.TimePolicy
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.engine.vm.WorldHash
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.model.ir.OpContext
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A player may do nothing. The robot does it now and then, and everything that comes of it counts. */
internal class WaitPolicyTest {
    @get:Rule
    val title = WrittenTitle()
    private val night by lazy { title.compile(NIGHT, CAST, CLOCKS) }

    @Test
    fun everyClockRunsOutAndNobodyGetsStuck() {
        for ((data, episodes) in listOf(LocalSimulation.calls to LocalPacks.calls, night to title.lowered())) {
            val result = Playtest(data.title, episodes, emptyList()).run(RUNS, SEED)
            assertEquals(mapOf(Stop.ENDED to RUNS), result.report.stops.single())
            val seen = result.episodes.single().coverage
            assertTrue(seen.reached.timeouts.isNotEmpty())
            assertEquals(emptyMap(), seen.reached.timeouts.filterValues { it == NEVER })
            assertTrue(seen.full, "${seen.unreachable} ${seen.options}")
        }
    }

    /** Whoever runs the clocks, the same things can happen. The real session is played, and it really waits. */
    @Test
    fun theThreeTimePoliciesHaveTheSameEnds() {
        for (data in listOf(LocalSimulation.calls, night)) {
            val (standard, extended, untimed) = TimePolicy.entries.map { ends(data, it) }
            assertTrue(standard.size > ONE)
            assertEquals(standard, extended)
            assertEquals(standard, untimed)
            System.out.appendLine(
                "${data.title.manifest.name}: ${standard.size} ends in $RUNS runs under each time policy",
            )
        }
    }

    @Test
    fun aClockThatNeverRanOutIsNamedWithItsLine() {
        val world = World.start(night.title, night.episodes.first())
        val metrics = EpisodeMetrics(title.lowered().single())
        metrics.record(VmRun(night.episodes.first()).play(world, FirstRight(), Rng(SEED)))
        val timeouts =
            metrics
                .finish(CarryMatrix().summary(ONE))
                .coverage.reached.timeouts
        assertEquals(mapOf(DOOR_LINE to NEVER, NOTE_LINE to NEVER), timeouts.mapKeys { it.key.line })
    }

    /** Nothing said is an answer too, and the writer reads that somebody has given it. */
    @Test
    fun silenceCountsAsTheOptionThatItBrings() {
        val silent = Policy<Input> { moves, _, _ -> moves.firstOrNull { it.kind == MoveKind.WAIT } ?: moves.first() }
        val pack = night.episodes.first()
        val metrics = EpisodeMetrics(title.lowered().single())
        metrics.record(VmRun(pack).play(World.start(night.title, pack), silent, Rng(SEED)))
        val given = metrics.finish(CarryMatrix().summary(ONE)).coverage.options
        val gone =
            pack.interactions
                .first()
                .options
                .indexOfFirst { it.label == "Say nothing." }
        assertEquals(setOf(OptionKey(FIRST, gone)), given.filterValues { it > NEVER }.keys)
    }

    private fun ends(
        data: CompiledInputs,
        policy: TimePolicy,
    ): Set<String> {
        val ranOut = mutableSetOf<Int>()
        val ends = List(RUNS) { play(data, policy, it.toLong(), ranOut) }
        val clocks = data.episodes.first().clocks()
        assertEquals(clocks.keys, ranOut, "$policy")
        return ends.toSet()
    }

    private fun play(
        data: CompiledInputs,
        policy: TimePolicy,
        seed: Long,
        ranOut: MutableSet<Int>,
    ): String =
        data.liveSession().use { time ->
            val session = time.director
            session.setTimePolicy(policy)
            session.intent(Intent.SetPace(Pace.INSTANT))
            val robot =
                LiveSession(session, data.title, data.episodes.first(), time::advance) {
                    if (it is Input.Timeout) ranOut += it.interaction
                }
            assertEquals(Stop.ENDED, robot.run(Random(), Rng(seed)).stop, "$policy $seed")
            // The robot only thinks what came of it. The phone has to show the same.
            val shown = session.state.value.view
            for ((id, thread) in robot.world.threads) {
                assertEquals(thread.items.toList(), shown.items(OpContext.InThread(id)).toList(), "$policy $seed")
            }
            WorldHash.of(robot.world)
        }

    private companion object {
        const val RUNS = 200
        const val SEED = 7L
        const val ONE = 1
        const val FIRST = 0
        const val NEVER = 0
        const val DOOR_LINE = 6
        const val NOTE_LINE = 10
        const val NIGHT = """
            = EP 1 | The Bell | 3 Nov 2030 | Somebody is at the door.
            @ Ravi
            + P01 | The note | It says nine o'clock.
            + P02 | A ticket | It says ten.
            21:00 Ravi: There is somebody at my door.
            ? Does he open?
            - [ok] Open it. => Ravi: "It was the neighbour." {OPEN}
            - [ok] Say nothing. => Ravi: "Now he is gone." {GONE}
            21:01 Ravi: He says he has a note.
            ? Show Ravi the note.
            - [pin P01] The note => Ravi: "Nine o'clock. Then he is late."
            - [pin P02 x] A ticket => Ravi: "That is for the tram."
            21:02 Ravi: Good night.
            ! 21:03 · Ravi: Good night.
        """
        const val CAST = """
            contacts = [
                { id = 'asha', name = 'Asha', kind = 'ME' },
                { id = 'ravi', name = 'Ravi' },
            ]
        """
        const val CLOCKS = """
            [[choice]]
            at = "Does he open?"
            deadline = 8

            [[choice.option]]
            at = "Say nothing."
            onTimeout = true

            [[choice]]
            at = "Show Ravi the note."
            deadline = 30
            resolve = "patience"
        """
    }
}
