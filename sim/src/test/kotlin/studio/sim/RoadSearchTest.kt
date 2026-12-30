package studio.sim

import org.junit.Test
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.Rng
import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.OpSourceMap
import studio.script.model.ProofRules
import studio.script.model.TitleManifest
import studio.script.model.ir.Op
import studio.script.model.pack.TitlePack
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Every road of a made-up episode is compared with a search of all its states. */
internal class RoadSearchTest {
    private val title = LocalSimulation.mini.title
    private val impatient = title.patientFor(ONE)

    private fun TitlePack.patientFor(mistakes: Int): TitlePack {
        val old = manifest
        val rules = ProofRules(patience = mistakes)
        val manifest = TitleManifest(old.id, old.name, old.version, old.engineApi, seasons = old.seasons, proof = rules)
        return TitlePack(manifest, cast, lexicon, catalog, places, assets, release)
    }

    @Test
    fun findsTheFewestInputsToEveryInstructionAndAnswerOrNone() = compare(title, proofs = false)

    /** Each contact has patience for one mistake only, so many a question closes before it is asked. */
    @Test
    fun findsThemWhereContactsLosePatience() = compare(impatient, proofs = true)

    private fun compare(
        title: TitlePack,
        proofs: Boolean,
    ) {
        var roads = NONE
        var dead = NONE
        for (seed in NONE until PACKS) {
            val pack = RoadDraft(Rng(seed.toLong()), proofs).random()
            val start = Vm.run(pack, World.start(title, pack))
            val all = AllRoads(pack, null, start)
            for (pc in pack.ops.indices) {
                val road = RoadSearch(pack, null, RoadGoal(setOf(pc))).from(start).road
                assertEquals(all.ops[pc], road?.size, "Pack $seed, instruction $pc")
                if (road == null) dead++ else roads++
            }
            for ((question, def) in pack.interactions.withIndex()) {
                val ask = setOf(pack.ops.indexOf(Op.Ask(question)))
                for (option in def.options.indices) {
                    val answer = OptionKey(question, option)
                    val road = RoadSearch(pack, null, RoadGoal(ask, answer)).from(start).road
                    assertEquals(all.answers[answer], road?.size, "Pack $seed, answer $answer")
                }
            }
        }
        System.out.appendLine("Road search: $PACKS packs, $roads roads, $dead instructions without one")
        assertTrue(roads > PACKS && dead > PACKS)
    }

    /** Early answers that each open another way to one flag, before a line that asks for the flag and against it. */
    @Test
    fun aSearchThatStopsAtItsLimitDoesNotSayNo() {
        for ((count, end) in mapOf(FEW to DeskRoad.NONE, MANY to DeskRoad.GAVE_UP)) {
            val pack = RoadDraft(Rng(SEED)).dead(count)
            val refs = pack.ops.indices.map { SourceRef("wide.story", it.inc()) }
            val desk = DeskRun(title, LoweredEpisode(pack, OpSourceMap(refs)), Carry(), emptyList())
            val begin = System.nanoTime()
            val answer = desk.to(refs[pack.ops.lastIndex.dec()])
            val millis = (System.nanoTime() - begin) / MILLION
            System.out.appendLine("Road search: $answer after $millis ms with $count flags")
            assertEquals(end, answer, "$count flags")
            assertTrue(desk.refused.isEmpty() && desk.frame.journal.isEmpty())
            assertTrue(millis < PATIENT_MS, "$millis ms")
        }
    }

    @Test
    fun aMoveTheEngineRefusesIsNamedAndIsNoNo() {
        val pack = RoadDraft(Rng(SEED)).dead(FEW)
        val start = Vm.run(pack, World.start(title, pack))
        val wrong = Input.Choose(pack.interactions.size, NONE)
        val source = MoveSource { _, _, _ -> listOf(Move(wrong, MoveKind.CHOOSE)) }

        fun search(pc: Int) = RoadSearch(pack, null, RoadGoal(setOf(pc)), listOf(source)).from(start)
        val dead = search(pack.ops.lastIndex.dec())
        assertEquals(DeskRoad.GAVE_UP to setOf<Input>(wrong), dead.end to dead.refused)
        val end = search(pack.ops.lastIndex)
        assertEquals(DeskRoad.THERE to setOf<Input>(wrong), end.end to end.refused)
    }

    /** The short way spends the contact's patience, so only the longer one is asked the second question. */
    @Test
    fun aContactWhoHasHadEnoughIsAnotherPlace() {
        val pack = RoadDraft(Rng(SEED)).twice()
        val start = Vm.run(pack, World.start(impatient, pack))
        val answer = OptionKey(RoadDraft.LAST, NONE)
        val road =
            RoadSearch(
                pack,
                null,
                RoadGoal(setOf(pack.ops.indexOf(Op.Ask(RoadDraft.LAST))), answer),
            ).from(start).road
        val fewest = assertNotNull(AllRoads(pack, null, start).answers[answer])
        assertEquals(fewest, road?.size)
    }

    @Test
    fun aWideEpisodeIsCrossedInTime() {
        for (paired in listOf(true, false)) {
            val pack = RoadDraft(Rng(SEED)).wide(paired)
            val start = Vm.run(pack, World.start(title, pack))
            val begin = System.nanoTime()
            val road = assertNotNull(RoadSearch(pack, null, RoadGoal(setOf(pack.ops.lastIndex.dec()))).from(start).road)
            val millis = (System.nanoTime() - begin) / MILLION
            System.out.appendLine("Road search: ${pack.ops.size} instructions, ${road.size} inputs, $millis ms")
            assertEquals(RoadDraft.WIDE + RoadDraft.WIDE * RoadDraft.ROUNDS, road.size)
            assertTrue(millis < LIMIT_MS, "$millis ms")
        }
    }

    private companion object {
        const val PACKS = 150
        const val NONE = 0
        const val ONE = 1
        const val SEED = 1L
        const val FEW = 3
        const val MANY = 20
        const val PATIENT_MS = 10_000L
        const val LIMIT_MS = 2_000L
        const val MILLION = 1_000_000L
    }
}
