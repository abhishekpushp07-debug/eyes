package studio.sim.walk

import org.junit.Assume.assumeNotNull
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.FlagId
import studio.kernel.Rng
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.sim.Campaign
import studio.sim.CompiledInputs
import studio.sim.SimRequest
import studio.sim.SimStudio
import studio.sim.Stop
import studio.sim.VmMoves
import studio.sim.VmRun
import studio.sim.address
import studio.testkit.Fixtures
import java.util.concurrent.ConcurrentSkipListSet
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Ten thousand players from the first evening to the ninth: nobody gets stuck, every line is reached, and whoever has read
 * everything can give a right answer wherever there is one. A message or a pin that he never got is found here. A paper, a
 * chat or a picture that comes too late is for the compiler (P51.22), because the robot may name them unseen.
 */
@Suppress("MagicNumber") // Evenings, seasons and places in the small evening, written where they are read.
internal class ThreeEveningsTest {
    private val sample = WalkSample
    private val root = Fixtures.repoRoot()

    /** It sleeps until a title of this repository, not a fixture, has a ninth evening. */
    @Test
    fun `ten thousand seasons through the ninth evening end, and nobody misses what an answer needs`() {
        val story =
            root
                .resolve("titles")
                .toFile()
                .listFiles { folder -> !folder.name.startsWith("_") && folder.resolve("title.toml").exists() }
                .orEmpty()
                .sorted()
                .map { CompiledInputs.read(root.resolve("build/titles/${it.name}")).getOrNull() to it.name }
                .map { (inputs, name) -> checkNotNull(inputs) { "$name is not compiled" } }
                .firstOrNull { it.episodes.size >= 9 }
        assumeNotNull(story)
        checkNotNull(story)
        val id = story.title.manifest.id.value
        assertEquals(emptyList(), SimStudio(root).through(SimRequest(id, 10_000, 1, 9)))
        assertEquals(emptySet(), missing(story.title, story.episodes.take(9), 10_000))
    }

    @Test
    fun `no practice season misses what an answer needs`() {
        for (inputs in sample.practice()) {
            assertEquals(emptySet(), missing(inputs.title, inputs.episodes, 1_000), inputs.title.manifest.id.value)
        }
    }

    /** Whoever does not ask is never told where the key is, and can only be wrong. Every season ends all the same. */
    @Test
    fun `a question whose answer came on one road only is named`() {
        val told = FlagId("TOLD")
        val key = Target.Message(sample.thread, "under the pot")
        val hello = Target.Message(sample.thread, "Hello")
        val options =
            listOf(
                OptionDef("There", targets = listOf(key)),
                OptionDef("Here", result = ChoiceResult.WRONG, targets = listOf(hello)),
            )
        val find = InteractionDef(Presentation.TOOL, "search", Resolution.COMMIT, "Where is the key?", null, options)
        val ask = sample.reply(OptionDef("Where is it?", flags = setOf(told)), OptionDef("Good night"))
        val unless = Op.JumpUnless(sample.only("TOLD"), 5)
        val evening =
            sample.evening(1, listOf(ask, find), Op.Ask(0), unless, sample.says("It lies under the pot"), Op.Ask(1))
        assertEquals(setOf("s1.e1, question 2"), missing(sample.title(), listOf(evening), 100))
    }

    /** Every season ends, and these questions with a right answer had none for some player, by evening and number. */
    private fun missing(
        title: TitlePack,
        evenings: List<EpisodePack>,
        seasons: Int,
    ): Set<String> {
        val found = ConcurrentSkipListSet<String>()
        val campaign =
            Campaign<World, Input>(evenings.size) { _, number, last, policy, rng ->
                val pack = evenings[number.dec()]
                val before = last?.takeIf { it.episode.season == pack.header.season }?.result?.carry ?: Carry()
                VmRun(pack, title.manifest.vocab) { step ->
                    val asked = step.unanswerable(pack)
                    if (asked != null) found += "${pack.address}, question ${asked.inc()}"
                }.play(World.start(title, pack, before), policy, rng)
            }
        val stops = campaign.run(seasons, seed = 1).report.stops
        assertEquals(List(evenings.size) { mapOf(Stop.ENDED to seasons) }, stops, title.manifest.id.value)
        return found
    }

    private fun Step.unanswerable(pack: EpisodePack): Int? {
        val asked = (block as? Block.NeedsChoice)?.interaction ?: return null
        val hasRight = pack.interactions[asked].options.any { it.result == ChoiceResult.RIGHT }
        val given = VmMoves.valid(pack, this, Rng(0)).any { it.right == true && it.key?.interaction == asked }
        return asked.takeIf { hasRight && !given }
    }
}
