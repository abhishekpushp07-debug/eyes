package studio.engine.casefile

import org.junit.Test
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.script.model.ir.Target
import studio.script.model.story.CaseTable
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The question with which he opens an envelope is a hand on the paper and not something he says. */
internal class OpenEnvelopeTest {
    private val evening = FourDays().play().evenings.last()
    private val pack = evening.pack
    private val envelopes = pack.interactions.indices.filter { pack.interactions[it].tool == CaseTable.ENVELOPE }

    @Test
    fun theStoryWaitsUntilHeOpensIt() {
        val waited = evening.steps.mapNotNull { (it.block as? Block.NeedsChoice)?.interaction }
        assertEquals(envelopes, waited)
    }

    /** Neither the question on it nor its one option is ever read as something that was said. */
    @Test
    fun openingItLeavesNoRow() {
        for (index in envelopes) {
            val closed = evening.steps.single { (it.block as? Block.NeedsChoice)?.interaction == index }
            for (input in listOf(Input.Choose(index, FIRST), Input.Submit(index, Target.Pick(FIRST)))) {
                val opened = assertNotNull(Vm.apply(pack, closed.world, input).getOrNull())
                assertEquals(emptyList(), opened.rows().filter { it.pc == null }, "$input")
                val words = pack.interactions[index].prompt
                assertEquals(emptyList(), opened.rows().filter { words in "${it.item}" }, "$input")
            }
        }
    }

    private fun Step.rows() = emits.filterIsInstance<Emit.ItemAdded>()

    private companion object {
        const val FIRST = 0
    }
}
