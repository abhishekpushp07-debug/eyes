package studio.apps.chat.composer

import androidx.compose.runtime.Immutable
import studio.kernel.Graphemes

/** Read-only projection of an already authorised composing selector. No editable buffer or keyboard connection. */
internal sealed interface ComposerState {
    data object Idle : ComposerState

    data class Composing(
        val text: String,
        val typed: Int,
    ) : ComposerState

    data class Ready(
        val text: String,
    ) : ComposerState

    data class Ghost(
        val visible: String,
        val announcement: String?,
    ) : ComposerState
}

@Immutable
internal data class ComposerWords(
    val placeholder: String,
    val send: String,
    val finish: String,
    val message: (String) -> String,
)

internal data class ComposerField(
    val visible: String,
    val spoken: String,
    val caret: Boolean,
    val button: String,
    val enabled: Boolean,
)

internal fun ComposerState.field(words: ComposerWords): ComposerField =
    when (this) {
        ComposerState.Idle -> {
            ComposerField(words.placeholder, words.placeholder, false, words.send, false)
        }

        is ComposerState.Composing -> {
            ComposerField(Graphemes.take(text, typed), words.message(text), true, words.finish, true)
        }

        is ComposerState.Ready -> {
            ComposerField(text, words.message(text), false, words.send, true)
        }

        is ComposerState.Ghost -> {
            ComposerField(visible, announcement.orEmpty(), visible.isNotEmpty(), words.send, false)
        }
    }
