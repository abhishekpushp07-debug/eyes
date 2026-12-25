package studio.apps.chat.timeline

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.collectLatest
import studio.apps.chat.LocalChatSkin
import studio.apps.chat.live.ChatPlayback
import studio.apps.chat.live.TypingPresence
import studio.apps.chat.live.TypingSpeaker
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import studio.ui.kit.tokens.MotionTokens

private const val START = 0f

@Stable
internal class DotExit(
    val name: String?,
    val size: PixelSize,
    val row: Long?,
    val slotHeight: Int = size.height,
) {
    private val progress = Animatable(START)

    fun elapsed(): Long = progress.value.toLong()

    suspend fun animate() {
        progress.animateTo(REPLACE_MS, MotionTokens.timed(REPLACE_MS.toInt(), easing = LinearEasing))
    }
}

private class MeasuredDots(
    val speaker: TypingSpeaker,
    val size: PixelSize,
    val through: Int,
)

/** Keep one measured dot bubble and its reveal boundary, never the message body or a history snapshot. */
@Stable
internal class TypingSwap(
    val presence: TypingPresence,
    thread: ThreadId,
    val still: Boolean,
) {
    private val context = OpContext.InThread(thread)
    private var measured: MeasuredDots? = null
    private var slotHeight: Int? = null
    var exit: DotExit? by mutableStateOf(null)
        private set

    /** A hesitation owns the slot until it fades. A replacement instead belongs to the new message key. */
    val showsSlot: Boolean get() = presence.preview.value || exit?.let { it.row == null } == true

    /** The entrance is chosen once. Future typing swaps must not invalidate every mounted row. */
    fun replacementFor(row: Long): DotExit? = Snapshot.withoutReadObservation { exit?.takeIf { it.row == row } }

    fun measuredSlot(height: Int) {
        slotHeight = height
    }

    fun measured(
        speaker: TypingSpeaker,
        size: PixelSize,
        state: SessionState,
    ) {
        if (hidden(state.director)) return
        val active = presence.visibleTyping(state.director) ?: return
        if (speaker.id != active.contact && speaker.id != active.second) return
        measured = MeasuredDots(speaker, size, state.view.revealed)
    }

    fun clear() {
        measured = null
        exit = null
    }

    private fun hidden(signal: DirectorState): Boolean =
        still || signal.locked || signal.gate != null || signal.ending != null ||
            signal.focus != context || signal.mode == DirectorMode.PAUSED || signal.mode == DirectorMode.ENDED

    fun update(state: SessionState) {
        val signal = state.director
        if (hidden(signal)) return clear()
        val active = presence.visibleTyping(signal)
        if (active != null) {
            val previous = measured?.speaker?.id
            if (previous != active.contact && previous != active.second) measured = null
            exit = null
            return
        }
        beginExit(state)
    }

    private fun beginExit(state: SessionState) {
        if (exit?.row?.let { it > state.view.revealed } == true) return clear()
        val old = measured ?: return
        measured = null
        if (state.view.revealed < old.through) return clear()
        val last = state.view.items(context).lastOrNull() as? Item.Bubble
        val key = last?.takeIf { it.seq > old.through && it.from == old.speaker.id }?.seq?.toLong()
        exit = DotExit(old.speaker.name.takeIf { presence.group }, old.size, key, slotHeight ?: old.size.height)
    }

    fun finished(previous: DotExit) {
        if (exit === previous) exit = null
    }
}

/** Dispose the old draw layer on focus loss, rewind, lock or pause. No frame loop runs while idle. */
@Composable
internal fun rememberTypingSwap(
    playback: ChatPlayback,
    thread: ThreadId,
    presence: TypingPresence,
    reduceMotion: Boolean,
): TypingSwap {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val still = reduceMotion || !LocalChatSkin.current.typing
    val swap = remember(playback, thread, presence, still) { TypingSwap(presence, thread, still) }
    LaunchedEffect(swap, lifecycle) {
        if (still) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            try {
                playback.session.state.collect { frame ->
                    if (playback.owns(frame)) swap.update(frame) else swap.clear()
                }
            } finally {
                swap.clear()
            }
        }
    }
    LaunchedEffect(swap) {
        if (still) return@LaunchedEffect
        snapshotFlow { swap.exit }.collectLatest { previous ->
            if (previous != null) {
                previous.animate()
                swap.finished(previous)
            }
        }
    }
    return swap
}
