package studio.apps.chat.live

import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import studio.apps.chat.list.RowStyle
import studio.apps.chat.thread.HeaderState
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.Typing
import studio.kernel.ContactId
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.TypingProfile
import studio.script.model.ir.OpContext

private const val LIMIT = 2
private const val DIRECT_LIMIT = 1

internal data class TypingSpeaker(
    val id: ContactId,
    val name: String,
    val profile: TypingProfile,
)

internal fun Cast.typingSpeaker(id: ContactId): TypingSpeaker? =
    contacts
        .firstOrNull { it.id == id && it.kind == ContactKind.PERSON && it.typing.indicator }
        ?.let { TypingSpeaker(id, it.name, it.typing) }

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
@Stable
internal class TypingPresence(
    private val thread: ThreadId,
    val group: Boolean,
    private val words: Lexicon,
) {
    private val owner = OpContext.InThread(thread)
    private val current = mutableStateOf(TypingFrame(emptyList(), null))
    val frame: State<TypingFrame> get() = current
    val preview: State<Boolean> = derivedStateOf { current.value.active }

    /** Read only this conversation's live signal. A missing key stops the previous dots. */
    fun update(
        state: DirectorState,
        enabled: Boolean,
        speaker: (ContactId) -> TypingSpeaker?,
    ) {
        update(if (enabled) visibleTyping(state) else null, speaker)
    }

    fun update(
        typing: Typing?,
        speaker: (ContactId) -> TypingSpeaker?,
    ) {
        val active = typing?.takeIf { it.context == owner }
        val speakers =
            listOfNotNull(active?.contact, active?.second?.takeIf { group })
                .distinct()
                .mapNotNull { id -> speaker(id)?.takeIf { it.id == id } }
        update(thread, speakers, true)
    }

    fun visibleTyping(state: DirectorState): Typing? {
        if (state.gate != null || state.ending != null) return null
        if (state.locked || state.mode == DirectorMode.PAUSED || state.mode == DirectorMode.ENDED) return null
        return state.typing[owner]?.takeIf { it.context == owner }
    }

    /** An external frame may still contain an unknown caller. Rebuild its subtitle from the visible speaker. */
    fun visibleFrame(anonymous: Set<ContactId>): TypingFrame {
        val frame = current.value
        if (frame.speakers.none { it.id in anonymous }) return frame
        val visible = frame.speakers.filterNot { it.id in anonymous }
        return TypingFrame(visible, visible.singleOrNull()?.let(::description))
    }

    fun description(speaker: TypingSpeaker): String =
        if (group) words.text(LexKeys.LIVE_TYPING_ONE, "name" to speaker.name) else words.text(LexKeys.CHAT_TYPING)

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
                    .take(if (group) LIMIT else DIRECT_LIMIT)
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
                    description(speakers.first())
                }
            }
        current.value = TypingFrame(speakers, subtitle)
    }
}
