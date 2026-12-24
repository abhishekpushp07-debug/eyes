package studio.engine

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.world.World
import studio.script.model.LexKeys
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class HintsTest {
    private val fixture = sample(referenceId)
    private val written = listOf("Look closer", "Check the date")

    private fun verifyHints(
        hints: List<String>,
        expected: List<String>,
    ) {
        val data = JsonObject(mapOf("hints" to JsonArray(hints.map(::JsonPrimitive))))
        val pack =
            EpisodePack(
                fixture.second.header,
                listOf(Op.Ask(FIRST), Op.Lock("End", true)),
                listOf(fixture.second.interactions.first()),
                direction = mapOf("choice.0" to data),
            )
        val title = fixture.first.copy(lexicon = fixture.first.lexicon + (LexKeys.HINT_DEFAULT to GENERIC))
        val initial = CheckedVm.run(pack, World.start(title, pack))
        var step = initial
        for (line in expected) {
            step = validStep(pack, step.world, Input.Hint(FIRST))
            assertEquals(listOf<Emit>(Emit.HintRevealed(FIRST, line)), step.emits)
            assertEquals(initial.block, step.block)
        }
        assertEquals(expected.size, step.world.stats.hints)
        assertEquals(
            expected.size,
            step.world.pending
                .attempt(FIRST)
                .hints,
        )
        assertEquals(initial.world, step.world.copy(pending = initial.world.pending, stats = initial.world.stats))
        val empty = validStep(pack, step.world, Input.Hint(FIRST))
        assertTrue(empty.emits.isEmpty())
        assertEquals(step.world, empty.world)
    }

    @Test fun writtenHintsAreOrderedAndFinite() = verifyHints(written, written)

    @Test fun genericNudgeIsAvailableOnlyOnce() = verifyHints(emptyList(), listOf(GENERIC))

    private companion object {
        const val FIRST = 0
        const val GENERIC = "Take another look"
    }
}
