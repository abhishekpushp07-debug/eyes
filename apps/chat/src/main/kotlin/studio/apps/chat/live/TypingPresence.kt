package studio.apps.chat.live

import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import studio.apps.chat.list.RowStyle
import studio.apps.chat.thread.HeaderState
import studio.kernel.ContactId
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.TypingProfile

private const val LIMIT = 2

internal data class TypingSpeaker(
    val id: ContactId,
    val name: String,
    val profile: TypingProfile,
)

internal data class TypingFrame(
    val speakers: List<TypingSpeaker>,
    val subtitle: String?,
) {
    val active: Boolean get() = speakers.isNotEmpty()

    fun header(base: HeaderState): HeaderState = base.copy(typing = active)

    fun style(base: RowStyle): RowStyle =
        if (subtitle == null) base else RowStyle(base.palette, base.avatar, subtitle, base.describe, base.shape)
}

/** Replace one frame per director emission. Header, previews and bubbles read the same snapshot. */
internal class TypingPresence(
    private val thread: ThreadId,
    private val group: Boolean,
    private val words: Lexicon,
) {
    private val current = mutableStateOf(TypingFrame(emptyList(), null))
    val frame: State<TypingFrame> get() = current
    val preview: State<Boolean> = derivedStateOf { current.value.active }

    fun update(
        context: ThreadId,
        active: List<TypingSpeaker>,
        enabled: Boolean,
    ) {
        if (context != thread) return
        val speakers =
            if (enabled) {
                active
                    .asSequence()
                    .filter { it.profile.indicator }
                    .distinctBy { it.id }
                    .take(LIMIT)
                    .toList()
            } else {
                emptyList()
            }
        val subtitle =
            when {
                speakers.isEmpty() -> {
                    null
                }

                !group -> {
                    words.text(LexKeys.CHAT_TYPING)
                }

                speakers.size == LIMIT -> {
                    words.text(
                        LexKeys.LIVE_TYPING_PAIR,
                        "first" to speakers.first().name,
                        "second" to speakers.last().name,
                    )
                }

                else -> {
                    words.text(LexKeys.LIVE_TYPING_ONE, "name" to speakers.first().name)
                }
            }
        current.value = TypingFrame(speakers, subtitle)
    }
}
