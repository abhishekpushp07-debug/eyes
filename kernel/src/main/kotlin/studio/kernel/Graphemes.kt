package studio.kernel

import java.util.regex.Pattern

/**
 * One letter as a reader sees it. Java and the versions of Android do not agree whether consonants that a virama joins are
 * one cluster or two, so they are joined here, in the scripts where writing joins them, and every device counts alike.
 */
private val letterPattern: Pattern =
    Pattern.compile("""\X(?:(?<=[\x{94D}\x{9CD}\x{ACD}\x{B4D}\x{C4D}\x{D4D}]\x{200D}?)(?=\p{Lo})\X)*""")

/** Text boundaries are those of whole written letters, never UTF-16 offsets supplied by callers. */
public object Graphemes {
    public fun split(text: String): List<String> {
        val letters = letterPattern.matcher(text)
        return buildList { while (letters.find()) add(letters.group()) }
    }

    public fun count(text: String): Int {
        val clusters = letterPattern.matcher(text)
        var count = NONE
        while (clusters.find()) count++
        return count
    }

    public fun take(
        text: String,
        n: Int,
    ): String {
        if (n <= NONE) return ""
        if (n >= text.length) return text
        val clusters = letterPattern.matcher(text)
        repeat(n) {
            if (!clusters.find()) return text
        }
        return text.take(clusters.end())
    }

    public fun isEmojiOnly(text: String): Boolean {
        val clusters = letterPattern.matcher(text)
        var count = NONE
        while (clusters.find()) {
            count++
            if (count > MAX_LARGE_EMOJI || !isEmoji(text, clusters.start(), clusters.end())) return false
        }
        return count > NONE
    }

    private fun isEmoji(
        text: String,
        start: Int,
        end: Int,
    ): Boolean {
        val first = text.codePointAt(start)
        val next = start + Character.charCount(first)
        if (text[start] in "#*0123456789") {
            return text.startsWith("\u20e3", next) || text.startsWith("\ufe0f\u20e3", next)
        }
        if (first in regional) {
            return next < end && text.codePointAt(next) in regional && end == next + Character.charCount(first)
        }
        return first.isPictograph() && hasEmojiSuffix(text, next, end)
    }

    private fun hasEmojiSuffix(
        text: String,
        start: Int,
        end: Int,
    ): Boolean {
        var at = start
        var joined = false
        while (at < end) {
            val point = text.codePointAt(at)
            val valid = if (joined) point.isPictograph() else point.isDecoration()
            if (!valid) return false
            joined = point == JOINER
            at += Character.charCount(point)
        }
        return !joined
    }

    private fun Int.isPictograph(): Boolean =
        this > ASCII && this !in modifiers && EmojiTable.unicodeVersion(this) != null

    private fun Int.isDecoration(): Boolean = this == JOINER || this == EMOJI_STYLE || this in modifiers || this in tags

    private const val NONE = 0
    private const val MAX_LARGE_EMOJI = 3
    private const val ASCII = 0x7F
    private const val JOINER = 0x200D
    private const val EMOJI_STYLE = 0xFE0F
    private const val FIRST_REGIONAL = 0x1F1E6
    private const val LAST_REGIONAL = 0x1F1FF
    private const val FIRST_MODIFIER = 0x1F3FB
    private const val LAST_MODIFIER = 0x1F3FF
    private const val FIRST_TAG = 0xE0020
    private const val LAST_TAG = 0xE007F
    private val regional = FIRST_REGIONAL..LAST_REGIONAL
    private val modifiers = FIRST_MODIFIER..LAST_MODIFIER
    private val tags = FIRST_TAG..LAST_TAG
}
