package studio.engine.director

/** Confine to the director event loop. Create a new instance on replay or replacement. */
internal class StageSleep<T : Any>(schedule: Map<T, Long>) {
    private val delays = schedule.toMap()
    private var active: Opening? = null
    private var darkAt: Long? = null

    class Opening internal constructor(internal val minimumMs: Long)

    val canReveal: Boolean get() = active == null

    fun scheduled(anchor: T): Boolean = anchor in delays

    /** Call after revealing an item and before dispatching notices or scheduling another item. */
    fun afterItem(anchor: T): Opening? {
        if (!canReveal) return null
        val minimum = delays[anchor] ?: return null
        return Opening(minimum).also { active = it }
    }

    /** The animation itself does not count as time spent dark. */
    fun dark(opening: Opening, elapsedMs: Long): Boolean {
        if (opening !== active || darkAt != null || elapsedMs < 0) return false
        darkAt = elapsedMs
        return true
    }

    /** Only call for a new player action. Never queue a rejected press. */
    fun wake(opening: Opening, pressedAtMs: Long): Boolean {
        val start = darkAt ?: return false
        if (opening !== active || pressedAtMs < start || pressedAtMs - start < opening.minimumMs) return false
        active = null
        darkAt = null
        return true
    }
}
