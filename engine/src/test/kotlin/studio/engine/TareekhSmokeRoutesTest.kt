package studio.engine

import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.world.Status
import studio.engine.world.World
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.PackCodec
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(Parameterized::class)
internal class TareekhSmokeRoutesTest(
    private val episode: Int,
) {
    @Test
    fun firstRight() {
        val result = play(episode, wrongFirst = false)
        record("first-right", result)
    }

    @Test
    fun wrongFirst() {
        val result = play(episode, wrongFirst = true)
        record("wrong-first", result)
        if (unbound.getValue(episode).interactions.any { it.resolve == Resolution.RETRY }) {
            val normal = best.getValue(episode)
            assertTrue(result.seq > normal.seq, "E$episode wrong-first ${result.seq} vs first-right ${normal.seq}")
        }
    }

    private fun record(
        name: String,
        result: World,
    ) {
        val items = result.threads.values.sumOf { it.items.size } + result.timelines.values.sumOf { it.size }
        assertEquals(items, result.seq)
        val reached =
            result.pending.attempts.keys
                .sorted()
        System.out.appendLine("Episode $episode $name $items items, questions $reached")
    }

    companion object {
        private const val FIRST = 2
        private const val LAST = 6
        private const val ROOT = "script/compiler/build/fixtures/engine-level-zero"

        @JvmStatic
        @Parameterized.Parameters(name = "Episode {0}")
        fun episodes(): List<Int> = (FIRST..LAST).toList()

        private val unbound by lazy {
            episodes().associateWith {
                val bytes = Fixtures.bytes("$ROOT/e$it.pack")
                checkNotNull(PackCodec.V1.decode(bytes).getOrNull())
            }
        }

        /** Fork both paths from exactly the same carry. Only a clean first-right ending can feed tomorrow. */
        private val best by lazy {
            val first = playEpisodeOne(E1Route.BEST).world
            val ends = mutableMapOf(FIRST.dec() to first)
            for (number in episodes()) {
                val pack = unbound.getValue(number)
                ends[number] = run(pack, ends.getValue(number.dec()), wrongFirst = false)
            }
            ends.toMap()
        }

        private fun play(
            number: Int,
            wrongFirst: Boolean,
        ): World =
            if (wrongFirst) {
                run(unbound.getValue(number), best.getValue(number.dec()), wrongFirst = true)
            } else {
                best.getValue(number)
            }

        private fun run(
            pack: EpisodePack,
            previous: World,
            wrongFirst: Boolean,
        ): World {
            val title = sample(referenceId, pack.header.episode).first
            val start = World.start(title, pack, assertNotNull(previous.result).carry)
            var step = CheckedVm.run(pack, start)
            repeat(INPUT_LIMIT) {
                val input = next(pack, step, wrongFirst) ?: return ending(pack, step)
                val result = CheckedVm.apply(pack, step.world, input)
                step = assertNotNull(result.getOrNull(), "Rejected $input at ${step.world.cursor.pc}")
            }
            error("Episode ${pack.header.episode} exceeded the input limit")
        }

        private fun ending(
            pack: EpisodePack,
            step: Step,
        ): World {
            assertNull(step.world.fault)
            assertEquals(Status.ENDED, step.world.status)
            assertEquals(Block.Ended, step.block)
            val lock = step.emits.filterIsInstance<Emit.Locked>().single { it.endsEpisode }
            assertEquals((pack.ops.last() as Op.Lock).text, lock.text)
            return step.world
        }

        private fun next(
            pack: EpisodePack,
            step: Step,
            wrongFirst: Boolean,
        ): Input? {
            val index = (step.block as? Block.NeedsChoice)?.interaction ?: return firstRightInput(pack, step.block)
            val question = pack.interactions[index]
            if (question.present == Presentation.PROOF) return evidence(index, question, step.world, wrongFirst)
            val attempt = step.world.pending.attempt(index)
            val options = question.options
            val wrong = options.indices.firstOrNull { it !in attempt.tried && options[it].result == ChoiceResult.WRONG }
            // A committed mistake closes the question. Only retry asks can receive another pick.
            val pick =
                if (wrongFirst &&
                    wrong != null
                ) {
                    wrong
                } else {
                    options.indexOfFirst { it.result == ChoiceResult.RIGHT }
                }
            return Input.Choose(index, pick)
        }

        private fun evidence(
            index: Int,
            question: InteractionDef,
            world: World,
            wrongFirst: Boolean,
        ): Input.Present {
            val shown = world.pending.attempt(index).pins
            val held = world.inventory.pins.keys
            val options = question.options
            if (wrongFirst && shown.isEmpty()) {
                val unlisted = held.first { pin -> options.none { pin in it.pins } }
                return Input.Present(index, unlisted)
            }
            // Try outright mistakes before near misses, then show the winning pin if still open.
            val wrong =
                listOf(ChoiceResult.WRONG, ChoiceResult.PARTIAL).flatMap { result ->
                    options.filter { it.result == result }.flatMap { it.pins }
                }
            val bad = wrong.firstOrNull { it in held && it !in shown }
            if (wrongFirst && bad != null) return Input.Present(index, bad)
            val right = options.first { it.result == ChoiceResult.RIGHT }
            return Input.Present(index, right.pins.first { it in held })
        }
    }
}
