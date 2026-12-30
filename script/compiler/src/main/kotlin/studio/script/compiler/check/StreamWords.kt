package studio.script.compiler.check

import studio.kernel.Lexicon
import studio.script.model.words.P63Words

/**
 * The words of a title's language that make a number a count of viewers and make symbols a reaction. The [viewers] are what the
 * phone itself says behind its number, so the script may say it too.
 */
internal class StreamWords(
    val viewers: List<String> = listOf(WATCHING),
    chat: List<String> = listOf("chat", "चैट"),
) {
    private val count = Regex("""(?i)$NUMBER_STARTS($NUMBER)\s+(?:$PEOPLE\s+)?${viewers.anyOf()}$WORD_ENDS""")
    private val reaction = Regex("""(?i)$WORD_STARTS${chat.anyOf()}$WORD_ENDS.*?($SYMBOLS)""")

    /** The number that [text] puts before the word for viewers, the last one if there are several. A time of day is none. */
    fun countIn(text: String): Long? = count.findAll(text).lastOrNull()?.number()

    /** The symbols that [text] puts after the word for the chat, with or without quotation marks. */
    fun symbolsIn(text: String): String? =
        reaction
            .find(text)
            ?.groupValues
            ?.last()
            ?.trim()

    companion object {
        private const val WATCHING = "watching"
        private const val PEOPLE = "(?:people|log|लोग)"

        // A vowel sign is a part of its word.
        private const val WORD_STARTS = """(?<![\p{L}\p{M}\p{N}])"""
        private const val WORD_ENDS = """(?![\p{L}\p{M}\p{N}])"""
        private const val GROUPED = """[.,\u00A0\u202F]"""
        private const val NUMBER_STARTS = """(?<!\p{Nd})(?<!\p{Nd}[.,:\u00A0\u202F])"""
        private const val THOUSANDS = """\p{Nd}{1,3}(?:$GROUPED\p{Nd}{3})+"""
        private const val LAKHS = """\p{Nd}{1,2}(?:$GROUPED\p{Nd}{2})+$GROUPED\p{Nd}{3}"""
        private const val NUMBER = """$THOUSANDS|$LAKHS|\p{Nd}+"""
        private const val SYMBOLS = """\p{So}[\p{So}\p{Sk}\p{Mn}\p{Cf}\s]*"""
        private val alone = Regex("""^($NUMBER)\s+\p{L}""")

        /** As the phone says it in the [words] of this title. The English word is understood everywhere. */
        fun of(words: Lexicon): StreamWords {
            val many = words.text(P63Words.STREAM_WATCHING_COUNT, "count" to "").trim()
            val one =
                words
                    .text(P63Words.STREAM_WATCHING_ONE)
                    .trim()
                    .removePrefix("1")
                    .trim()
            return StreamWords(listOf(many, one, WATCHING).filter(String::isNotEmpty).distinct())
        }

        /** The number with which this part of a line begins, before a word that says nothing of viewers. */
        fun begins(part: String): Long? = alone.find(part)?.number()

        private fun MatchResult.number(): Long? = groupValues.last().filter(Char::isDigit).toLongOrNull()

        private fun List<String>.anyOf(): String =
            joinToString("|", "(?:", ")") { word -> word.split(' ').joinToString("""\s+""") { Regex.escape(it) } }
    }
}
