package studio.apps.chat

import studio.apps.chat.proof.ProofAnchor
import studio.apps.chat.proof.ProofFlow
import studio.apps.chat.proof.ProofStage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

internal class ProofFlowTest {
    private val flow = ProofFlow()
    private val proof = ProofAnchor("a", "bubble")
    private val inventory = setOf("pin")
    private val sent = mutableListOf<Pair<String, String>>()

    @Test
    fun committedAttachmentCannotBeReplacedOrSentAgain() {
        flow.swipe(proof.line, proof)
        flow.select("missing", proof, inventory, START) { error("missing") }
        assertIs<ProofStage.Picking>(flow.stage)
        flow.select("pin", proof, inventory, START) { error("anchor") }
        flow.swipe("another", proof)
        flow.dismiss()
        flow.advance(EARLY, proof, inventory) { _, _ -> error("early") }
        assertIs<ProofStage.Attached>(flow.stage)
        flow.advance(DUE, proof, inventory) { id, pin -> sent += id to pin }
        flow.advance(DUE, proof, inventory) { _, _ -> error("duplicate") }
        assertEquals(listOf("a" to "pin"), sent)
    }

    @Test
    fun samePickerOnOtherBubblesAndPreviewWithoutProof() {
        flow.swipe("other", proof)
        assertIs<ProofStage.Picking>(flow.stage)
        var explained = false
        flow.select("pin", proof, inventory, START) { explained = true }
        assertTrue(explained)
        assertEquals(ProofStage.Idle, flow.stage)
        flow.swipe("other", null)
        assertIs<ProofStage.Preview>(flow.stage)
        flow.dismiss()
        flow.advance(DUE, proof, inventory) { _, _ -> error("unexpected input") }
    }

    @Test
    fun staleAnchorAndRemovedEvidenceCannotDispatch() {
        for (current in listOf(null, proof, proof.copy(interaction = "new"))) {
            flow.swipe(proof.line, proof)
            flow.select("pin", proof, inventory, START) { error("anchor") }
            val held = if (current == proof) emptySet() else inventory
            flow.advance(DUE, current, held) { _, _ -> error("stale") }
            assertEquals(ProofStage.Idle, flow.stage)
        }
    }

    private companion object {
        const val START = 40L
        const val EARLY = 289L
        const val DUE = 290L
    }
}
