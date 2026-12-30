package studio.engine.vm

/** What each kind of tool may do. A kind that is missing here looks right and refuses right answers. */
internal object ToolKinds {
    @Suppress("LongParameterList") // One for each thing a tool may do.
    private class Kind(
        val argued: Boolean = false,
        val counted: Boolean = false,
        val roaming: Boolean = false,
        val missLimit: Int? = null,
        val quiet: Boolean = false,
        val inRoom: Boolean = false,
    )

    private const val MISSES = 3

    // One line for each kind. A later phase adds its own line here and nowhere else in the engine.
    private val table =
        mapOf(
            "bench" to Kind(counted = true, missLimit = MISSES),
            "case" to Kind(argued = true, counted = true, roaming = true, missLimit = MISSES),
            "chain" to Kind(argued = true, counted = true, roaming = true, missLimit = MISSES, inRoom = true),
            "channel" to Kind(counted = true, missLimit = MISSES),
            "clock" to Kind(counted = true),
            "compare" to Kind(argued = true, counted = true, missLimit = MISSES),
            "cross" to Kind(argued = true, counted = true, roaming = true, missLimit = MISSES),
            "devices" to Kind(),
            "envelope" to Kind(quiet = true),
            "exhibit" to Kind(argued = true, counted = true, roaming = true, missLimit = MISSES, inRoom = true),
            "field" to Kind(),
            "film" to Kind(counted = true, missLimit = MISSES),
            "leak" to Kind(counted = true, roaming = true, missLimit = MISSES),
            "night" to Kind(quiet = true),
            "objection" to Kind(inRoom = true),
            "place" to Kind(counted = true, missLimit = MISSES),
            "plea" to Kind(inRoom = true),
            "search" to Kind(missLimit = MISSES),
            "statement" to Kind(roaming = true, inRoom = true),
            "timeline" to Kind(counted = true, roaming = true, missLimit = MISSES),
            "unlock" to Kind(counted = true, missLimit = MISSES),
        )

    /** The player builds the answer from things he already holds. */
    val argued: Set<String> = kinds { it.argued }

    /** Local misses are counted, and the option list opens at the limit of the question or its title. */
    val counted: Set<String> = kinds { it.counted }

    /** The tool stays open while the player walks through other apps to attach things. One that is not argued brings its own board. */
    val roaming: Set<String> = kinds { it.roaming }

    /** What he does with it is no line of the conversation: he opens an envelope, or keeps a thought to himself. */
    val quiet: Set<String> = kinds { it.quiet }

    /** Asked by somebody in a room and answered there. The scene stays, where every other tool takes him to his phone. */
    val inRoom: Set<String> = kinds { it.inRoom }

    /** Papers are laid on it in front of somebody who waits for them. */
    val tables: Set<String> = kinds { it.argued && it.inRoom }

    /** Misses before the list opens when neither the question nor its title says so. Null never opens it. */
    fun missLimit(tool: String?): Int? = table[tool]?.missLimit

    private fun kinds(can: (Kind) -> Boolean): Set<String> = table.filterValues(can).keys
}
