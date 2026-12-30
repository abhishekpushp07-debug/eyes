package studio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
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
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ir.EpisodePack
import studio.ui.kit.Studio
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.OverlayHost
import studio.ui.kit.components.QuietButton
import studio.ui.phone.plugin.PhotoServices

/** A single playback's labels. Every lookup starts from a revealed inventory key. */
@Stable
internal class InstalledProof(
    private val pack: EpisodePack,
    private val media: PhotoServices,
    private val selectors: Selectors,
    private val recent: EvidenceRecents,
    private val details: ProofLinks? = null,
) : ProofPresentation {
    override fun requestedProof(thread: ThreadId) = details?.requestedProof(thread)

    override fun onConversationReady(thread: ThreadId) {
        details?.onConversationReady(thread)
    }

    @Composable
    override fun Picker(
        proof: ConversationProof,
        inventory: Pins,
        unrelated: () -> Unit,
        quote: @Composable () -> Unit,
        content: @Composable () -> Unit,
    ) {
        details?.Receive(proof)
        val rows = rows(inventory)
        val explain = rememberUpdatedState(unrelated)
        val picker =
            remember(proof, rows) {
                val current = rows.inventory(media.images, recent)
                ProofPicker(current, rows.shown(proof.shown), proof::picking) { key ->
                    proof.choose(key, explain.value)
                }
            }
        val options = if (proof.listing) optionSheet(proof, rows) else null
        OverlayHost(options, proof::closeOptions) {
            picker.Layer(proof.picking(), proof::dismiss, quote, content = content)
        }
    }

    @Composable
    private fun optionSheet(
        proof: ConversationProof,
        rows: PickerSources,
    ): BottomSheet =
        BottomSheet(Studio.lexicon.text(LexKeys.DECISION_SHOW_OPTIONS)) {
            for (key in proof.options) {
                val row = rows[key] ?: continue
                QuietButton(row.title, { proof.chooseOption(key) })
            }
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
        val names = recent.namesFor(inventory)
        return remember(this, inventory, words, names) {
            val labels =
                revealedProofPins(inventory, pack.header.name, mine, names) { id ->
                    pack.pins.singleOrNull { it.id == id }
                }
            PickerSources(selectors, inventory, labels, words)
        }
    }
}
