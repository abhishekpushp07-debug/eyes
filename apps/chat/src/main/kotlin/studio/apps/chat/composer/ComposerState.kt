package studio.apps.chat.composer

import androidx.compose.runtime.Immutable
import studio.kernel.Graphemes

/** Read-only projection of an already authorised composing selector. No editable buffer or keyboard connection. */
internal sealed interface ComposerState {
    data object Idle : ComposerState

    data class Composing(
        val text: String,
        val typed: Int,
        /** What is not typed yet stands there as well, pale, so nothing moves while the letters come. */
        val whole: Boolean = false,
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
    val button: String,
    /** What the button sends. Null while it sends nothing. */
    val sends: String? = null,
    val caret: Caret? = null,
) {
    val enabled: Boolean get() = sends != null
}

/** Behind it stand the pale words that are not typed yet. Null where none ever stand. */
internal data class Caret(
    val rest: String? = null,
)

internal fun ComposerState.field(words: ComposerWords): ComposerField =
    when (this) {
        ComposerState.Idle -> {
            ComposerField(words.placeholder, words.placeholder, words.send)
        }

        is ComposerState.Composing -> {
            val visible = Graphemes.take(text, typed)
            val rest = if (whole) text.substring(visible.length) else null
            ComposerField(visible, words.message(text), words.finish, text, Caret(rest))
        }

        is ComposerState.Ready -> {
            ComposerField(text, words.message(text), words.send, text)
        }

        is ComposerState.Ghost -> {
            val caret = Caret().takeIf { visible.isNotEmpty() }
            ComposerField(visible, announcement.orEmpty(), words.send, caret = caret)
        }
    }
