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
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.ui.kit.Studio
import studio.ui.phone.plugin.AppPluginHost

private const val LAUNCH = 0f
private const val LANDED = 1f

/** Never suppress a distinct authored action or a label whose accepted quote cannot be displayed. */
internal fun Item.repeatsProof(
    host: AppPluginHost,
    thread: ThreadId,
    previous: Item?,
): Boolean {
    if (this !is Item.PlayerAction || previous == null) return false
    val playback = host.chatPlayback() ?: return false
    val reply = playback.submitted[thread, previous.seq]?.lastOrNull() ?: return false
    val service = host.services as? ChatServices ?: return false
    if (!service.repeatsTitle(reply.pin, label)) return false
    val frame = playback.session.state.value
    return quotedProof(host, frame, thread, reply.anchor, Color.Unspecified) != null
}

/** Keep the director's row keys and history offsets intact, including unlisted attempts without a player line. */
@Composable
internal fun submittedRow(
    host: AppPluginHost,
    thread: ThreadId,
    after: Int,
    jump: QuoteJump,
) {
    val replies = LocalSubmittedProofs.current?.get(thread, after) ?: return
    if (LocalArchivedConversation.current) return
    val playback = host.chatPlayback() ?: return
    val display = (host.services as? ChatServices)?.proof ?: return
    val inventory = LocalInventory.current?.value ?: return
    val frame =
        playback.session.state
            .collectAsStateWithLifecycle()
            .value
    if (!playback.owns(frame)) return
    for (reply in replies) {
        if (!reply.visible(inventory)) continue
        val quote = quotedProof(host, frame, thread, reply.anchor, Studio.colors.accent) ?: continue
        key(reply) {
            sendFlight(reply) { motion ->
                ProofQuote(quote, jump::open, sent = true, modifier = motion) {
                    display.Pin(reply.pin, inventory)
                }
            }
        }
    }
}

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

/** A quote can scroll its existing conversation, never open a second phone route. */
@Stable
internal class QuoteJump {
    private class Request(
        val key: Long,
    )

    private var request by mutableStateOf<Request?>(null)

    fun open(key: Long) {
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
