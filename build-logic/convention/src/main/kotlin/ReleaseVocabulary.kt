import org.gradle.api.GradleException

/**
 * The words of a title that no release may hold outside a pack. They are searched as plain letters and not as whole words:
 * in a DEX file the byte before a text is its length, and that can be a letter too. So an honest longer word is found as
 * well. Only a place inside a whole word of [harmless] passes, and such a word has to hold a word of [seed].
 */
internal class ReleaseVocabulary(
    val seed: List<String>,
    private val harmless: Set<String>,
) {
    init {
        for (word in harmless) {
            val longer = word.all(Char::isLetter) && word !in seed && seed.any(word::contains)
            if (!longer) throw GradleException("Harmless word '$word' is no longer word around a forbidden one")
        }
    }

    fun isIn(bytes: ByteArray): Boolean =
        isIn(bytes.toString(Charsets.UTF_8)) { it } || isIn(bytes.toString(Charsets.ISO_8859_1)) { it.utf16AsBytes() }

    private fun isIn(
        text: String,
        written: (String) -> String,
    ): Boolean {
        val honest = harmless.map(written)
        return seed.map(written).any { word ->
            text.places(word).any { at -> honest.none { it.surrounds(word, text, at) } }
        }
    }

    private fun String.surrounds(
        word: String,
        text: String,
        at: Int,
    ): Boolean = places(word).any { inside -> text.regionMatches(at - inside, this, START, length, ignoreCase = true) }

    private fun String.places(word: String): Sequence<Int> {
        val next = { from: Int -> indexOf(word, from, ignoreCase = true).takeIf { it >= START } }
        return generateSequence(next(START)) { next(it.inc()) }
    }
}

private const val START = 0

private fun String.utf16AsBytes(): String = toByteArray(Charsets.UTF_16LE).toString(Charsets.ISO_8859_1)
