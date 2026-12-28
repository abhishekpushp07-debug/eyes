package studio.apps.chat

/** UI-thread semantics for one deadline occurrence. Wording comes from the host lexicon. */
internal class MessengersA11y(
    private val totalMs: Long,
    optionLabels: List<String>,
    passLabel: String,
    private val speech: Speech,
    private val resolve: (Decision) -> Unit,
) {
    data class Speech(val openingWithCloseTime: String, val half: String, val lastFifth: String)

    sealed interface Decision {
        data class Choose(val index: Int) : Decision
        data object Timeout : Decision
    }

    class Action(val label: String, val invoke: () -> Boolean)

    private var live = true
    private var next = 0
    private var remaining = totalMs

    init {
        require(totalMs >= 0)
    }

    val options = buildList {
        optionLabels.forEachIndexed { index, label ->
            add(Action(label) { live && remaining > 0 && finish(Decision.Choose(index)) })
        }
    }
    val letTimePass = Action(passLabel, ::onTimeout)

    /** The matching timer event and the explicit action enter the same timeout path. */
    fun onTimeout(): Boolean = finish(Decision.Timeout)

    private fun finish(decision: Decision): Boolean {
        if (!live) return false
        live = false
        resolve(decision)
        return true
    }

    /** Advance before delivery so a reentrant callback cannot repeat the same announcement. */
    fun progress(remainingMs: Long, announce: (String) -> Unit) {
        if (!live || remainingMs !in 0..remaining) return
        remaining = remainingMs
        while (live && remaining > 0) {
            val words = when (next) {
                0 -> speech.openingWithCloseTime
                1 -> if (remaining <= totalMs / 2) speech.half else return
                2 -> if (remaining <= totalMs / 5) speech.lastFifth else return
                else -> return
            }
            next++
            announce(words)
        }
    }

    /** Rebind the same wait once. The former view and all its retained gestures are retired. */
    fun rebind(resolve: (Decision) -> Unit): MessengersA11y? {
        if (!live) return null
        live = false
        return MessengersA11y(totalMs, options.map { it.label }, letTimePass.label, speech, resolve).also {
            it.next = next
            it.remaining = remaining
        }
    }

    enum class Tick { SENT, DELIVERED, READ }

    companion object {
        private val groups = Regex("""\p{Nd}+|[xX*•●…#]+""")

        /** Accept only the already masked display form. Never request the underlying number. */
        fun number(masked: String, hidden: String): String =
            groups.findAll(masked).joinToString(", ") { group ->
                if (group.value.first().isDigit()) group.value.toList().joinToString(" ") else hidden
            }

        fun closedPhoto(sender: String, unopened: (String) -> String, open: () -> Boolean) =
            Action(unopened(sender), open)

        fun tick(state: Tick, sent: String, delivered: String, read: String): String = when (state) {
            Tick.SENT -> sent
            Tick.DELIVERED -> delivered
            Tick.READ -> read
        }
    }
}
