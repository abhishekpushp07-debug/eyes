package studio.sim

import org.junit.Test
import studio.kernel.PinId
import studio.kernel.Rng
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class InteractionMovesTest {
    @Test
    fun verifiedProofOptionsRespectDismissalAndActualResultTags() {
        var proofs = ZERO
        var committed = ZERO
        for (episode in LocalPacks.season) {
            for ((index, question) in episode.pack.interactions.withIndex()) {
                if (question.present != Presentation.PROOF) continue
                proofs++
                val listed = question.options.flatMap { it.pins }.distinct()
                val moves = Moves<String>(Rng(SEED))
                val evidence = AvailableEvidence(listed, emptySet())
                InteractionMoves(index, question, emptySet()).pins(moves, evidence, "dismiss") { it.value }
                val candidates = moves.valid()
                val presentations = candidates.filter { it.kind == MoveKind.PRESENT }
                assertEquals(listed.size, presentations.size)
                for (move in presentations) {
                    val option = question.options.first { PinId(move.input) in it.pins }
                    assertEquals(option.result == ChoiceResult.RIGHT, move.right)
                }
                val exit = candidates.any { it.kind == MoveKind.DISMISS }
                if (question.resolve == Resolution.COMMIT) {
                    committed++
                    assertFalse(exit)
                } else {
                    assertTrue(exit)
                }
            }
        }
        assertTrue(proofs > committed && committed > ZERO)
    }

    @Test
    fun submittedPageValuesNeverEscapeTheVerifiedBank() {
        var checked = ZERO
        for (episode in LocalPacks.season + LocalPacks.mini) {
            for (page in episode.pack.pages) {
                val moves = Moves<List<String>>(Rng(SEED))
                moves.page(page, null) { it }
                val choices = moves.valid()
                assertTrue(choices.isNotEmpty())
                assertTrue(choices.all { move -> move.input.all { it in page.bank } })
                checked++
            }
        }
        assertTrue(checked > ZERO)
    }

    private companion object {
        const val ZERO = 0
        const val SEED = 1L
    }
}
