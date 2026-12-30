package studio.ui.phone.lock

import studio.ui.phone.lock.MidEpisodeReturn.*

/** A single untimed case recap on the UI writer. Rebuild after any failed return or interruption. */
internal class CaseReturn private constructor(
    private val presenter: MidEpisodeReturn,
    private val revision: Any,
    private val expected: Exhibits,
    private val selected: () -> Any?,
) {
    data class Exhibits(val gathered: List<String>, val slots: List<String>)

    val recap = presenter.screen as Recap
    private var spent = false

    fun retire() {
        spent = true
        presenter.suspendPlay()
    }

    /** Consume the displayed dismissal before lookup. Never dispatch, queue or repeat an edit. */
    fun resume(shown: Recap, read: () -> Exhibits?): Playing? {
        if (spent || shown !== recap) return null
        spent = true
        if (selected() !== revision || presenter.screen !== recap) return null
        if (expected != read() || presenter.screen !== recap) return null
        if (selected() !== revision || !presenter.dismiss(recap)) return null
        return presenter.screen as Playing
    }

    companion object {
        /** Keys are the original file/pin identities for the saved ids, never today's tray positions. */
        fun capture(saved: Saved, keys: Map<Int, String>, revision: Any, selected: () -> Any?): CaseReturn? {
            if (saved.scene != null || saved.windows != Windows() || selected() !== revision) return null
            val original = saved.question ?: return null
            val question = Question(original.gathered.toList(), original.placed.toList())
            if (keys.values.toSet().size != keys.size) return null
            for (key in keys.values) {
                if (!key.startsWith("pin:") && !key.startsWith("file:")) return null
                if (key.substringAfter(':').isBlank()) return null
            }
            val presenter = MidEpisodeReturn(saved.copy(question = question), "") { error("Unexpected case clock") }
            val gathered = question.gathered.map { keys[it] ?: return null }
            val slots = question.placed.map { keys[it ?: return null] ?: return null }
            if (slots.isEmpty() && gathered.isNotEmpty()) return null
            if (slots.distinct().size != slots.size || gathered.distinct().size != gathered.size) return null
            if (selected() !== revision) return null
            return CaseReturn(presenter, revision, Exhibits(gathered, slots), selected)
        }
    }
}
