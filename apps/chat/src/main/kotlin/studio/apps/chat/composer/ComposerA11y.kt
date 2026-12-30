package studio.apps.chat.composer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import studio.apps.chat.rememberControlAction
import studio.kernel.Lexicon
import studio.script.model.LexKeys

internal const val ANNOUNCEMENT_WINDOW_MS = 1_000L

@Composable
internal fun Modifier.replyAction(
    label: String,
    allowed: () -> Boolean = { true },
    reply: () -> Unit,
): Modifier {
    val active =
        rememberControlAction {
            if (!allowed()) return@rememberControlAction false
            reply()
            true
        }
    return semantics { customActions = listOf(CustomAccessibilityAction(label, active)) }
}

internal fun Modifier.announcement(text: String): Modifier =
    semantics {
        liveRegion = LiveRegionMode.Polite
        contentDescription = text
    }

/** Remember inside the host-keyed conversation. Android can pause a still-mounted screen. */
@Composable
internal fun rememberIncomingAnnouncements(
    words: Lexicon,
    accessibilityFocused: Boolean,
    announce: (String) -> Unit,
): IncomingAnnouncements {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val focused by rememberUpdatedState(accessibilityFocused)
    val emit by rememberUpdatedState(announce)
    val queue =
        remember(lifecycle, words) {
            IncomingAnnouncements(words, { emit(it) }) {
                focused && lifecycle.currentState == Lifecycle.State.RESUMED
            }
        }
    DisposableEffect(queue) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event != Lifecycle.Event.ON_RESUME) queue.discard()
            }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            queue.close()
        }
    }
    SideEffect { if (!accessibilityFocused) queue.discard() }
    return queue
}

/** One active conversation only. Late callbacks cannot reactivate a disposed queue. */
internal class IncomingAnnouncements(
    private val words: Lexicon,
    private val announce: (String) -> Unit,
    private val active: () -> Boolean = { true },
) {
    private var closed = false
    private var first: Long? = null
    private var lastObserved: Long? = null
    private val batch = mutableListOf<() -> String?>()

    fun add(
        atMs: Long,
        focused: Boolean,
        sender: String,
        body: () -> String?,
    ) {
        advance(atMs, focused)
        if (body() == null) return
        add(atMs, focused) { body()?.let { words.text(LexKeys.LIVE_ANNOUNCE, "sender" to sender, "body" to it) } }
    }

    /** [line] is asked when it is spoken: a rewind can hide a queued row, and an edit can change its words, until then. */
    fun add(
        atMs: Long,
        focused: Boolean,
        line: () -> String?,
    ) {
        advance(atMs, focused)
        if (closed || !focused || !active()) return
        if (first == null) first = atMs
        lastObserved = atMs
        batch.add(line)
    }

    fun advance(
        atMs: Long,
        focused: Boolean,
    ) {
        val start = first ?: return
        if (closed || !focused || !active() || atMs < (lastObserved ?: start)) {
            discard()
            return
        }
        lastObserved = atMs
        if (atMs - start < ANNOUNCEMENT_WINDOW_MS) return
        val message = batch.mapNotNull { it() }.joinToString("\n")
        discard()
        if (message.isNotEmpty()) announce(message)
    }

    fun discard() {
        first = null
        lastObserved = null
        batch.clear()
    }

    fun close() {
        closed = true
        discard()
    }
}
