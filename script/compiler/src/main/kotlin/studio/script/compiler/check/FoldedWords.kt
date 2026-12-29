package studio.script.compiler.check

import java.text.Normalizer

/**
 * Words as somebody remembers them: no case, no accents of Latin letters, no pictures, no stretched letters. Vowel signs
 * stay, or half of the words of an Indian script would fall together.
 */
internal fun foldedWords(text: String): List<String> {
    val plain = Normalizer.normalize(text, Normalizer.Form.NFKD).lowercase()
    val joined = inside.replace(silent.replace(plain, ""), "").replace(CANDRABINDU, ANUSVARA)
    return word.findAll(joined).map { stretched.replace(it.value.digits(), "$1") }.toList()
}

private fun String.digits(): String =
    if (all { it.code < ASCII }) {
        this
    } else {
        map { if (it.isDigit()) it.digitToInt().digitToChar() else it }.joinToString(
            "",
        )
    }

private const val ASCII = 128
private const val CANDRABINDU = '\u0901'
private const val ANUSVARA = '\u0902'

/** Accents of Latin, Greek and Cyrillic letters, the dot below of a borrowed letter, and joiners. */
private val silent = Regex("[\\u0300-\\u036F\\u093C\\u200B-\\u200D\\u2060\\uFE0E\\uFE0F]")

/** `don't` is one word, `9:30` is one hour. */
private val inside = Regex("(?<=\\p{L})['’ʼ](?=\\p{L})|(?<=\\p{Nd})[:.](?=\\p{Nd})")
private val word = Regex("[\\p{L}\\p{M}\\p{Nd}]+")
private val stretched = Regex("(\\p{L})\\1{2,}")
