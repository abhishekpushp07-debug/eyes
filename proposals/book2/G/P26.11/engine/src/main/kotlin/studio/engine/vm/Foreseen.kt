package studio.engine.vm

import studio.script.model.ir.ForeseenIssue
import studio.script.model.ir.ForeseenIssue.Pick

/** The host pins one trusted compiler issue per session. Keep the original VM reducer and cursor. */
internal class ForeseenPlan(private val issue: ForeseenIssue) {
    sealed interface Entry { val pick: Pick }
    data class Chosen(override val pick: Pick) : Entry
    data class Foreseen(val cause: Pick, override val pick: Pick) : Entry

    val contentHash: String get() = issue.contentHash
    val publication: String? get() = issue.publication
    val links: List<ForeseenIssue.Link> get() = issue.links

    fun matches(contentHash: String): Boolean = contentHash.isNotBlank() && issue.contentHash == contentHash

    private val rules = issue.links.associateBy { it.implied.interaction }

    init {
        require(rules.size == issue.links.size)
    }

    class State<W : Any> internal constructor(
        internal val issuer: ForeseenIssue,
        val world: W,
        val journal: List<Entry>,
        internal val hasSend: Boolean = false,
    )

    fun <W : Any> begin(world: W): State<W> = State(issue, world, emptyList())

    fun automatic(state: State<*>, ask: Int): Foreseen? {
        if (state.issuer !== issue) return null
        val rule = rules[ask] ?: return null
        val last = state.journal.lastOrNull { it.pick.interaction == rule.earlier.interaction }
        return if (last?.pick == rule.earlier) Foreseen(rule.earlier, rule.implied) else null
    }

    /** The pure reducer checks actual option bounds and applies the outcome. Null rejects the entire step. */
    fun <W : Any> advance(
        state: State<W>,
        ask: Int,
        entry: Entry,
        apply: (W, Pick) -> W?,
    ): State<W>? {
        if (state.issuer !== issue || entry.pick.interaction != ask || ask < 0 || entry.pick.option < 0) return null
        val expected = automatic(state, ask)
        if (expected != null && entry != expected || expected == null && entry !is Chosen) return null
        val next = apply(state.world, entry.pick) ?: return null
        return State(issue, next, java.util.Collections.unmodifiableList(state.journal + entry), state.hasSend)
    }

    /** A send advances the cursor without introducing a new answer. */
    fun <W : Any> continueAfterSend(state: State<W>, apply: (W) -> W?): State<W>? {
        if (state.issuer !== issue) return null
        return State(issue, apply(state.world) ?: return null, state.journal, hasSend = true)
    }

    /** Choice entries cannot reproduce a send. Replay mixed inputs through ForeseenChoices.replay. */
    fun <W : Any> restore(
        saved: State<W>,
        initial: W,
        nextAsk: (W) -> Int?,
        apply: (W, Pick) -> W?,
    ): State<W>? {
        if (saved.issuer !== issue || saved.hasSend) return null
        var state = begin(initial)
        for (entry in saved.journal) {
            val ask = nextAsk(state.world) ?: return null
            state = advance(state, ask, entry, apply) ?: return null
        }
        return state
    }
}
