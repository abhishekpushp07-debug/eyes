package studio.sim

import studio.engine.vm.Input
import studio.engine.world.World
import studio.kernel.FlagId
import studio.kernel.Rng
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals

/** Whose copy was it? The robot points at each of its own messages and at each person, like a player who guesses. */
internal class LeakMovesTest {
    private val mini = LocalSimulation.mini
    private val chat =
        mini.title.cast.threads
            .first { it.kind == ThreadKind.CHAT }
            .id
    private val player =
        mini.title.cast.contacts
            .first { it.kind == ContactKind.ME }
            .id
    private val wordings = listOf("Nine sharp, by the lamp", "Ten past nine, by the shed", "Noon, on the steps")
    private val people =
        mini.title.cast.contacts
            .filter { it.kind == ContactKind.PERSON }
            .map { ContactTarget(it.id) }

    @Test
    fun eachVersionAndEachPersonIsNamed() {
        for (answers in listOf(wordings.map { Target.Message(chat, it) }, people)) {
            val named = mutableSetOf<Int>()
            for (seed in List(SEEDS) { Rng(it.toLong()) }) {
                for (policy in listOf(Random<Input>(), FirstRight(), WrongFirst(), Cautious())) {
                    val trace = Bot.play(asking(answers), World.start(mini.title, asking(answers)), policy, seed)
                    assertEquals(Stop.ENDED, trace.stop)
                    val option =
                        trace.picks.keys
                            .single()
                            .option
                    assertEquals(listOf(option), answers.indices.filter { flag(it) in trace.world.flags })
                    named.add(option)
                }
            }
            assertEquals(answers.indices.toSet(), named)
        }
    }

    /** The first evening of the phase's own title, with the ledger the compiler wrote. */
    @Test
    fun bothFriendsAreNamedInEveryWorldOfTheFixture() {
        val title = checkNotNull(CompiledInputs.read(Fixtures.repoRoot().resolve("build/titles/p61")).getOrNull())
        val pack = title.episodes.first()
        val worlds = mutableSetOf<Set<String>>()
        for (seed in List(SEEDS * FOUR_WORLDS) { Rng(it.toLong()) }) {
            val trace = Bot.play(pack, World.start(title.title, pack), Random<Input>(), seed)
            assertEquals(Stop.ENDED, trace.stop)
            worlds.add(trace.world.flags.mapTo(mutableSetOf()) { it.value })
        }
        val paid = listOf("BEA_PAID", "IVO_PAID")
        val first = listOf("BEA_FIRST", "IVO_FIRST")
        val said = listOf("NAMED", "MISNAMED")
        val all = paid.flatMap { a -> first.flatMap { b -> said.map { setOf(a, b, it) } } }
        assertEquals(all.toSet(), worlds)
    }

    private fun flag(option: Int) = FlagId("WAY$option")

    private fun asking(answers: List<Target>): EpisodePack {
        val options =
            answers.mapIndexed { index, target ->
                val result = if (target == answers.first()) ChoiceResult.RIGHT else ChoiceResult.WRONG
                OptionDef("Label $index", result = result, targets = listOf(target), flags = listOf(flag(index)))
            }
        val question = InteractionDef(Presentation.TOOL, "leak", Resolution.COMMIT, "Whose copy?", null, options)
        val sent = wordings.map { Op.Say(player, Body.Text(it)) }
        val ops = listOf(Op.Enter(OpContext.InThread(chat))) + sent + Op.Ask(QUESTION) + Op.Lock("End", true)
        return EpisodePack(mini.episodes.first().header, ops, listOf(question))
    }

    private companion object {
        const val QUESTION = 0
        const val SEEDS = 40
        const val FOUR_WORLDS = 4
    }
}
