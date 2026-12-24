package studio.surfaces.tool

internal sealed interface ToolFallback {
    data object Always : ToolFallback

    data object Never : ToolFallback

    data class AfterMisses(
        val count: Int,
    ) : ToolFallback

    data class AfterDelay(
        val durationMs: Long,
    ) : ToolFallback
}

internal fun showOptions(
    hasBoundTargets: Boolean,
    misses: Int,
    elapsedMs: Long,
    titleRule: ToolFallback = ToolFallback.Always,
    override: ToolFallback? = null,
): Boolean =
    !hasBoundTargets ||
        when (val policy = override ?: titleRule) {
            ToolFallback.Always -> true
            ToolFallback.Never -> false
            is ToolFallback.AfterMisses -> misses >= policy.count
            is ToolFallback.AfterDelay -> elapsedMs >= policy.durationMs
        }
