package studio.script.model

/**
 * The two words of a title's language that make a number a count of viewers and make symbols a reaction.
 * The compiler asks whether a line states one, the engine what it states: both by this one rule.
 */
public data class StreamWords(
    val viewers: String = "watching",
    val chat: String = "chat",
) {
    private val count = Regex("""(?i)(?<!\d)(\d+(?:[.,\u00A0\u202F]\d{2,3})*)\s+${Regex.escape(viewers)}$WORD_ENDS""")
    private val reaction = Regex("""(?i)$WORD_STARTS${Regex.escape(chat)}$WORD_ENDS.*?($SYMBOLS)""")

    /** The number that [text] puts before the word for viewers. */
    public fun countIn(text: String): Long? =
        count
            .find(text)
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
        const val WORD_STARTS = """(?<![\p{L}\p{N}])"""
        const val WORD_ENDS = """(?![\p{L}\p{N}])"""
        const val SYMBOLS = """\p{So}[\p{So}\p{Sk}\p{Mn}\p{Cf}\s]*"""
    }
}
