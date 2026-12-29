package studio.ui.phone.pick

import studio.kernel.Fold
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Phrase
import studio.script.model.ir.Target

/** One UI-thread writer. Its lifetime extends past any individual picker, press or screen. */
internal class WordConfirmation(
    private val current: () -> Source?,
    private val dispatch: (Child, Attempt, Phrase) -> Unit,
) {
    class Attempt(val playback: Long, val question: Int) {
        var committed = false
            private set

        fun retire() {
            committed = true
        }
    }

    /** Retain across redraws. Replace on any new attempt, item occurrence or publication. */
    class Source(val attempt: Attempt, val item: Target, val text: String)

    class Child(val attempt: Attempt)

    private var active: Selection? = null
    private var dispatching = false
    private var result: Boolean? = null
    var outstanding: Child? = null
        private set

    /** The measured layout supplies every word's inclusive UTF-16 offsets in reading order. */
    fun open(source: Source, offsets: List<IntRange>): Selection? {
        if (outstanding != null || dispatching || source.attempt.committed) return null
        val previous = active
        if (current() !== source || active !== previous || outstanding != null) return null
        val text = source.text
        when (val item = source.item) {
            is Target.Message -> if (item.fragment != Fold.normalize(text)) return null
            is Target.Line -> if (item.number < 1) return null
            is LogRowTarget -> if (item.number < 1) return null
            else -> return null
        }
        val spans = offsets.toList()
        val tokens = Fold.tokens(text)
        if (spans.isEmpty() || spans.size != tokens.size) return null
        var start = 0
        for ((index, span) in spans.withIndex()) {
            if (span.isEmpty() || span.first < start || span.last > text.lastIndex) return null
            if (Fold.normalize(text.substring(span)) != tokens[index]) return null
            start = span.last + 1
        }
        val selection = Selection(source, spans)
        if (active !== previous || outstanding != null) return null
        active = selection
        return selection.takeIf { it.live() }
    }

    fun dismiss() {
        active = null
    }

    inner class Selection(private val source: Source, private val spans: List<IntRange>) {
        val state = WordPickerState(spans.map { source.text.substring(it) })

        internal fun live(): Boolean {
            if (active !== this) return false
            val eligible = current() === source && !source.attempt.committed
            if (active !== this) return false
            if (!eligible) dismiss()
            return eligible
        }

        fun preview(): Preview? {
            val marked = state.range ?: return null
            if (!live() || state.range !== marked) return null
            return Preview(marked)
        }

        /** Even reselecting the very same word creates a different range instance. */
        inner class Preview(private val marked: IntRange) {
            val text: String?
                get() {
                    if (state.range !== marked || !live() || state.range !== marked) return null
                    return source.text.substring(spans[marked.first].first, spans[marked.last].last + 1)
                }

            fun press(): Boolean = press { true }

            /** Read the host's local mount after the final authority callback, without invoking it again. */
            fun press(mounted: () -> Boolean): Boolean {
                val words = text ?: return false
                if (!mounted() || active !== this@Selection || state.range !== marked || source.attempt.committed) {
                    return false
                }
                val phrase = Phrase(source.item, words)
                val child = Child(source.attempt)
                outstanding = child
                dismiss()
                dispatching = true
                try {
                    dispatch(child, source.attempt, phrase)
                } finally {
                    dispatching = false
                }
                return true
            }
        }
    }

    fun terminal(child: Child, committed: Boolean): Boolean {
        if (child !== outstanding || result != null) return false
        if (committed) child.attempt.retire()
        result = committed
        return true
    }

    fun acknowledge(child: Child, committed: Boolean): Boolean {
        if (child !== outstanding || result != committed) return false
        outstanding = null
        result = null
        return true
    }
}
