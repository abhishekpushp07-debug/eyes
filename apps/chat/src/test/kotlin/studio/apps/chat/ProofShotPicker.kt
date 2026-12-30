package studio.apps.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import studio.apps.chat.proof.ConversationProof
import studio.apps.chat.proof.ProofPresentation
import studio.apps.evidence.picker.EvidenceRecents
import studio.apps.evidence.picker.PickerSources
import studio.apps.evidence.picker.ProofPicker
import studio.apps.evidence.picker.revealedProofPins
import studio.engine.query.Pins
import studio.engine.query.Selectors
import studio.script.model.LexKeys
import studio.script.model.ir.EpisodePack
import studio.ui.kit.Studio

/** Same revealed rows and measured picker used by the app, supplied at the chat plugin boundary. */
internal class ProofShotPicker(
    private val episode: EpisodePack,
    private val selectors: Selectors,
) : ProofPresentation {
    private val recent = EvidenceRecents()
    private val images = SessionPhotosTest.RecordingImages()

    @Composable
    override fun Picker(
        proof: ConversationProof,
        inventory: Pins,
        unrelated: () -> Unit,
        quote: @Composable () -> Unit,
        content: @Composable () -> Unit,
    ) {
        val rows = rows(inventory)
        val wrongLine = rememberUpdatedState(unrelated)
        val picker =
            remember(proof, rows) {
                val visible = rows.inventory(images, recent)
                ProofPicker(visible, rows.shown(proof.shown), proof::picking) { key ->
                    check(proof.choose(key, wrongLine.value))
                }
            }
        picker.Layer(proof.picking(), proof::dismiss, quote, content = content)
    }

    @Composable
    override fun Pin(
        key: String,
        inventory: Pins,
    ) {
        rows(inventory)[key]?.Row()
    }

    @Composable
    private fun rows(inventory: Pins): PickerSources {
        val words = Studio.lexicon
        val mine = words.text(LexKeys.EVIDENCE_MINE)
        return remember(this, inventory, words) {
            val labels =
                revealedProofPins(inventory, episode.header.name, mine) { key ->
                    episode.pins.singleOrNull { it.id == key }
                }
            PickerSources(selectors, inventory, labels, words)
        }
    }
}
