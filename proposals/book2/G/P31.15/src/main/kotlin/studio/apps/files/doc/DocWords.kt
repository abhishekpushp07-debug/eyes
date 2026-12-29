package studio.apps.files.doc

import studio.apps.files.scan.*
import studio.ui.phone.pick.WordPickerState

/** One shown page. The host retires the active picker on navigation or replacement. */
internal class DocWords(
    transcript: ScanLines,
    image: String?,
    development: Boolean,
    private val other: LineActions,
    private val eligible: (LineTarget) -> Attempt?,
    private val measure: (String) -> List<IntRange>,
    private val submit: (Attempt, LineTarget, String) -> Boolean,
    private val pin: (Mark) -> Boolean,
) : LineActions {
    /** Keep identity through redraws. Replace even on a retry of the same question. */
    class Attempt

    /** UTF-16 offsets disambiguate repeated runs without changing the submitted phrase. */
    data class Mark(val line: LineTarget, val offsets: IntRange, val words: String)

    val page = ScanPage(transcript, image, development, this)
    private var active: Picker? = null
    val picker: Picker? get() = active?.takeIf { it.current() }

    override fun available(target: LineTarget): Set<LineAction> {
        val source = page.transcript.lookup(target) ?: return emptySet()
        val actions = other.available(target) - LineAction.MARK_WORDS
        return if (source.words.isNotBlank() && eligible(target) != null) actions + LineAction.MARK_WORDS else actions
    }

    override fun dispatch(target: LineTarget, action: LineAction): Boolean {
        if (target != page.selected || action !in available(target)) return false
        if (action != LineAction.MARK_WORDS) return other.dispatch(target, action)
        dismiss()
        val attempt = eligible(target) ?: return false
        val source = page.transcript.lookup(target) ?: return false
        val text = source.words
        val spans = buildList { addAll(measure(text)) }
        if (spans.isEmpty()) return false
        var next = 0
        for (span in spans) {
            if (span.isEmpty() || span.first < next || span.last > text.lastIndex) return false
            if (text.substring(next, span.first).any(Char::isLetterOrDigit) || text.substring(span).isBlank()) return false
            next = span.last + 1
        }
        if (text.substring(next).any(Char::isLetterOrDigit)) return false
        if (target != page.selected || eligible(target) !== attempt) return false
        active = Picker(source, attempt, spans)
        return true
    }

    fun dismiss() {
        active = null
    }

    /** Resolve only against the current visible transcript. A pin never answers a question. */
    fun reopen(mark: Mark): Boolean {
        val text = page.transcript.lookup(mark.line)?.words ?: return false
        if (mark.offsets.isEmpty() || mark.offsets.first < 0 || mark.offsets.last > text.lastIndex) return false
        if (mark.words.isBlank() || text.substring(mark.offsets) != mark.words) return false
        dismiss()
        return page.select(mark.line)
    }

    inner class Picker(
        private val source: ScanLine,
        private val attempt: Attempt,
        val spans: List<IntRange>,
    ) {
        val state = WordPickerState(spans.map { source.words.substring(it) })

        fun current(): Boolean {
            if (active !== this) return false
            if (page.selected != source.target || eligible(source.target) !== attempt) dismiss()
            return active === this
        }

        fun preview(): Mark? {
            if (!current()) return null
            val range = state.range ?: return null
            val offsets = spans[range.first].first..spans[range.last].last
            return Mark(source.target, offsets, source.words.substring(offsets))
        }

        fun outline(): Region? {
            if (page.image == null) return null
            val box = source.region ?: return null
            val offsets = preview()?.offsets ?: return null
            fun x(i: Int) = box.left + (box.right - box.left) * (i.toDouble() / source.words.length)
            return Region(x(offsets.first), box.top, x(offsets.last + 1), box.bottom)
        }

        fun confirm(shown: Mark): Boolean {
            if (preview() != shown) return false
            dismiss()
            return submit(attempt, shown.line, shown.words)
        }

        fun save(shown: Mark): Boolean {
            if (preview() != shown) return false
            dismiss()
            return pin(shown)
        }
    }
}
