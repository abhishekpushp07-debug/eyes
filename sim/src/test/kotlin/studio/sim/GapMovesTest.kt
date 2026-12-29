package studio.sim

import kotlinx.serialization.json.JsonPrimitive
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The two papers of `p61`: a label with four empty stretches to choose from, and a night book with eight. */
internal class GapMovesTest {
    private val title =
        checkNotNull(CompiledInputs.read(Fixtures.repoRoot().resolve("build/titles/p61")).getOrNull())

    /** Pairs of lines on the paper, and how many of them the question knows, for each paper that was asked about. */
    private val papers = mutableMapOf<String, Pair<Int, Int>>()

    @Test
    fun everyTwoLinesUnderEachOtherAreOneAnswerOrNoneInEveryWorld() {
        var carries = setOf(Carry())
        for (pack in title.episodes) {
            carries = carries.flatMap { ends(pack, it) }.map { checkNotNull(it.result).carry }.toSet()
        }
        assertEquals(mapOf("log(bag-31)" to (LABEL to LABEL), "log(gate-book)" to (BOOK to THREE)), papers)
    }

    private fun ends(
        pack: EpisodePack,
        carry: Carry,
    ): List<World> {
        val open = ArrayDeque(listOf(Vm.run(pack, World.start(title.title, pack, carry))))
        val ends = mutableMapOf<Any, World>()
        while (open.isNotEmpty()) {
            val step = open.removeLast()
            if (step.world.result != null) {
                ends[WorldHash.of(step.world)] = step.world
                continue
            }
            val moves = VmMoves.valid(pack, step, Rng(SEED), title.title.manifest.vocab)
            val answers = moves.filter { it.key != null }
            (step.block as? Block.NeedsChoice)?.let { asked ->
                val known = answers.mapNotNull { it.key?.option }.toSet()
                press(pack, step, asked.interaction, known)
            }
            for (move in answers.ifEmpty { moves }) {
                open.addLast(checkNotNull(Vm.apply(pack, step.world, move.input).getOrNull()))
            }
        }
        return ends.values.toList()
    }

    /** Presses every stretch of the paper once, not only those that the robot has for its choice. */
    private fun press(
        pack: EpisodePack,
        step: Step,
        question: Int,
        known: Set<Int>,
    ) {
        val choice = pack.direction["choice.${pack.ops.indexOf(Op.Ask(question))}"]
        val artifact = (choice?.get("artifact") as? JsonPrimitive)?.content ?: return
        val paper = checkNotNull(pack.direction[artifact.replace('(', '.').removeSuffix(")")])
        val rows = checkNotNull(FileContent.Log.Table.read(paper)).rows
        val pairs = rows.zipWithNext { above, below -> Target.Time(above.time, below.time) }
        val answers = pack.interactions[question].options.map { it.targets.single() }
        assertTrue(pairs.containsAll(answers), "$artifact: $answers")
        val tried =
            step.world.pending
                .attempt(question)
                .tried
        assertEquals(answers.indices.toSet() - tried, known, "$artifact, the robot")
        for (pair in pairs) {
            val option = answers.indexOf(pair)
            if (option in tried) continue
            val after = checkNotNull(Vm.apply(pack, step.world, Input.Submit(question, pair)).getOrNull())
            val now =
                after.world.pending
                    .attempt(question)
                    .tried
            assertEquals(answers.indices.filter { it == option }, (now - tried).toList(), "$artifact $pair")
        }
        papers[artifact] = pairs.size to answers.size
    }

    private companion object {
        const val SEED = 1L
        const val LABEL = 4
        const val BOOK = 8
        const val THREE = 3
    }
}
