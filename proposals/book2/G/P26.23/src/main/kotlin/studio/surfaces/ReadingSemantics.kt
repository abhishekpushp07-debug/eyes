package studio.surfaces

import java.util.Collections.unmodifiableList

/** Retain one slot across replacement of a picker or an info page on the UI thread. */
internal class ReadingSemantics(
    private val startHere: String,
    private val endHere: String,
    private val useAsAnswer: String,
) {
    class Action(val label: String, val perform: () -> Boolean)
    class Row(val label: String, val value: String?, val actions: List<Action>)
    class Page(
        private val items: List<Row>,
        private val selected: String?,
        private val button: Action?,
        private val live: () -> Boolean,
        val dismiss: () -> Unit,
    ) {
        val rows get() = if (live()) items else emptyList()
        val selection get() = if (live()) selected else null
        val answer get() = if (live()) button else null
    }

    private var active: Binding? = null

    private inner class Binding(val current: () -> Boolean) {
        private var checking = false

        init {
            active = this
        }

        fun dismiss() {
            if (active === this) active = null
        }

        // Recheck at announcement time. A lookup can replace the page or invoke another action.
        fun live(): Boolean {
            if (active !== this || checking) return false
            checking = true
            var valid = false
            try {
                valid = current() && active === this
                return valid
            } finally {
                checking = false
                if (!valid) dismiss()
            }
        }

        fun action(label: String, perform: () -> Boolean) = Action(label) {
            if (!live()) return@Action false
            dismiss()
            perform()
        }
    }

    /** Snapshot the displayed tokens and exact selection. Rebind on every edit, including a touch edit. */
    fun words(
        tokens: List<String>,
        selection: String?,
        current: () -> Boolean,
        start: (Int) -> Boolean,
        end: (Int) -> Boolean,
        confirm: (String) -> Boolean,
    ): Page {
        val binding = Binding(current)
        val rows = tokens.mapIndexed { index, token ->
            val begin = binding.action(startHere) { start(index) }
            val finish = binding.action(endHere) { end(index) }
            Row(token, null, unmodifiableList(listOf(begin, finish)))
        }
        val answer = selection?.let { text -> binding.action(useAsAnswer) { confirm(text) } }
        return Page(unmodifiableList(rows), selection, answer, binding::live, binding::dismiss)
    }

    /** A plain notice has no value. All visible fields share the page's optional confirmation. */
    fun info(
        fields: List<Pair<String, String?>>,
        current: () -> Boolean,
        confirm: (() -> Boolean)? = null,
    ): Page {
        val binding = Binding(current)
        val answer = confirm?.let { binding.action(useAsAnswer, it) }
        val actions = listOfNotNull(answer)
        val rows = fields.map { (label, value) -> Row(label, value, actions) }
        return Page(rows, null, answer, binding::live, binding::dismiss)
    }
}
