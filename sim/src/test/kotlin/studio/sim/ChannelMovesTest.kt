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
import kotlin.test.Test
import kotlin.test.assertEquals

/** One message and three ways to say it. To the robot each way is a move like any other. */
internal class ChannelMovesTest {
    private val mini = LocalSimulation.mini
    private val chat =
        mini.title.cast.threads
            .first { it.kind == ThreadKind.CHAT }
    private val friend =
        mini.title.cast.contacts
            .first { it.kind != ContactKind.ME && it.id in chat.members }
            .id
    private val others =
        mini.title.cast.threads
            .filter { it.id != chat.id }
    private val ways = listOf(Target.Thread(chat.id), Target.Thread(others.first().id), ContactTarget(friend))
    private val pack =
        EpisodePack(
            mini.episodes.first().header,
            listOf(
                Op.Enter(OpContext.InThread(chat.id)),
                Op.Say(friend, Body.Text("Where is it?")),
                Op.Ask(QUESTION),
                Op.Lock("End", true),
            ),
            listOf(
                InteractionDef(
                    Presentation.TOOL,
                    "channel",
                    Resolution.COMMIT,
                    "Tell your friend",
                    null,
                    ways.mapIndexed { index, way ->
                        OptionDef(
                            "Way $index",
                            null,
                            ChoiceResult.RIGHT,
                            targets = listOf(way),
                            flags = listOf(flag(index)),
                        )
                    },
                ),
            ),
        )

    private fun flag(way: Int) = FlagId("WAY$way")

    @Test
    fun theRobotTakesEveryWayAndEachIsItsOwnWorld() {
        val taken = mutableMapOf<Int, Int>()
        for (seed in List(SEEDS) { Rng(it.toLong()) }) {
            for (policy in listOf(Random<Input>(), FirstRight(), WrongFirst(), Cautious())) {
                val trace = Bot.play(pack, World.start(mini.title, pack), policy, seed)
                assertEquals(Stop.ENDED, trace.stop)
                val way =
                    trace.picks.keys
                        .single { it.interaction == QUESTION }
                        .option
                assertEquals(listOf(way), ways.indices.filter { flag(it) in trace.world.flags })
                taken.merge(way, ONCE, Int::plus)
            }
        }
        assertEquals(ways.indices.toSet(), taken.keys, "taken: $taken")
    }

    private companion object {
        const val QUESTION = 0
        const val ONCE = 1
        const val SEEDS = 40
    }
}
