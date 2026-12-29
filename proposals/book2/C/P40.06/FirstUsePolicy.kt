package studio.surfaces.guide

/** Derive once from the ordinary title policy on opening a prompt. Timing stays in director time. */
data class FirstUsePolicy(
    val missLimit: Int,
    val optionsDelayMs: Long?,
    val optionsOnlyAfterMisses: Boolean,
    val deadlineMs: Long?,
    val gentleMiss: Boolean = false
) {
    init {
        require(missLimit > 0)
        require(optionsDelayMs == null || optionsDelayMs >= 0)
    }

    fun forQuestion(firstUse: Boolean): FirstUsePolicy =
        if (!firstUse) this else copy(
            // The stored miss counter saturates at Int.MAX_VALUE.
            missLimit = (2L * missLimit).coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
            optionsOnlyAfterMisses = optionsOnlyAfterMisses && optionsDelayMs == null,
            gentleMiss = true
        )

    /** Only evaluate for a live question where the title permits the option list. */
    fun offerByDelay(waitingMs: Long): Boolean =
        !optionsOnlyAfterMisses && optionsDelayMs != null && waitingMs >= optionsDelayMs
}
