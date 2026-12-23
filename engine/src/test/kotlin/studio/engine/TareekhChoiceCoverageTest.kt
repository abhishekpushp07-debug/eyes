package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.world.World
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.testkit.EngineDriver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Reach every question through story inputs, then fork its immutable world for each option. */
internal class TareekhChoiceCoverageTest {
    private val exercised = mutableMapOf<Pair<Int, Int>, InteractionDef>()

    @Test
    fun everyQuestionAcceptsAllItsListedOptions() {
        walk(LAST)
        walk(FIRST, "WHY")
        walk(THIRD, "LEAVE")
        walk(FIFTH, "SACH5")
        walk(FIFTH, "KRIYA")
        walk(FIFTH, "KRIYA", "BOTTLE")
        walk(FIFTH, "KRIYA", "SWITCH")

        for (episode in FIRST..LAST) {
            val questions = sample(referenceId, episode).second.interactions
            val observed =
                exercised.keys
                    .filter { it.first == episode }
                    .map { it.second }
                    .sorted()
            assertEquals(questions.indices.toList(), observed, "Episode $episode")
        }
        assertEquals(CHOICES, exercised.size)
        val groups = exercised.values.groupBy { "${it.present}/${it.resolve}" }
        for ((name, choices) in groups.toSortedMap()) {
            val options = choices.sumOf { it.options.size }
            System.out.appendLine("$name ${choices.size} choices, $options options")
        }
    }

    /** Some choices exclude one another. Take an alternate answer when it would set an avoided flag. */
    private fun walk(
        last: Int,
        vararg avoid: String,
    ) {
        val driver = EngineDriver.forTitle(referenceId)
        for (episode in FIRST..last) {
            driver.start(episode)
            driver.runPolicy { fixture, step ->
                val input = FirstRight(fixture, step)
                if (input !is Input.Choose) return@runPolicy input
                val index = input.interaction
                val pack = fixture.second
                val choice = pack.interactions[index]
                val key = episode to index
                if (key !in exercised) {
                    exercise(pack, step.world, index)
                    exercised[key] = choice
                }
                val options = choice.options
                if (options[input.option].flags.none { it.value in avoid }) return@runPolicy input
                val other = options.indexOfFirst { option -> option.flags.none { it.value in avoid } }
                Input.Choose(index, other)
            }
            assertEquals(Block.Ended, driver.block)
        }
    }

    private fun exercise(
        pack: EpisodePack,
        world: World,
        index: Int,
    ) {
        for ((option, entry) in pack.interactions[index].options.withIndex()) {
            val inputs = listOf(Input.Choose(index, option)) + entry.pins.map { Input.Present(index, it) }
            for (input in inputs) {
                val step =
                    assertNotNull(CheckedVm.apply(pack, world, input).getOrNull(), "E${pack.header.episode} $input")
                assertNull(step.world.fault)
                assertTrue(
                    option in
                        step.world.pending
                            .attempt(index)
                            .tried,
                )
            }
        }
    }

    private companion object {
        const val FIRST = 1
        const val THIRD = 3
        const val FIFTH = 5
        const val LAST = 6
        const val CHOICES = 90
    }
}
