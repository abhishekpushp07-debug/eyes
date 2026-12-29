package studio.surfaces

/** Retain one slot across replacement of a picker or an info page on the UI thread. */
internal class ReadingSemantics(
    private val startHere: String,
    private val endHere: String,
    private val useAsAnswer: String,
) {
    class Action(val label: String, val perform: () -> Boolean)
    class Row(val label: String, val value: String?, val actions: List<Action>)
    class Page(
        val rows: List<Row>,
        val selection: String?,
        val answer: Action?,
        val dismiss: () -> Unit,
    )

    private var active: Binding? = null

    private inner class Binding(val current: () -> Boolean) {
        private var pressed = false

        init {
            active = this
        }

        fun dismiss() {
            if (active === this) active = null
        }

        fun action(label: String, perform: () -> Boolean) = Action(label) {
            if (active !== this || pressed) return@Action false
            // A check may synchronously replace the page or invoke a sibling action.
            pressed = true
            if (!current() || active !== this) return@Action false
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
            Row(token, null, listOf(begin, finish))
        }
        val answer = selection?.let { text -> binding.action(useAsAnswer) { confirm(text) } }
        return Page(rows, selection, answer, binding::dismiss)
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
        return Page(fields.map { (label, value) -> Row(label, value, actions) }, null, answer, binding::dismiss)
    }
}
