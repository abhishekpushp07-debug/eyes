package studio.surfaces.tool

/** One instance per open interaction, scoped to the shell and independent of the app back stack. */
internal class ToolFlow<I>(
    val interaction: I,
) {
    var prompt = ToolPrompt.INITIAL
        private set
    var misses = NO_MISSES
        private set
    private var missAt: Long? = null

    fun start() {
        if (prompt == ToolPrompt.INITIAL) prompt = ToolPrompt.PINNED
    }

    fun expand() {
        if (prompt == ToolPrompt.PINNED) prompt = ToolPrompt.EXPANDED
    }

    fun back(): Boolean {
        if (prompt != ToolPrompt.EXPANDED) return false
        prompt = ToolPrompt.PINNED
        return true
    }

    fun onMiss(nowMs: Long) {
        if (prompt == ToolPrompt.CLOSED) return
        misses++
        missAt = nowMs
    }

    fun showMiss(nowMs: Long): Boolean {
        val start = missAt ?: return false
        return nowMs >= start && nowMs - start < MISS_DURATION_MS
    }

    /** Follow the interaction remaining open or closing in the engine's post-submit view. */
    fun onReply(stillOpen: Boolean) {
        if (prompt == ToolPrompt.CLOSED) return
        missAt = null
        prompt = if (stillOpen) ToolPrompt.PINNED else ToolPrompt.CLOSED
    }

    private companion object {
        const val NO_MISSES = 0
        const val MISS_DURATION_MS = 2_000L
    }
}
