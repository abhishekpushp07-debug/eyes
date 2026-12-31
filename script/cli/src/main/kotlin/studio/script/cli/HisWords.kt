package studio.script.cli

import java.text.Normalizer

/** What somebody handed in, found again wherever it was copied to, in pieces of a few words if it was cut. */
internal class HisWords(
    said: List<String>,
) {
    private val pieces =
        said.map { it.bare().split(' ') }.flatMapTo(mutableSetOf()) { words ->
            words.windowed(PIECE).ifEmpty { listOf(words) }.map { it.joinToString(" ") }
        } - ""

    fun areIn(text: String): Boolean = " ${text.bare()} ".let { all -> pieces.any { " $it " in all } }

    /** Only words and pictures. Quotation marks, line breaks and `&amp;` are others in every place he is copied to. */
    private fun String.bare(): String =
        Normalizer
            .normalize(replace(CODED) { it.plain() }, Normalizer.Form.NFC)
            .lowercase()
            .replace(BETWEEN, " ")
            .trim()

    private fun MatchResult.plain(): String {
        val (ten, page, json) = destructured
        val sign = ten.toIntOrNull() ?: (page + json).toIntOrNull(HEX)
        return sign?.takeIf(Character::isValidCodePoint)?.let(Character::toString) ?: " "
    }

    private companion object {
        /** So many words after one another are his, and seldom anybody else's. */
        const val PIECE = 5
        const val HEX = 16
        val CODED =
            Regex(
                """&#(\d+);|&#x([\da-fA-F]+);|\\u([\da-fA-F]{4})|\\[nrt]|&(?:amp|lt|gt|quot|apos|nbsp);|<br\b[^<>]*>""",
            )
        val BETWEEN = Regex("[^\\p{L}\\p{M}\\p{N}\\p{So}]+")
    }
}
