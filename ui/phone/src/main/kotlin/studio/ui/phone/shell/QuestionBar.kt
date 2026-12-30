package studio.ui.phone.shell

import androidx.compose.runtime.Immutable

/** A locked shell must not expose even the accessibility label of the question. */
@Immutable
internal class QuestionBar private constructor(
    val headline: String,
    val spokenPrompt: String,
    val glyph: String,
    /** Something under it leads nowhere else, so it is not folded away until he does so himself. */
    val opens: Boolean,
) {
    companion object {
        fun visible(
            prompt: String?,
            glyph: String,
            locked: Boolean,
            opens: Boolean = false,
        ): QuestionBar? {
            if (locked || prompt.isNullOrBlank()) return null
            return QuestionBar(prompt.lineSequence().first { it.isNotBlank() }, prompt, glyph, opens)
        }
    }
}
