package studio.surfaces.cross

import java.util.Collections

/** Keeps only the writer's permissible lengths and revealed claims. Correct answers stay in the VM. */
internal class CrossState<C : Any, T : Any>(
    claims: List<C>,
    requiredLengths: Set<Int>,
) {
    val claims: List<C> = Collections.unmodifiableList(claims.toList())
    val order = OrderRow<T>(requiredLengths)
    var selected: C? = this.claims.singleOrNull()
        private set
    var waitingForReply = false
        private set

    private var dispatching = false

    val canCommit: Boolean
        get() = !dispatching && !waitingForReply && (claims.isEmpty() || selected != null) && order.complete

    fun choose(claim: C): Boolean {
        if (dispatching || waitingForReply) return false
        selected = claims.firstOrNull { it == claim } ?: return false
        return true
    }

    fun commit(
        sequence: (List<T>) -> T,
        against: (C, T) -> T,
        submit: (T) -> Unit,
    ): Boolean {
        if (!canCommit) return false
        dispatching = true
        order.lock()
        try {
            val items = order.filled
            val evidence = items.singleOrNull() ?: sequence(items)
            val target = selected?.let { against(it, evidence) } ?: evidence
            waitingForReply = true
            submit(target)
            return true
        } finally {
            dispatching = false
            if (!waitingForReply) order.unlock()
        }
    }

    fun retry() {
        waitingForReply = false
        if (!dispatching) order.unlock()
    }
}
