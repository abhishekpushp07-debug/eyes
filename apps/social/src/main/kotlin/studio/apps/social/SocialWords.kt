package studio.apps.social

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import studio.kernel.Lexicon
import studio.script.model.words.P63Words
import studio.ui.kit.Studio

private const val ONE = 1L
private const val END = 1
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
    ): String = if (count == ONE) lexicon.text(one) else lexicon.text(many, "count" to grouped(count))

    /** As this language parts a long number: the title's own example of one shows the sign and how many digits stand between two. */
    private fun grouped(count: Long): String {
        val digits = count.toString()
        val example = lexicon.text(P63Words.NUMBER)
        val sign = example.find { !it.isDigit() }?.toString() ?: return digits
        val parts = example.split(sign)
        val last = parts.last().length
        val head = digits.dropLast(last)
        if ("" in parts || head.isEmpty()) return digits
        // The first group of an example may be a short one, so it says nothing.
        val above =
            parts
                .drop(END)
                .dropLast(END)
                .lastOrNull()
                ?.length ?: last
        val groups =
            head
                .reversed()
                .chunked(above)
                .map(String::reversed)
                .reversed()
        return (groups + digits.takeLast(last)).joinToString(sign)
    }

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
