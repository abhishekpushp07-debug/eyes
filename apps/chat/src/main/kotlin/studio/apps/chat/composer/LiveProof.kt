package studio.apps.chat.composer

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import studio.apps.chat.ChatServices
import studio.apps.chat.proof.ConversationProof
import studio.apps.chat.proof.ProofMode
import studio.apps.chat.proof.ProofPresentation
import studio.apps.chat.proof.ProofQuote
import studio.apps.chat.proof.ProofStrip
import studio.apps.chat.proof.rememberConversationProof
import studio.apps.chat.timeline.QuoteMode
import studio.apps.chat.timeline.QuotedLine
import studio.engine.edit.worded
import studio.engine.query.Pins
import studio.engine.query.Selectors.ProofChoice
import studio.engine.query.mediaPreview
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.script.model.words.P59Words
import studio.ui.kit.Studio
import studio.ui.phone.media.mediaSender
import studio.ui.phone.plugin.AppPluginHost

/** Use the same display identity in the quote as in media replies. */
internal fun Cast.proofQuote(
    thread: ThreadId,
    item: Item.Bubble,
    label: String,
    accent: Color,
): QuotedLine? {
    val sender = mediaSender(thread, item.from) ?: return null
    return QuotedLine(item.seq.toLong(), sender, label, accent)
}

internal fun quotedProof(
    host: AppPluginHost,
    state: SessionState,
    thread: ThreadId,
    seq: Int,
    accent: Color,
): QuotedLine? {
    val rows = state.view.worded(OpContext.InThread(thread))
    val item = rows.getOrNull(rows.binarySearchBy(seq) { it.seq }) as? Item.Bubble ?: return null
    val label = (item.body as? Body.Text)?.text ?: state.view.mediaPreview(thread, item, host.lex)?.text
    return host.title.cast.proofQuote(thread, item, label.orEmpty(), accent)
}

private fun QuotedLine.inPicker(expanded: Boolean) =
    copy(mode = if (expanded) QuoteMode.EXPANDED else QuoteMode.COLLAPSED)

// One collection per mounted chat. Read its value only at the proof and revealed pin rows.
internal val LocalInventory = staticCompositionLocalOf<State<Pins?>?> { null }
internal val LocalArchivedConversation = staticCompositionLocalOf { false }
internal val LocalConversationProof = staticCompositionLocalOf<ConversationProof?> { null }

@Composable
internal fun rememberLiveProof(
    host: AppPluginHost,
    state: SessionState,
    sending: State<LiveSending>,
    bottom: State<BottomRequest>,
    scroll: () -> Unit,
): LiveProof? {
    val sender = sending.value
    val request = bottom.value
    val presentation = sender.service.proof ?: return null
    if (request.readOnly) return null
    // The first reply can arrive after the proof strip and the picker have left composition.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(sender, lifecycle, host) {
        val context = OpContext.InThread(sender.thread)
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            sender.playback.session.cues
                .collect { it.proofFeedback(context, sender.visible(), host::cue) }
        }
    }
    val open = sender.visible(state)
    tellWhenReady(presentation, sender, open)
    val selection = requested(presentation, sender.thread, state)
    if (request.resolve() != BottomKind.PROOF && selection == null) return null
    val inventory = LocalInventory.current?.value ?: return null
    val proof =
        rememberConversationProof(
            rememberUpdatedState(sender.playback.session),
            inventory,
            rememberUpdatedState(selection),
            host.title.manifest.proof.hint,
        ) { posted ->
            if (posted) scroll()
        } ?: return null
    if (!open || proof.thread != sender.thread) return null
    return remember(presentation, proof, inventory) { LiveProof(presentation, proof, inventory) }
}

/** A request is used up while its picker stands open, so it is kept until the view moves on. "None yet" is not kept. */
@Composable
private fun requested(
    presentation: ProofPresentation,
    thread: ThreadId,
    state: SessionState,
): ProofChoice? {
    val asked = remember(presentation, thread, state.view) { Kept<ProofChoice>() }
    return asked.made ?: presentation.requestedProof(thread).also { asked.made = it }
}

/** Focus alone does not say it: a phone that was locked or paused when he came is ready when that has ended. */
@Composable
private fun tellWhenReady(
    presentation: ProofPresentation,
    sender: LiveSending,
    open: Boolean,
) = LaunchedEffect(presentation, sender.thread, open) {
    if (!open) return@LaunchedEffect
    // The story may stand still just now, though the page that is drawn says otherwise. Then nobody would hear it.
    sender.playback.session.state
        .first { sender.visible(it) }
    presentation.onConversationReady(sender.thread)
}

/** Keep the picker measured while the live proof owns the conversation. The session owns the resulting reply. */
@Stable
internal class LiveProof(
    private val display: ProofPresentation,
    private val proof: ConversationProof,
    private val inventory: Pins,
) {
    @Composable
    fun Conversation(
        host: AppPluginHost,
        nudges: Boolean,
        frame: State<SessionState>,
        bottom: State<BottomRequest>,
        timeline: @Composable () -> Unit,
    ) {
        val quote = proof.quote?.let { quotedProof(host, frame.value, proof.thread, it, Studio.colors.accent) }
        var unrelated by remember(this) { mutableStateOf(false) }
        val picking = proof.picking()
        LaunchedEffect(unrelated, picking) {
            if (unrelated && !picking) delay(EXPLANATION_MS)
            unrelated = false
        }
        val quoted: @Composable () -> Unit = {
            if (quote != null) {
                var expanded by remember(quote.key, picking) { mutableStateOf(false) }
                ProofQuote(quote.inPicker(expanded), { expanded = !expanded })
            }
        }
        display.Picker(proof, inventory, { unrelated = true }, quoted) {
            val rows: @Composable () -> Unit = {
                CompositionLocalProvider(LocalConversationProof provides proof, content = timeline)
            }
            bottomArea(bottom.value, Studio.reduceMotion, timeline = rows) {
                val pin = proof.attachment
                when {
                    quote != null && pin != null -> {
                        ProofQuote(quote, {}, modifier = proof.composer()) { display.Pin(pin, inventory) }
                    }

                    unrelated -> {
                        storyStrip(host.lex.text(LexKeys.PROOF_NO_CHALLENGE), studioComposerStyle().text)
                    }

                    else -> {
                        waitingStrip(host, !picking && nudges)
                    }
                }
            }
        }
    }

    /** The button stays below the picker too, so nothing jumps when he closes that again. */
    @Composable
    private fun waitingStrip(
        host: AppPluginHost,
        hints: Boolean,
    ) {
        Column {
            if (proof.asked) showProof(host.lex.text(P59Words.SHOW), proof::show)
            if (hints) idleStrip(host)
        }
    }

    @Composable
    private fun idleStrip(host: AppPluginHost) {
        if (proof.mode == ProofMode.None) return
        val revision = (host.services as? ChatServices)?.idle?.timer?.revision
        var elapsed by remember(this) { mutableStateOf(false) }
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(this, revision, lifecycle) {
            if (proof.mode != ProofMode.Subtle || elapsed) return@LaunchedEffect
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                delay(ProofStrip.IDLE_MS)
                elapsed = true
            }
        }
        val idle = if (elapsed) ProofStrip.IDLE_MS else NO_IDLE
        val hint = ProofStrip.project(true, idle, proof.options.isNotEmpty(), proof.mode, proof.asked)
        Column {
            if (hint.strip) storyStrip(host.lex.text(LexKeys.PROOF_STRIP), studioComposerStyle().text)
            if (hint.options) {
                storyStrip(host.lex.text(LexKeys.DECISION_SHOW_OPTIONS), studioComposerStyle().text, proof::showOptions)
            }
        }
    }

    private companion object {
        const val NO_IDLE = 0L
        const val EXPLANATION_MS = 2_000L
    }
}
