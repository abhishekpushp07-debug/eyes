package studio.kernel

import java.text.Normalizer
import java.util.Locale
import java.util.regex.Pattern

/** One extended grapheme, including regional pairs, modifiers and joined emoji. */
internal val graphemePattern: Pattern = Pattern.compile("""\X""")

/** Search keys. Punctuation separates words except for names and digit-delimited times. */
public object Fold {
    public fun normalize(text: String): String {
        // Decompose first so even compatibility forms such as 𝐀 are lower-cased.
        val source = Normalizer.normalize(text, Normalizer.Form.NFKD).lowercase(Locale.ROOT)
        val result = StringBuilder(source.length)
        val cluster = graphemePattern.matcher(source)
        var boundary = false
        var at = source.indices.first
        while (at < source.length) {
            val point = source.codePointAt(at)
            val next = at + Character.charCount(point)
            when {
                source.startsEmoji(at, point) -> {
                    cluster.region(at, source.length).lookingAt()
                    result.separate(true)
                    result.append(source, at, cluster.end())
                    boundary = true
                    at = cluster.end()
                    continue
                }

                point.isWord() -> {
                    result.separate(boundary)
                    result.appendCodePoint(point)
                    boundary = false
                }

                source.inTime(at, result, boundary) -> {
                    result.append(':')
                }

                !point.isMark() -> {
                    boundary = !source.inWord(at, result, boundary)
                }
            }
            at = next
        }
        return result.toString()
    }

    public fun tokens(text: String): List<String> {
        val folded = normalize(text)
        return if (folded.isEmpty()) emptyList() else folded.split(' ')
    }

    /**
     * What the player marks stands on his screen, so only capitals and spaces are levelled. A vowel sign or a currency sign
     * makes another word of it. [normalize] drops such signs and is for typed search.
     */
    public fun asItStands(text: String): String =
        Normalizer
            .normalize(text, Normalizer.Form.NFC)
            .lowercase(Locale.ROOT)
            .trim()
            .replace(spaces, " ")

    private val spaces = Regex("\\s+")

    private fun String.inWord(
        at: Int,
        result: StringBuilder,
        boundary: Boolean,
    ): Boolean =
        !boundary && this[at] in "'‘’ʼ" &&
            result.isNotEmpty() &&
            Character.isLetterOrDigit(result.codePointBefore(result.length)) &&
            at < lastIndex && Character.isLetterOrDigit(codePointAt(at.inc()))

    private fun String.inTime(
        at: Int,
        result: StringBuilder,
        boundary: Boolean,
    ): Boolean =
        !boundary && this[at] in ".:" &&
            result.isNotEmpty() &&
            Character.isDigit(result.codePointBefore(result.length)) &&
            at < lastIndex && Character.isDigit(codePointAt(at.inc()))

    private fun StringBuilder.separate(boundary: Boolean) {
        if (boundary && isNotEmpty()) append(' ')
    }

    private fun Int.isWord(): Boolean = this != 'ʼ'.code && Character.isLetterOrDigit(this)

    private fun Int.isMark(): Boolean =
        when (Character.getType(this).toByte()) {
            Character.NON_SPACING_MARK, Character.ENCLOSING_MARK, Character.COMBINING_SPACING_MARK -> true
            else -> false
        }

    private fun String.startsEmoji(
        at: Int,
        point: Int,
    ): Boolean =
        when {
            // Includes emoji newer than the host JVM.
            point in FIRST_PICTOGRAPH..LAST_PICTOGRAPH -> true

            Character.getType(point).toByte() == Character.OTHER_SYMBOL -> true

            this[at] in "#*0123456789" -> startsWith("\u20e3", at.inc()) || startsWith("\ufe0f\u20e3", at.inc())

            else -> false
        }

    private const val FIRST_PICTOGRAPH = 0x1F000
    private const val LAST_PICTOGRAPH = 0x1FAFF
}
