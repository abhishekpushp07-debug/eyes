package studio.surfaces

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import studio.apps.chat.proof.rememberConversationProof
import studio.apps.evidence.picker.ProofPicker
import studio.apps.evidence.picker.ProofPin
import studio.engine.query.AnchorView
import studio.engine.query.selectors
import studio.engine.session.HistoryItem
import studio.engine.session.Intent
import studio.engine.world.Item
import studio.kernel.PinId
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext

/** Swipe the actual quoted message through its accessible equivalent, then choose a held card. */
internal fun ToolSession.presentProof(
    id: PinId,
    submit: (() -> Unit) -> Unit,
) {
    val line = checkNotNull(state.interaction?.anchor)
    val anchor = currentAnchor(line)
    val inventory = runBlocking { session.selectors.pins.first() }
    val pins = pack.pins.filter { it.id in inventory.held }.map { ProofPin(it.id.value, it.title, "", it.description) }
    val shown = pins.single { it.key == id.value }
    val active = checkNotNull(state.interaction)
    val quote = ((anchor.item as Item.Bubble).body as Body.Text).text
    val content = @Composable {
        val owner = rememberUpdatedState(session)
        val proof = rememberConversationProof(owner, inventory)
        if (proof != null) {
            val picker =
                remember(proof) {
                    ProofPicker(pins, proof.shown, emptyList(), proof::picking) { selected ->
                        check(proof.choose(selected) { error(UNRELATED) })
                    }
                }
            picker.Layer(proof.picking(), proof::dismiss, { BasicText(quote) }) {
                with(proof) {
                    line.thread.Bubble(rememberUpdatedState(anchor), false, { false }, {}) {
                        BasicText(quote)
                    }
                }
            }
        }
    }
    spokenScreen(content) {
        custom(Lexicons.defaults.text(LexKeys.EVIDENCE_ATTACH))
        val button = nodes().single { it.clickable && shown.title in it.description }
        submit {
            button.activate()
            advance(ATTACH_MS)
            time.advanceUntilIdle()
            check(state.interaction?.index == active.index)
            advance(FINISH_MS)
        }
    }
}

private fun ToolSession.currentAnchor(line: AnchorView): HistoryItem {
    val context = OpContext.InThread(line.thread)
    if (state.director.focus != context) {
        session.intent(Intent.Focus(context))
        settle()
    }
    lateinit var anchor: HistoryItem
    time.scope.launch {
        anchor = session.history(line.thread).single { !it.history && it.seq == line.seq }
    }
    time.advanceUntilIdle()
    return anchor
}

private const val UNRELATED = "Unrelated line"
private const val ATTACH_MS = 120L
private const val FINISH_MS = 220L
