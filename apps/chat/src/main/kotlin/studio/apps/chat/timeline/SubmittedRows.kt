package studio.apps.chat.timeline

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.apps.chat.ChatServices
import studio.apps.chat.chatPlayback
import studio.apps.chat.composer.LocalArchivedConversation
import studio.apps.chat.composer.LocalInventory
import studio.apps.chat.composer.moveBubble
import studio.apps.chat.composer.quotedProof
import studio.apps.chat.proof.LocalSubmittedProofs
import studio.apps.chat.proof.ProofQuote
import studio.apps.chat.proof.SubmittedProof
import studio.apps.chat.proof.SubmittedProofs
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.ui.kit.Studio
import studio.ui.phone.plugin.AppPluginHost

private const val LAUNCH = 0f
private const val LANDED = 1f

@Composable
private fun sendFlight(
    reply: SubmittedProof,
    content: @Composable (Modifier) -> Unit,
) {
    val source = remember(reply) { reply.launch(SystemClock.uptimeMillis()) }
    if (source == null || Studio.reduceMotion) {
        content(Modifier)
        return
    }
    var destination by remember(reply) { mutableStateOf(Rect.Zero) }
    val fraction = remember(reply) { Animatable(LAUNCH) }
    val spec = Studio.motion.sendFly.spec
    LaunchedEffect(reply) { fraction.animateTo(LANDED, spec) }
    val motion =
        Modifier
            .onPlaced { destination = it.boundsInRoot() }
            .graphicsLayer {
                val progress = fraction.value
                if (progress < LANDED && !destination.isEmpty) moveBubble(source, destination, destination, progress)
            }
    content(motion)
}

/** Rendering a proof never adds a second address to the conversation or changes its history offsets. */
@Stable
internal class SubmittedRows(
    private val host: AppPluginHost,
    private val thread: ThreadId,
) {
    /** Drop only a repeated caption. A later reply anchored after this action still owns its row. */
    @Composable
    fun event(
        item: Item,
        previous: Item?,
        next: Item?,
        events: PillRegistry,
    ) {
        if (item is Item.PlayerAction && previous != null) {
            val submitted = LocalSubmittedProofs.current
            val reply = submitted?.get(thread, previous.seq)?.lastOrNull()
            val inventory = LocalInventory.current?.value
            if (reply != null && reply.visible(inventory, LocalArchivedConversation.current) &&
                repeats(submitted, reply, item.label)
            ) {
                return
            }
        }
        eventRow(item, host, events, thread, next)
    }

    private fun repeats(
        submitted: SubmittedProofs?,
        reply: SubmittedProof,
        label: String,
    ): Boolean {
        val playback = host.chatPlayback() ?: return false
        if (submitted !== playback.submitted) return false
        val service = host.services as? ChatServices ?: return false
        if (!service.repeatsTitle(reply.pin, label)) return false
        val frame = playback.session.state.value
        return quotedProof(host, frame, thread, reply.anchor, Color.Unspecified) != null
    }

    @Composable
    fun submittedRow(after: Int) {
        val submitted = LocalSubmittedProofs.current ?: return
        val replies = submitted[thread, after] ?: return
        val playback = host.chatPlayback() ?: return
        if (submitted !== playback.submitted) return
        for (reply in replies) key(reply) { card(reply) }
    }

    @Composable
    private fun card(reply: SubmittedProof) {
        val playback = host.chatPlayback() ?: return
        val display = (host.services as? ChatServices)?.proof ?: return
        val inventory = LocalInventory.current?.value ?: return
        if (!reply.visible(inventory, LocalArchivedConversation.current)) return
        val frame =
            playback.session.state
                .collectAsStateWithLifecycle()
                .value
        if (!playback.owns(frame)) return
        val quote = quotedProof(host, frame, thread, reply.anchor, Studio.colors.accent) ?: return
        sendFlight(reply) { motion ->
            ProofQuote(quote, ::open, sent = true, modifier = motion) {
                display.Pin(reply.pin, inventory)
            }
        }
    }

    private class Request(
        val key: Long,
    )

    private var request by mutableStateOf<Request?>(null)

    private fun open(key: Long) {
        request = Request(key)
    }

    @Composable
    fun listen(
        rows: Timeline<*>,
        list: LazyListState,
        motion: JumpMotion,
    ) {
        val current = request ?: return
        key(current) { jumpTarget(current.key, rows, list, motion, Studio.reduceMotion) }
    }
}
