package studio.sim

import studio.kernel.Rng

/** Only the visible session projection enters this driver. The VM and journal stay inside TitleSession. */
internal data class SessionFrame<C : Any, I : Any>(
    val revealed: Int,
    val attention: SessionAttention<C>,
    val ready: I?,
    val moves: List<Move<I>>,
    val terminal: Stop?,
) {
    val locked get() = attention.locked
    val notices get() = attention.notices
    val focused get() = attention.focused
    val followNotice: Boolean get() =
        attention.canUnlock ||
            (notices.isNotEmpty() && (locked || focused != notices.last()))
    val canPlay: Boolean get() = !locked && (ready != null || moves.isNotEmpty())

    fun select(
        policy: Policy<I>,
        history: List<I>,
        rng: Rng,
    ): I = if (moves.isEmpty()) requireNotNull(ready) else policy.choose(moves, history, rng).input

    fun progressSince(last: Int): Boolean = revealed > last || canPlay || followNotice
}

internal data class SessionAttention<C : Any>(
    val locked: Boolean,
    val notices: List<C>,
    val focused: C? = null,
    val canUnlock: Boolean = false,
    val chats: List<C> = emptyList(),
)

internal data class SessionRun(
    val stop: Stop,
    val virtualMs: Long,
    val revealed: Int,
    val actions: Int,
)

@Suppress("LongParameterList") // The last one has a default.
internal class SessionBot<C : Any, I : Any>(
    private val state: () -> SessionFrame<C, I>,
    private val advance: (Long) -> Unit,
    private val unlock: (C?) -> Unit,
    private val focus: (C?) -> Unit,
    private val play: (I) -> Unit,
    /** How long the player did nothing, when this is what he does. Null for everything that he does. */
    private val wait: (I) -> Long? = { null },
) {
    fun run(
        policy: Policy<I>,
        rng: Rng,
        budget: Int = DEFAULT_BUDGET,
    ): SessionRun {
        require(budget > ZERO)
        var elapsed = ZERO_LONG
        var progress = ZERO_LONG
        var last = ZERO
        var actions = ZERO
        val inputs = mutableListOf<I>()
        advance(ZERO_LONG)
        while (true) {
            val frame = state()
            check(frame.revealed >= last)
            if (frame.progressSince(last)) {
                progress = elapsed
                last = frame.revealed
            }
            frame.terminal?.let { return SessionRun(it, elapsed, last, actions) }
            if (elapsed - progress >= STALL_MS) return SessionRun(Stop.SOFT_LOCK, elapsed, last, actions)
            if (actions >= budget) return SessionRun(Stop.BUDGET, elapsed, last, actions)

            val draw = rng.fork(actions.toString())
            if (frame.followNotice) {
                elapsed += follow(frame, draw)
                actions++
            } else if (frame.canPlay) {
                val input = frame.select(policy, inputs, draw)
                elapsed += act(input)
                inputs.add(input)
                actions++
            } else {
                val wait = minOf(POLL_MS, STALL_MS - (elapsed - progress))
                advance(wait)
                elapsed += wait
            }
            advance(ZERO_LONG)
        }
    }

    private fun act(input: I): Long {
        val waited = wait(input)
        if (waited == null) play(input)
        return waited ?: ZERO_LONG
    }

    private fun follow(
        frame: SessionFrame<C, I>,
        draw: Rng,
    ): Long {
        val wander = !frame.locked && draw.nextInt(WANDER_RATE).first == ZERO
        if (wander) {
            val other = frame.attention.chats.filter { it != frame.focused && it != frame.notices.lastOrNull() }
            focus(if (other.isEmpty()) null else other[draw.fork("chat").nextInt(other.size).first])
            advance(WANDER_MS)
        }
        advance(FOLLOW_MS)
        val current = state()
        if (current.followNotice) {
            val latest = current.notices.lastOrNull()
            if (current.locked) unlock(latest) else focus(latest)
        }
        return FOLLOW_MS + if (wander) WANDER_MS else ZERO_LONG
    }

    private companion object {
        const val STALL_MS = 300_000L
        const val FOLLOW_MS = 1000L
        const val WANDER_MS = 250L
        const val WANDER_RATE = 4
        const val DEFAULT_BUDGET = 5000
    }
}

/** How often it looks at a story that goes on by itself. It sees a question that much later at most. */
internal const val POLL_MS = 50L
private const val ZERO = 0
private const val ZERO_LONG = 0L
