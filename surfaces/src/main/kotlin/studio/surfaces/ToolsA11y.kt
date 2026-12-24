package studio.surfaces

/** Call poll at the next allowed announcement time to deliver the most recent count in a burst. */
internal class ToolsA11y {
    private var previousMs: Long? = null
    private var pending: Int? = null

    fun update(
        count: Int,
        nowMs: Long,
    ): Int? {
        pending = count
        return poll(nowMs)
    }

    fun poll(nowMs: Long): Int? {
        val value = pending ?: return null
        val last = previousMs
        if (last != null && nowMs - last < INTERVAL_MS) return null
        previousMs = nowMs
        pending = null
        return value
    }

    private companion object {
        const val INTERVAL_MS = 1000L
    }
}
