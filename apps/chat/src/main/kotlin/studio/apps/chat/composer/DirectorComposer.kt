package studio.apps.chat.composer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import studio.apps.chat.live.ChatPlayback
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.kernel.Graphemes
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ir.OpContext
import studio.engine.director.DraftGhost as DraftSignal
import studio.engine.director.DraftPhase as SignalPhase

/** One thread-scoped selector. Unrelated receipts and arrivals leave the composer state unchanged. */
internal class DirectorComposer(
    thread: ThreadId,
    private val words: Lexicon,
) {
    private val owner = OpContext.InThread(thread)
    private val selected = mutableStateOf<ComposerState>(ComposerState.Idle)
    private val keys = mutableStateOf<Char?>(null)
    val field: State<ComposerState> get() = selected
    val keyboard: State<Char?> get() = keys

    fun clear() {
        keys.value = null
        selected.value = ComposerState.Idle
    }

    fun update(state: DirectorState) {
        if (!state.allowsControls(owner)) return clear()
        val draft = state.draft?.takeIf { it.context == owner }?.frame()
        val composing = state.composing?.takeIf { it.context == owner }
        val ready = state.ready?.takeIf { it.context == owner }
        keys.value =
            when {
                draft != null -> draft.lit
                composing != null -> Graphemes.take(composing.text, composing.typedGraphemes).keyboardKey()
                else -> null
            }
        selected.value =
            when {
                draft != null -> draft.composer
                composing != null -> ComposerState.Composing(composing.text, composing.typedGraphemes)
                ready != null -> ComposerState.Ready(ready.text)
                else -> ComposerState.Idle
            }
    }

    private fun DraftSignal.frame(): DraftFrame {
        val visible = Graphemes.take(text, typedGraphemes)
        val stage =
            when (phase) {
                SignalPhase.TYPE -> DraftPhase.TYPING
                SignalPhase.REST -> DraftPhase.REST
                SignalPhase.DELETE -> DraftPhase.DELETING
            }
        val spoken = if (phase == SignalPhase.REST) words.text(LexKeys.LIVE_DRAFT_DELETED, "body" to text) else null
        val lit = if (phase == SignalPhase.TYPE) visible.keyboardKey() else null
        return DraftFrame(stage, ComposerState.Ghost(visible, spoken), lit)
    }
}

private fun String.keyboardKey(): Char? = lastOrNull()?.takeUnless { it.isSurrogate() }

internal fun DirectorState.allowsControls(owner: OpContext.InThread): Boolean =
    focus == owner && !locked && gate == null && ending == null &&
        mode != DirectorMode.PAUSED && mode != DirectorMode.ENDED && mode != DirectorMode.WAITING_FOCUS

@Composable
internal fun rememberDirectorComposer(
    playback: ChatPlayback,
    thread: ThreadId,
    words: Lexicon,
): DirectorComposer {
    val owner = LocalLifecycleOwner.current
    val selector = remember(playback, thread, words) { DirectorComposer(thread, words) }
    LaunchedEffect(owner, selector) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            try {
                playback.signals.collect(selector::update)
            } finally {
                selector.clear()
            }
        }
    }
    return selector
}
