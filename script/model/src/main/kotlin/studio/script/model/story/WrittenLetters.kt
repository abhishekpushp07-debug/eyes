package studio.script.model.story

import studio.kernel.Graphemes

/**
 * A text in the letters a reader sees: a vowel sign belongs to its consonant, and consonants that are joined are one letter.
 * Java and the versions of Android do not agree on joined ones, and what is counted here is counted in the compiler and on
 * the phone. So they are joined by one rule of ours.
 */
public object WrittenLetters {
    public fun of(text: String): List<String> {
        val letters = mutableListOf<String>()
        var rest = text
        while (rest.isNotEmpty()) {
            val next = Graphemes.take(rest, ONE)
            rest = rest.drop(next.length)
            if (next.first().isLetter() && letters.lastOrNull()?.joins() == true) {
                letters[letters.lastIndex] += next
            } else {
                letters += next
            }
        }
        return letters
    }

    private fun String.joins() = trimEnd(JOINER).lastOrNull()?.let { it in KILLERS } == true

    private const val ONE = 1
    private const val JOINER = '\u200D'

    /** The sign that takes a consonant its vowel, in the scripts where that joins it to the next. */
    private const val KILLERS = "\u094D\u09CD\u0ACD\u0B4D\u0C4D\u0D4D"
}
