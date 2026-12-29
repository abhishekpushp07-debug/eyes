package studio.sim

import org.junit.Rule
import org.junit.Test
import org.junit.rules.Timeout
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.Rng
import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.OpSourceMap
import studio.script.model.ProofRules
import studio.script.model.TitleManifest
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Titles as they lie in their folders, then made-up ones in which something is wrong. */
@Suppress("MagicNumber")
internal class TitleRoadsTest {
    @get:Rule val limit: Timeout = Timeout.seconds(180)

    private val mini = LocalSimulation.mini.title
    private val first = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()

    @Test
    fun everyRoadOfEveryTitleComesToAnEnd() {
        for (name in listOf("_fixtures/mini", "_fixtures/big", "_fixtures/three", "_fixtures/p70", first)) {
            val roads = assertNotNull(TitleRoads.open(Fixtures.repoRoot().resolve("titles/$name")).getOrNull(), name)
            val begin = System.nanoTime()
            val report = roads.walk(1L)
            System.out.appendLine("$name ${(System.nanoTime() - begin) / 1_000_000} ms")
            report.lines().forEach(System.out::appendLine)
            assertEquals(emptyMap(), report.stuck + report.faults, name)
        }
    }

    /** Two episodes at a time, so that what the first leaves behind counts in the second. */
    @Test
    fun aFullWalkMeetsWhatASearchOfEverySingleStateMeets() {
        var stuck = 0
        for (seed in 0 until 100) {
            for (title in listOf(mini, with(ProofRules(patience = 1)), with(ProofRules(2, resetEachEpisode = false)))) {
                val season = List(2) { RoadDraft(Rng(seed * 2L + it), proofs = true).random().at(it.inc()) }
                val slow = EveryState(title, season)
                val fast = assertNotNull(FullWalk(title, season, Int.MAX_VALUE).run())
                assertEquals(slow.roads, fast.roads, "Season $seed")
                assertEquals(slow.stuck, fast.stuck.keys, "Season $seed")
                assertEquals(emptyMap(), fast.faults)
                stuck += slow.stuck.size
            }
        }
        assertTrue(stuck > 100, "Too few places without a way on to prove anything: $stuck")
    }

    @Test
    fun aTitleWithMoreStatesIsPlayedInstead() {
        val roads = TitleRoads(mini, LocalPacks.mini)
        val full = roads.walk(1L)
        assertEquals(RoadWalk.FULL, full.walk)
        assertEquals(full, roads.walk(2L, states = full.count))
        val played = roads.walk(1L, states = full.count.dec(), seasons = 300)
        assertEquals("Too large to search · 300 seasons played", played.lines().first())
        assertEquals(full, played.copy(walk = full.walk, count = full.count))
        val few = List(2) { roads.walk(5L, states = 1, seasons = 3) }
        assertEquals(few[0], few[1])
        assertTrue(few[0].quiet.isNotEmpty() && few[0].quiet.none { it.closed }, "${few[0]}")
    }

    /** Whoever says yes is asked for a pin that nobody gave him. One passage asks for yes and no at once. */
    @Test
    fun aRoadThatEndsNowhereAndOneThatNobodyWalksAreNamedByTheirLines() {
        val roads = TitleRoads(mini, listOf(RoadDraft(Rng(1L)).trap().at(1)))
        val rest =
            listOf(
                "Faults 0",
                "Roads 6 · nobody walked 1",
                "  made.story line 4 · into it · no answers lead there",
            )
        val full = roads.walk(1L).lines()
        assertEquals(listOf("Every state searched · 4", "Stuck 2", "  made.story line 8 · 2") + rest, full)
        val played = roads.walk(1L, states = 3, seasons = 40)
        assertEquals(setOf(SourceRef("made.story", 8)), played.stuck.keys)
        assertTrue(played.stuck.values.single() in 5..35, "${played.stuck}")
        assertEquals(rest, played.lines().takeLast(3))
    }

    private fun EpisodePack.at(number: Int): LoweredEpisode {
        val lines = OpSourceMap(ops.indices.map { SourceRef("made.story", it.inc()) })
        return LoweredEpisode(EpisodePack(header.copy(episode = number), ops, interactions, pins = pins), lines)
    }

    private fun with(rules: ProofRules): TitlePack {
        val old = mini.manifest
        val manifest = TitleManifest(old.id, old.name, old.version, old.engineApi, seasons = old.seasons, proof = rules)
        return mini.run { TitlePack(manifest, cast, lexicon, catalog, places, assets, release) }
    }

    /** Every state told apart by its hash, every one of them asked again and again whether an end can be reached. */
    internal class EveryState(
        private val title: TitlePack,
        season: List<LoweredEpisode>,
    ) {
        val roads = mutableSetOf<Triple<Int, Int, Boolean>>()
        val stuck = mutableSetOf<Pair<Int, Int>>()

        init {
            var starts = setOf(Carry())
            season.forEachIndexed { index, episode -> starts = walk(index, episode.pack, starts) }
        }

        private fun walk(
            index: Int,
            pack: EpisodePack,
            starts: Set<Carry>,
        ): Set<Carry> {
            val steps = mutableMapOf<String, Step>()
            val next = mutableMapOf<String, List<String>>()
            val open = ArrayDeque(starts.map { Vm.run(pack, World.start(title, pack, it)) })
            while (open.isNotEmpty()) {
                val step = open.removeLast()
                val key = WorldHash.of(step.world)
                sides(index, pack, step)
                if (steps.put(key, step) != null) continue
                val after = moves(pack, step).map { checkNotNull(Vm.apply(pack, step.world, it.input).getOrNull()) }
                next[key] = after.map { WorldHash.of(it.world) }
                open += after
            }
            val good = steps.filterValues { it.world.result != null }.keys.toMutableSet()
            do {
                val more = next.filter { (key, after) -> key !in good && after.any(good::contains) }.keys
                good += more
            } while (more.isNotEmpty())
            (steps - good).values.mapTo(stuck) { index to it.world.cursor.pc }
            return steps.values.mapNotNullTo(mutableSetOf()) { it.world.result?.carry }
        }

        private fun moves(
            pack: EpisodePack,
            step: Step,
        ): List<Move<Input>> =
            VmMoves.valid(pack, step, Rng(1L), title.manifest.vocab).filterNot { it.repeatsAMiss(step) }

        private fun sides(
            index: Int,
            pack: EpisodePack,
            step: Step,
        ) = (step.visited + step.world.cursor.pc).zipWithNext { pc, next ->
            (pack.ops[pc] as? Op.JumpUnless)?.let { roads += Triple(index, pc, next == it.to) }
        }
    }
}
