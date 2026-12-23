package studio.apps.chat.live

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.distinctUntilChangedBy
import studio.apps.chat.LocalChatSkin
import studio.kernel.ContactId
import studio.kernel.Lexicon
import studio.kernel.ThreadId

/** One thread subscription shared by the preview, heading and timeline slot. */
@Composable
internal fun rememberDirectorTyping(
    playback: ChatPlayback,
    thread: ThreadId,
    group: Boolean,
    words: Lexicon,
    speaker: (ContactId) -> TypingSpeaker?,
): TypingPresence {
    val owner = LocalLifecycleOwner.current
    val enabled = LocalChatSkin.current.typing
    val resolve = rememberUpdatedState(speaker)
    val presence = remember(playback, thread, group, words, enabled) { TypingPresence(thread, group, words) }
    LaunchedEffect(owner, presence) {
        if (!enabled) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            try {
                playback.signals.distinctUntilChangedBy(presence::visibleContact).collect {
                    presence.update(it, enabled, resolve.value)
                }
            } finally {
                presence.update(thread, emptyList(), false)
            }
        }
    }
    return presence
}
