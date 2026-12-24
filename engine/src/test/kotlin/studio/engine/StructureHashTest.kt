package studio.engine

import studio.kernel.FlagId
import studio.kernel.PinId
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.PackCodec
import studio.script.model.pack.StructureHash
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

internal class StructureHashTest {
    private val mini = sample().second

    @Test
    fun theEmitterKeepsTheSameShapeForOneWordButNotAnInsertion() {
        val original = mini.header
        assertEquals(StructureHash.of(mini), original.structureHash)
        assertTrue(original.contentHash.isNotEmpty())
        val message = mini.ops.filterIsInstance<Op.Say>().first { it.body is Body.Text }
        val text = (message.body as Body.Text).text
        val revised = message.copy(body = Body.Text(text.replaceFirst(Regex("\\S+"), "Changed")))
        val ops = mini.ops.toMutableList()
        val index = ops.indexOf(message)
        ops[index] = revised
        val wording = emitted(ops)
        assertNotEquals(original.contentHash, wording.contentHash)
        assertEquals(original.structureHash, wording.structureHash)
        ops.add(index, message)
        val inserted = emitted(ops)
        assertNotEquals(original.contentHash, inserted.contentHash)
        assertNotEquals(original.structureHash, inserted.structureHash)
    }

    @Test
    fun outcomeInstructionsAndChoiceEffectsAreStructural() {
        val option = OptionDef("Select")
        val original = shape(option)
        assertEquals(original, shape(OptionDef("Renamed")))
        assertNotEquals(original, shape(OptionDef("Select", result = ChoiceResult.WRONG)))
        assertNotEquals(original, shape(OptionDef("Select", flags = listOf(FlagId("KEPT")))))
        assertNotEquals(original, shape(OptionDef("Select", pins = listOf(PinId("P01")))))
        assertNotEquals(original, shape(option, option))
        val first = shape(OptionDef("Select", outcome = listOf(Op.Jump(FIRST))))
        val second = shape(OptionDef("Select", outcome = listOf(Op.Jump(FIRST.inc()))))
        assertNotEquals(first, second)
    }

    private fun shape(vararg options: OptionDef): String {
        val question = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Prompt", null, options.toList())
        return StructureHash.of(EpisodePack(mini.header, listOf(Op.Ask(FIRST)), listOf(question)))
    }

    private fun emitted(ops: List<Op>) =
        with(mini) {
            val pack = EpisodePack(header, ops, interactions, pages, pins, places, assets, direction)
            val codec = PackCodec.V1
            checkNotNull(codec.decode(codec.encode(pack)).getOrNull()).header
        }

    private companion object {
        const val FIRST = 0
    }
}
