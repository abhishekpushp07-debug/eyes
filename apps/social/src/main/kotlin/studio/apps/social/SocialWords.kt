package studio.apps.social

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import studio.kernel.Lexicon
import studio.script.model.words.P63Words
import studio.ui.kit.Studio

private const val ONE = 1L
private const val GAP = " "
private const val STOPS = ".!?…।"

/** Everything the app says itself, in the language of the title. Each screen adds its own sentences beside its data. */
@Stable
internal class SocialWords(
    private val lexicon: Lexicon,
) {
    operator fun get(
        key: String,
        vararg args: Pair<String, String>,
    ): String = lexicon.text(key, *args)

    fun counted(
        count: Long,
        one: String,
        many: String,
    ): String = if (count == ONE) lexicon.text(one) else lexicon.text(many, "count" to count.toString())

    /** Two facts of one line. */
    fun joined(
        left: String,
        right: String,
    ): String = lexicon.text(P63Words.JOIN, "left" to left, "right" to right)

    /** Two sentences for the ear. What a person wrote may bring its own full stop. */
    fun spoken(
        left: String,
        right: String,
    ): String {
        if (left.last() in STOPS) return left + GAP + right
        return lexicon.text(P63Words.A11Y_JOIN, "left" to left, "right" to right)
    }
}

@Composable
internal fun rememberWords(): SocialWords {
    val lexicon = Studio.lexicon
    return remember(lexicon) { SocialWords(lexicon) }
}
