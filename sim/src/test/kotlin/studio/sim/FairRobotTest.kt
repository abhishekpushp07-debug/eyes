package studio.sim

import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.vm.firstMessageSequence
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.ProblemCode
import studio.kernel.Rng
import studio.kernel.SourceRef
import studio.script.compiler.checkSeason
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.read.ManifestReader
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.script.model.ir.parts
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.copyToRecursively
import kotlin.io.path.deleteRecursively
import kotlin.io.path.readLines
import kotlin.io.path.writeLines
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The compiler says from the script which questions come before their answer. Here every state of the engine is asked. */
@Suppress("MagicNumber")
internal class FairRobotTest {
    private val title = LocalSimulation.mini.title

    @Test
    fun theCheckAgreesWithEveryStateOfTheEngine() {
        var unfair = 0
        var planted = 0
        assertEquals(0, compare(EPISODES.first, script(folder(), EPISODES.first).readLines()))
        for (episode in EPISODES) {
            val lines = script(folder(), episode).readLines()
            for (at in lines.indices.filter { lines[it].startsWith("+ P") }) {
                for (condition in listOf("SOMETIMES", "-SOMETIMES")) {
                    val pin = listOf("% IF $condition | a paper", lines[at], "% END")
                    unfair += compare(episode, lines.take(at) + ASK + pin + lines.drop(at.inc()))
                    planted++
                }
            }
        }
        System.out.appendLine(
            "Fair play: $planted copies, $unfair questions without an answer, the same from both sides",
        )
        assertTrue(unfair >= FEW, "Only $unfair unfair questions were planted")
    }

    @OptIn(ExperimentalPathApi::class)
    private fun compare(
        episode: Int,
        lines: List<String>,
    ): Int {
        val copy = Files.createTempDirectory("fair")
        try {
            folder().copyToRecursively(copy, followLinks = false, overwrite = true)
            script(copy, episode).writeLines(lines)
            val source = assertNotNull(ManifestReader.read(copy).getOrNull())
            val problems = checkSeason(source, source.manifest.seasons.single()).problems
            val said = problems.filter { it.code == ProblemCode.STORY_ANSWER_ABSENT }.mapNotNull { it.ref }.toSet()
            assertEquals(lacking(assertNotNull(DevelopmentInputs.read(copy).getOrNull())), said)
            return said.size
        } finally {
            copy.deleteRecursively()
        }
    }

    /** Every question that some state of the season reaches while nothing right is on the phone. */
    private fun lacking(season: List<LoweredEpisode>): Set<SourceRef> {
        val found = mutableSetOf<SourceRef>()
        var starts = setOf(Carry())
        for (episode in season) {
            val ends = mutableSetOf<Carry>()
            everyState(episode, starts) { step ->
                step.world.result?.let { ends.add(it.carry) }
                val question =
                    step.world.pending.interaction
                        ?.let(episode.pack.interactions::get)
                if (question != null && !step.world.answers(question)) {
                    found.add(episode.sources.refs[step.world.cursor.pc])
                }
            }
            starts = ends
        }
        return found
    }

    private fun everyState(
        episode: LoweredEpisode,
        starts: Set<Carry>,
        look: (Step) -> Unit,
    ) {
        val pack = episode.pack
        val seen = mutableSetOf<String>()
        val open = ArrayDeque(starts.map { Vm.run(pack, World.start(title, pack, it)) })
        while (open.isNotEmpty()) {
            val step = open.removeFirst()
            if (!seen.add(WorldHash.of(step.world))) continue
            assertTrue(seen.size < LIMIT, "More than $LIMIT states")
            look(step)
            VmMoves
                .valid(pack, step, Rng(1L), title.manifest.vocab)
                .filterNot { it.repeatsAMiss(step) }
                .mapNotNullTo(open) { Vm.apply(pack, step.world, it.input).getOrNull() }
        }
    }

    private fun World.answers(question: InteractionDef): Boolean {
        val right = question.options.filter { it.result == ChoiceResult.RIGHT }
        if (question.present ==
            Presentation.PROOF
        ) {
            return right.any { option -> option.pins.any { it in inventory.pins } }
        }
        return right.any { option -> option.targets.isEmpty() || option.targets.any { has(it) } }
    }

    private fun World.has(target: Target): Boolean =
        when (target) {
            is Target.Pin -> target.id in inventory.pins
            is Target.Message -> firstMessageSequence(target) != null
            else -> target.parts().all { has(it) }
        }

    private fun folder() = Fixtures.repoRoot().resolve("titles/_fixtures/mini")

    private fun script(
        folder: Path,
        episode: Int,
    ) = folder.resolve("seasons/s1/e$episode.story")

    private companion object {
        val EPISODES = 1..2
        const val FEW = 4
        const val LIMIT = 100_000
        val ASK = listOf("? Is the paper there?", "- [ok] Yes => It is. {SOMETIMES}", "- [ok] No => It is not.")
    }
}
