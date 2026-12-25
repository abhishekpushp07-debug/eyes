package studio.surfaces.search

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import studio.kernel.Fold
import java.text.Normalizer
import java.util.regex.Pattern
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.script.model.ir.Body

private val clusters = Pattern.compile("""\X""")
private const val FIRST = 0
private const val SINGLE = 1
private const val LAST_ASCII = '\u007f'

/** The index emits folded token ordinals. Spans must cover complete graphemes in the original text. */
internal fun matchedLine(
    source: String,
    positions: Set<Int>,
    accent: Color,
): AnnotatedString {
    if (positions.isEmpty()) return AnnotatedString(source)
    val cursor = AlignedTokens(Fold.tokens(source), positions)
    val matcher = clusters.matcher(source)
    while (matcher.find() && !cursor.finished) {
        val from = matcher.start()
        val to = matcher.end()
        cursor.cluster(source, from, to)
    }
    if (!cursor.finished) return AnnotatedString(source)
    val emphasis = SpanStyle(color = accent, fontWeight = FontWeight.SemiBold)
    return buildAnnotatedString {
        append(source)
        for (range in cursor.matches) addStyle(emphasis, range.first, range.last.inc())
    }
}

private class AlignedTokens(
    private val words: List<String>,
    private val wanted: Set<Int>,
) {
    val matches = mutableListOf<IntRange>()
    private var token = FIRST
    private var offset = FIRST
    private var start = FIRST
    val finished: Boolean get() = token >= words.size

    fun cluster(
        source: String,
        from: Int,
        to: Int,
    ) {
        if (to - from == SINGLE && source[from] <= LAST_ASCII && source[from].isLetterOrDigit()) {
            consume(source[from], from, to)
        } else {
            val cluster = Normalizer.normalize(source.substring(from, to), Normalizer.Form.NFKD)
            val folded = if (cluster == "." || cluster == ":") ":" else Fold.normalize(cluster)
            for (char in folded) consume(char, from, to)
        }
    }

    private fun consume(
        char: Char,
        from: Int,
        to: Int,
    ) {
        if (finished || !words[token][offset].equals(char, ignoreCase = true)) return
        if (offset == FIRST) start = from
        offset++
        if (offset == words[token].length) {
            if (token in wanted) matches.add(start until to)
            token++
            offset = FIRST
        }
    }
}

/** Never fall back from an empty caption to a transcript or document content. */
internal fun Body.displayText(): String =
    when (this) {
        is Body.Media -> caption
        is Body.Doc -> name
        is Body.Text -> text
        is Body.Forward -> what
    }

/** A time lookup can find media without a caption. Its generic label is for display only. */
internal fun Body.previewText(
    words: Lexicon,
    shown: String = displayText(),
): String {
    if (shown.isNotBlank() || this !is Body.Media) return shown
    val key =
        when (kind) {
            "voice" -> LexKeys.CHAT_VOICE
            "audio" -> LexKeys.CHAT_AUDIO
            "photo", "image" -> LexKeys.CHAT_PHOTO
            "video" -> LexKeys.CHAT_VIDEO
            else -> LexKeys.SEARCH_MEDIA
        }
    return words.text(key)
}
