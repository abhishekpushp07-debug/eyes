package studio.apps.chat.composer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import studio.apps.chat.ChatServices
import studio.apps.chat.proof.ConversationProof
import studio.apps.chat.proof.ProofMode
import studio.apps.chat.proof.ProofStrip
import studio.engine.director.DirectorMode
import studio.engine.session.SessionState
import studio.script.model.LexKeys
import studio.ui.kit.components.QuietButton
import studio.ui.phone.plugin.AppPluginHost

private const val NO_IDLE = 0L
private const val FILL = 1f
private const val LINES = 2

/**
 * What stands under a conversation that waits for a proof. After a while without a touch it says that something
 * is wrong, and beside it stands the way past it. With nothing left to show there is no reason to wait.
 * A player without hints still gets the way.
 */
@Composable
internal fun proofLine(
    host: AppPluginHost,
    proof: ConversationProof,
    spent: Boolean,
    nudges: Boolean,
) {
    val waited = waitedFor(host, proof)
    val idle = if (waited || spent) ProofStrip.IDLE_MS else NO_IDLE
    val hint = ProofStrip.project(true, idle, proof.options.isNotEmpty(), proof.mode)
    val style = studioComposerStyle().text
    val leave = proof.leave.takeIf { hint.leave }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(FILL)) {
                if (nudges && hint.strip) storyStrip(host.lex.text(LexKeys.PROOF_STRIP), style, LINES)
            }
            if (leave != null) QuietButton(host.lex.text(LexKeys.PROOF_LEAVE), leave)
        }
        if (nudges && hint.options) {
            storyStrip(host.lex.text(LexKeys.DECISION_SHOW_OPTIONS), style, open = proof::showOptions)
        }
    }
}

@Composable
private fun waitedFor(
    host: AppPluginHost,
    proof: ConversationProof,
): Boolean {
    val revision = (host.services as? ChatServices)?.idle?.timer?.revision
    var elapsed by remember(proof) { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(proof, revision, lifecycle) {
        if (proof.mode == ProofMode.Explicit || elapsed) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            delay(ProofStrip.IDLE_MS)
            elapsed = true
        }
    }
    return elapsed
}

/**
 * A proof that was left stays within reach above the line that is ready to be sent.
 * The evidence opens over the conversation. A title without it asks on a card.
 */
@Composable
internal fun waitingProof(
    host: AppPluginHost,
    sender: LiveSending,
    state: SessionState,
    take: () -> Unit,
    composer: @Composable () -> Unit,
) {
    Column {
        if (!sender.busy && state.showsDeferredProof(sender.thread)) {
            if (sender.service.proof == null) {
                pendingStrip(host, state, sender)
            } else {
                val open = take.takeIf { state.director.mode == DirectorMode.IDLE }
                storyStrip(host.lex.text(LexKeys.PROOF_STRIP), studioComposerStyle().text, LINES, open)
            }
        }
        composer()
    }
}
