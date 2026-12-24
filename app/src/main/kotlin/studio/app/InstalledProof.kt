package studio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import studio.apps.chat.proof.ConversationProof
import studio.apps.chat.proof.ProofPresentation
import studio.apps.evidence.picker.PickerInventory
import studio.apps.evidence.picker.ProofPicker
import studio.apps.evidence.picker.ProofPin
import studio.apps.evidence.picker.revealedProofPins
import studio.engine.query.Pins
import studio.script.model.LexKeys
import studio.script.model.ir.EpisodePack
import studio.ui.kit.Studio
import studio.ui.phone.plugin.PhotoServices

/** A single playback's labels. Every lookup starts from a revealed inventory key. */
internal class InstalledProof(
    private val pack: EpisodePack,
    private val media: PhotoServices,
) : ProofPresentation {
    @Composable
    override fun Picker(
        proof: ConversationProof,
        inventory: Pins,
        unrelated: () -> Unit,
        quote: @Composable () -> Unit,
        content: @Composable () -> Unit,
    ) {
        val rows = rows(inventory)
        val explain = rememberUpdatedState(unrelated)
        val picker =
            remember(proof, rows) {
                ProofPicker(PickerInventory(rows, emptyList(), media.images), proof.shown, proof::picking) { key ->
                    proof.choose(key, explain.value)
                }
            }
        picker.Layer(proof.picking(), proof::dismiss, quote, content = content)
    }

    @Composable
    override fun Pin(
        key: String,
        inventory: Pins,
    ) {
        rows(inventory).firstOrNull { it.key == key }?.Row()
    }

    @Composable
    private fun rows(inventory: Pins): List<ProofPin> {
        val mine = Studio.lexicon.text(LexKeys.EVIDENCE_MINE)
        return remember(this, inventory, mine) {
            revealedProofPins(inventory, pack.header.name, mine) { id -> pack.pins.singleOrNull { it.id == id } }
        }
    }
}
