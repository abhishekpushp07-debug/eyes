package studio.apps.files.doc

import studio.apps.files.scan.*
import studio.kernel.AssetId
import studio.kernel.Fold
import studio.script.model.ir.Target
import studio.ui.phone.pick.WordConfirmation
import studio.ui.phone.pick.WordConfirmation.Source
import java.util.regex.Pattern

private val graphemes = Pattern.compile("""\X""")

/** Bind one shown page to the session's single word writer. */
internal class DocWords(
    private val file: AssetId,
    transcript: ScanLines,
    image: String?,
    development: Boolean,
    private val other: LineActions,
    private val writer: WordConfirmation,
    private val eligible: (LineTarget) -> Source?,
    private val measure: (String) -> List<IntRange>,
    private val pin: (Mark) -> Boolean,
) : LineActions {
    /** Pins retain both addresses and the exact UTF-16 slice, never a live selection or attempt. */
    data class Mark(val file: AssetId, val line: LineTarget, val offsets: IntRange, val words: String)

    val page = ScanPage(transcript, image, development, this)
    private var active: Picker? = null
    val picker: Picker? get() = active?.takeIf { it.current() }

    private fun source(line: ScanLine): Source? {
        if (writer.outstanding != null || line.words.isBlank()) return null
        val current = eligible(line.target) ?: return null
        val item = current.item as? Target.Line ?: return null
        if (item.file != file || item.number != line.target.line || current.text != line.words) return null
        return current.takeUnless { it.attempt.committed || writer.outstanding != null }
    }

    override fun available(target: LineTarget): Set<LineAction> {
        val line = page.transcript.lookup(target) ?: return emptySet()
        val actions = other.available(target) - LineAction.MARK_WORDS
        return if (source(line) != null) actions + LineAction.MARK_WORDS else actions
    }

    /** UTF-16 offsets address source slices. Only complete graphemes occupy columns on a scan. */
    private fun measured(text: String): Pair<List<IntRange>, IntArray>? {
        val spans = measure(text).toList()
        val columns = IntArray(text.length + 1) { -1 }
        columns[0] = 0
        val clusters = graphemes.matcher(text)
        while (clusters.find()) columns[clusters.end()] = columns[clusters.start()] + 1
        var start = 0
        for (span in spans) {
            if (span.isEmpty() || span.first < start || span.last > text.lastIndex) return null
            if (columns[span.first] < 0 || columns[span.last + 1] < 0) return null
            start = span.last + 1
        }
        return spans to columns
    }

    override fun dispatch(target: LineTarget, action: LineAction): Boolean {
        if (target != page.selected) return false
        if (action != LineAction.MARK_WORDS) return action in available(target) && other.dispatch(target, action)
        val line = page.transcript.lookup(target) ?: return false
        val before = active
        val shown = source(line) ?: return false
        val (spans, columns) = measured(line.words) ?: return false
        if (source(line) !== shown || page.selected != target || active !== before) return false
        val selection = writer.open(shown, spans) ?: return false
        val next = Picker(line, shown, spans, columns, selection)
        active = next
        return next.current()
    }

    fun dismiss() {
        val old = active ?: return
        active = null
        if (old.selection.live()) writer.dismiss()
    }

    /** Resolve only against the current visible transcript. A pin never answers a question. */
    fun reopen(mark: Mark): Boolean {
        if (mark.file != file) return false
        val text = page.transcript.lookup(mark.line)?.words ?: return false
        if (mark.offsets.isEmpty() || mark.offsets.first < 0 || mark.offsets.last > text.lastIndex) return false
        if (mark.words.isBlank() || text.substring(mark.offsets) != mark.words) return false
        val before = active
        val selected = page.selected
        val spans = measured(text)?.first ?: return false
        if (spans.map { Fold.normalize(text.substring(it)) } != Fold.tokens(text)) return false
        if (spans.none { it.first == mark.offsets.first } || spans.none { it.last == mark.offsets.last }) return false
        if (active !== before || page.selected != selected) return false
        dismiss()
        if (active != null || page.selected != selected) return false
        return page.select(mark.line)
    }

    inner class Picker(
        private val line: ScanLine,
        private val shown: Source,
        private val spans: List<IntRange>,
        private val columns: IntArray,
        internal val selection: WordConfirmation.Selection,
    ) {
        val state get() = selection.state
        private var marked: IntRange? = null
        private var cached: Mark? = null

        fun current(): Boolean {
            if (active !== this) return false
            val live = source(line) === shown && selection.live() && page.selected == line.target
            if (active === this && !live) dismiss()
            return active === this
        }

        fun preview(): Mark? {
            val range = state.range ?: return null
            if (!current() || state.range !== range) return null
            if (marked !== range) {
                val offsets = spans[range.first].first..spans[range.last].last
                cached = Mark(file, line.target, offsets, line.words.substring(offsets))
                marked = range
            }
            return cached
        }

        fun outline(): Region? {
            if (page.image == null) return null
            val box = line.region ?: return null
            val offsets = preview()?.offsets ?: return null
            fun x(i: Int) = if (i == columns.lastIndex) box.right
                else box.left + (box.right - box.left) * (columns[i].toDouble() / columns.last())
            return Region(x(offsets.first), box.top, x(offsets.last + 1), box.bottom).takeIf { it.valid() }
        }

        fun confirm(mark: Mark): Boolean {
            val answer = selection.preview() ?: return false
            if (preview() !== mark) return false
            val sent = answer.press { active === this && page.selected == line.target }
            if (active === this && sent) active = null
            if (active === this && page.selected != line.target) dismiss()
            return sent
        }

        fun save(mark: Mark): Boolean {
            if (preview() !== mark) return false
            active = null
            writer.dismiss()
            return pin(mark)
        }
    }
}
