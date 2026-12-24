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

internal class OrderRow<T : Any>(
    lengths: Set<Int>,
) {
    private val allowed = lengths.filter { it > EMPTY }.toSet()
    private val slots = MutableList<T?>(allowed.maxOrNull() ?: EMPTY) { null }
    private val ids = slots.indices.toMutableList()
    private var locked = false
    var revision = INITIAL_REVISION
        private set
    val capacity: Int get() = slots.size

    fun at(index: Int): T? = slots.getOrNull(index)

    /** Equal evidence in two slots still needs distinct placement keys. */
    fun identity(index: Int): Int = ids[index]

    val filled: List<T> get() = slots.filterNotNull()
    val complete: Boolean get() = slots.count { it != null } in allowed

    fun lock() {
        locked = true
        revision++
    }

    fun unlock() {
        locked = false
    }

    fun canEdit(index: Int): Boolean = !locked && index in slots.indices

    fun set(
        index: Int,
        value: T,
    ): Boolean {
        if (!canEdit(index)) return false
        slots[index] = value
        revision++
        return true
    }

    fun move(
        from: Int,
        to: Int,
    ): Boolean {
        if (!canEdit(from) || !canEdit(to) || slots[from] == null) return false
        slots.add(to, slots.removeAt(from))
        ids.add(to, ids.removeAt(from))
        revision++
        return true
    }

    fun remove(index: Int): Boolean {
        if (!canEdit(index) || slots[index] == null) return false
        slots.removeAt(index)
        slots.add(null)
        ids.add(ids.removeAt(index))
        revision++
        return true
    }

    private companion object {
        const val EMPTY = 0
        const val INITIAL_REVISION = 0L
    }
}
