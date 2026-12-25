package studio.surfaces.cross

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
