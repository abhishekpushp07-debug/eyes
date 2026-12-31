package studio.script.compiler.check

import java.text.BreakIterator
import java.util.Collections
import java.util.Locale
import studio.kernel.Fold
import studio.script.model.ir.Document

/** Compiler diagnostics only. Never serialize excerpts into a player pack. */
internal object Transcription {
    data class Pin(val id: String, val description: String, val file: String? = null)
    data class Episode(val id: String, val pins: List<Pin>, val messages: List<String>)
    enum class Level { OK, NOTE, WARNING, ERROR }

    data class Row(
        val pin: String,
        val file: String,
        val found: List<String>,
        val missing: List<String>,
        val additions: List<String>,
        val actualLines: List<String>,
        val problem: String?,
        val level: Level,
    )

    data class Table(val episode: String, val rows: List<Row>) {
        val failed: Boolean get() = rows.any { it.level == Level.ERROR }
    }

    fun check(episode: Episode, files: Map<String, Document>, release: Boolean): Table {
        val passages = episode.pins.map { split(it.description) }
        val vocabulary = buildSet {
            episode.messages.forEach { addAll(Fold.tokens(it)) }
            passages.forEach { parts -> parts.forEach { addAll(Fold.tokens(it.text)) } }
        }
        val rows = episode.pins.mapIndexedNotNull { index, pin ->
            val file = pin.file ?: return@mapIndexedNotNull null
            val doc = files[file]?.takeIf { it.id == file }
            val lines = doc?.indexedLines().orEmpty().map { it.text }
            val words = lines.flatMap(Fold::tokens)
            val additions = (words.toSet() - vocabulary).toList()
            val found = mutableListOf<String>()
            val missing = mutableListOf<String>()
            var cursor = 0
            val parts = passages[index]
            for (part in parts) {
                if (!part.quoted) continue
                val phrase = Fold.tokens(part.text)
                val offset = if (phrase.isEmpty() || !part.closed) -1 else
                    Collections.indexOfSubList(words.subList(cursor, words.size), phrase)
                if (offset < 0) {
                    missing.add(part.text)
                } else {
                    cursor += offset + phrase.size
                    found.add(part.text)
                }
            }
            val issue = when {
                doc == null -> "missing file"
                parts.any { !it.closed } -> "unmatched quotation"
                found.isEmpty() && missing.isEmpty() -> "described, not quoted"
                else -> null
            }
            val level = when {
                doc == null || missing.isNotEmpty() || additions.isNotEmpty() ->
                    if (release) Level.ERROR else Level.WARNING
                issue != null -> Level.NOTE
                else -> Level.OK
            }
            Row(pin.id, file, found, missing, additions, if (missing.isEmpty()) emptyList() else lines, issue, level)
        }
        return Table(episode.id, rows)
    }

    data class Part(val text: String, val quoted: Boolean, val closed: Boolean = true)

    private val pairs = mapOf(
        '"' to '"', '“' to '”', '«' to '»', '‘' to '’', '\'' to '\'',
        '‹' to '›', '「' to '」', '『' to '』',
    )

    // Inspect the base letter without normalizing the spelling used in diagnostics.
    private fun String.baseBefore(index: Int): Int {
        var end = index
        while (end > 0) {
            val point = codePointBefore(end)
            when (Character.getType(point)) {
                Character.NON_SPACING_MARK.toInt(), Character.COMBINING_SPACING_MARK.toInt(),
                Character.ENCLOSING_MARK.toInt() -> end -= Character.charCount(point)
                else -> return point
            }
        }
        return -1
    }

    private fun String.afterWord(index: Int) = Character.isLetterOrDigit(baseBefore(index))

    private fun String.beforeWord(index: Int) =
        index + 1 < length && Character.isLetterOrDigit(codePointAt(index + 1))

    // These scripts can resume prose immediately after a quote, without a space.
    private fun joinsProse(point: Int): Boolean =
        when (Character.UnicodeScript.of(point)) {
            Character.UnicodeScript.HAN, Character.UnicodeScript.HIRAGANA, Character.UnicodeScript.KATAKANA -> true
            else -> false
        }

    private fun String.endsQuote(index: Int) = !beforeWord(index) || joinsProse(codePointAt(index + 1))

    // An attached opening mark can also be an apostrophe. Never borrow the next quote's closer.
    private fun String.hasClosingQuote(start: Int): Boolean {
        for (at in start + 1 until length) {
            val mark = this[at]
            if (mark == '’' && endsQuote(at)) return true
            if (mark in pairs && !(mark == '\'' && afterWord(at))) return false
        }
        return false
    }

    fun split(text: String): List<Part> = buildList {
        val sentences = BreakIterator.getSentenceInstance(Locale.ROOT)
        fun prose(value: String) {
            sentences.setText(value)
            var start = sentences.first()
            while (true) {
                val end = sentences.next()
                if (end == BreakIterator.DONE) break
                val sentence = value.substring(start, end).trim()
                if (sentence.isNotEmpty()) add(Part(sentence, false))
                start = end
            }
        }
        var start = 0
        var i = 0
        while (i < text.length) {
            val close = pairs[text[i]]
            if (close == null && (text[i] !in pairs.values || (text[i] == '’' && text.afterWord(i)))) {
                i++
                continue
            }
            val afterWord = text.afterWord(i)
            if (close == null) {
                prose(text.substring(start, i))
                add(Part(text[i].toString(), true, false))
                start = ++i
                continue
            }
            val insideWord = afterWord && text.beforeWord(i)
            val apostrophe = text[i] == '\'' && afterWord && !joinsProse(text.baseBefore(i))
            if (apostrophe || (text[i] == '‘' && insideWord && !text.hasClosingQuote(i))) {
                i++
                continue
            }
            prose(text.substring(start, i))
            start = ++i
            while (i < text.length) {
                if (text[i] == close && (close !in "'’" || text.endsQuote(i))) break
                i++
            }
            add(Part(text.substring(start, i), true, i < text.length))
            if (i < text.length) i++
            start = i
        }
        prose(text.substring(start))
    }
}
