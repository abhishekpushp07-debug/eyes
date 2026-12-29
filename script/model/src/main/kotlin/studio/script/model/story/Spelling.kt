package studio.script.model.story

import studio.kernel.Fold

/**
 * Words as somebody types them to look for them in a paper. [Fold] forgives capitals and accents, but in Devanagari it also drops the vowel
 * signs, and then a husband is found where a father stands. Here a vowel sign is a letter. The dot below and the kind of nasal sign stay
 * forgiven, because people type both ways.
 */
public object Spelling {
    public fun tokens(text: String): List<String> =
        Fold.tokens(text.filterNot { it in JOINERS }.map(::letter).joinToString(""))

    /** A sign borrows a letter of a script no story is written in, which [Fold] leaves as it is. */
    private fun letter(char: Char): Char =
        when (char) {
            DOT_BELOW -> char
            MOON_AND_DOT -> letter(DOT_ABOVE)
            in SIGNS -> if (char.isLetter()) char else BORROWED + (char - SIGNS.first)
            else -> char
        }

    private const val JOINERS = "\u200C\u200D"
    private const val MOON_AND_DOT = '\u0901'
    private const val DOT_ABOVE = '\u0902'
    private const val DOT_BELOW = '\u093C'
    private const val BORROWED = '\uA000'
    private val SIGNS = '\u0900'..'\u0963'
}
