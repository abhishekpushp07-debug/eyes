package studio.sim

import org.junit.Test
import studio.engine.vm.Input
import studio.engine.world.World
import studio.kernel.PinId
import studio.kernel.Rng
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Target
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class DeliveredTargetsTest {
    private val data = LocalSimulation.reference
    private val first = data.episodes.first()
    private val question =
        first.interactions.single {
            it.options.any { option ->
                option.targets.any { t -> t is Target.Message }
            }
        }
    private val index = first.interactions.indexOf(question)

    @Test fun theRealToolUsesAnActualDeliveredMessage() {
        val trace = play(first)
        val submissions = trace.journal.filterIsInstance<Input.Submit>().filter { it.interaction == index }
        assertEquals(Stop.ENDED, trace.stop)
        assertTrue(submissions.any { it.target is Target.Message && (it.seq ?: ZERO) > ZERO })
    }

    @Test fun anUnsentAnswerOrMissingPinReallyBlocksTheRoute() {
        val thread =
            question.options
                .flatMap { it.targets }
                .filterIsInstance<Target.Message>()
                .first()
                .thread
        for (target in listOf(Target.Message(thread, "absent-fragment-448"), Target.Pin(PinId("absent-pin")))) {
            val trace = play(replaceTargets(target))
            assertEquals(Stop.SOFT_LOCK, trace.stop)
            assertTrue(trace.journal.filterIsInstance<Input.Submit>().none { it.interaction == index })
        }
    }

    private fun play(pack: EpisodePack) = Bot.play(pack, World.start(data.title, pack), FirstRight(), Rng(SEED))

    private fun replaceTargets(target: Target): EpisodePack =
        with(first) {
            val all = interactions.toMutableList()
            all[index] =
                with(question) {
                    val changed =
                        options.map {
                            with(it) { OptionDef(label, say, result, pins, listOf(target), flags, meters, outcome) }
                        }
                    InteractionDef(present, tool, resolve, prompt, anchor, changed, closesAt)
                }
            EpisodePack(header, ops, all, pages, pins, places, assets, direction)
        }

    private companion object {
        const val SEED = 1L
        const val ZERO = 0
    }
}
