package studio.script.model

/**
 * The two words of a title's language that make a number a count of viewers and make symbols a reaction.
 * The compiler asks whether a line states one, the engine what it states: both by this one rule.
 */
public data class StreamWords(
    val viewers: String = "watching",
    val chat: String = "chat",
) {
    private val count = Regex("""(?i)$NUMBER_STARTS($THOUSANDS|$LAKHS|\d+)\s+${Regex.escape(viewers)}$WORD_ENDS""")
    private val reaction = Regex("""(?i)$WORD_STARTS${Regex.escape(chat)}$WORD_ENDS.*?($SYMBOLS)""")

    /** The number that [text] puts before the word for viewers, the last one if there are several. A time of day is none. */
    public fun countIn(text: String): Long? =
        count
            .findAll(text)
            .lastOrNull()
            ?.groupValues
            ?.last()
            ?.filter(Char::isDigit)
            ?.toLongOrNull()

    /** The symbols that [text] puts after the word for the chat, with or without quotation marks. */
    public fun symbolsIn(text: String): String? =
        reaction
            .find(text)
            ?.groupValues
            ?.last()
            ?.trim()

    private companion object {
        // A vowel sign is a part of its word.
        const val WORD_STARTS = """(?<![\p{L}\p{M}\p{N}])"""
        const val WORD_ENDS = """(?![\p{L}\p{M}\p{N}])"""
        const val GROUPED = """[.,\u00A0\u202F]"""
        const val NUMBER_STARTS = """(?<!\d)(?<!\d[.,:\u00A0\u202F])"""
        const val THOUSANDS = """\d{1,3}(?:$GROUPED\d{3})+"""
        const val LAKHS = """\d{1,2}(?:$GROUPED\d{2})+$GROUPED\d{3}"""
        const val SYMBOLS = """\p{So}[\p{So}\p{Sk}\p{Mn}\p{Cf}\s]*"""
    }
}
