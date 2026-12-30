package studio.ui.phone.notify

import androidx.compose.runtime.Immutable
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.Graphemes

private const val INITIAL = 1
private const val START = 0

@Immutable
internal data class AppNotice(
    val app: AppId,
    val label: String,
    val text: String,
    val icon: AssetId? = null,
) {
    val letter: String get() = Graphemes.take(label.trim().ifBlank { app.value }, INITIAL)
    val lines: List<String> get() = AppNotices.lines(text)
}

private const val BETWEEN = " · "
private const val LINES = 2

internal object AppNotices {
    /** What stands before the first dot is the heading and has the first line. Otherwise a quotation gets its own. */
    fun lines(text: String): List<String> {
        val parts = text.split(BETWEEN, limit = LINES).map(String::trim).filter(String::isNotEmpty)
        return if (BETWEEN in text) parts else quotedLines(text)
    }

    fun quotedLines(text: String): List<String> =
        buildList {
            var offset = START
            while (offset < text.length) {
                val open = text.indexOfAny(charArrayOf('"', '“'), offset)
                if (open < START) break
                val close = text.indexOf(if (text[open] == '"') '"' else '”', open.inc())
                if (close < START) break
                text
                    .substring(offset, open)
                    .trim()
                    .takeIf { it.isNotEmpty() }
                    ?.let(::add)
                add(text.substring(open, close.inc()))
                offset = close.inc()
            }
            text
                .substring(offset)
                .trim()
                .takeIf { it.isNotEmpty() }
                ?.let(::add)
        }
}
