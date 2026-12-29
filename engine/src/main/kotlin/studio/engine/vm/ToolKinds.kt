package studio.engine.vm

/** What each kind of tool may do. A kind that is missing here looks right and refuses right answers. */
internal object ToolKinds {
    private class Kind(
        val argued: Boolean = false,
        val counted: Boolean = false,
        val roaming: Boolean = false,
        val missLimit: Int? = null,
    )

    private const val MISSES = 3

    // One line for each kind. A later phase adds its own line here and nowhere else in the engine.
    private val table =
        mapOf(
            "case" to Kind(argued = true, counted = true, roaming = true, missLimit = MISSES),
            "clock" to Kind(counted = true),
            "compare" to Kind(argued = true, missLimit = MISSES),
            "cross" to Kind(argued = true, counted = true, roaming = true, missLimit = MISSES),
            "search" to Kind(missLimit = MISSES),
        )

    /** The player builds the answer from things he already holds. */
    val argued: Set<String> = kinds { it.argued }

    /** Local misses are counted, and the option list opens at the limit of the question or its title. */
    val counted: Set<String> = kinds { it.counted }

    /** The tool stays open while the player walks through other apps to attach things. Every one is also argued. */
    val roaming: Set<String> = kinds { it.roaming }

    /** Misses before the list opens when neither the question nor its title says so. Null never opens it. */
    fun missLimit(tool: String?): Int? = table[tool]?.missLimit

    private fun kinds(can: (Kind) -> Boolean): Set<String> = table.filterValues(can).keys
}
