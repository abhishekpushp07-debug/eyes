package studio.surfaces.tool

internal enum class ToolKind { COMPARE, CROSS, SEARCH }

internal data class MissPolicy<Cost>(
    val line: String,
    val limit: Int = DEFAULT_LIMIT,
    val cost: Cost? = null,
) {
    private companion object {
        const val DEFAULT_LIMIT = 3
    }
}

internal data class MissFeedback<Cost>(
    val line: String,
    val count: Int,
    val offerOptions: Boolean,
    val pulse: Boolean,
    val cost: Cost?,
)

/** One counter per interaction. The title resolves the cost, including an explicit free override. */
internal class Misses<Interaction, Cost>(
    private val title: (ToolKind) -> MissPolicy<Cost>,
    private val override: (Interaction) -> MissPolicy<Cost>? = { null },
    restored: Map<Interaction, Int> = emptyMap(),
) {
    private val counts = restored.toMutableMap()

    fun statistics(): Map<Interaction, Int> = counts.toMap()

    fun record(
        interaction: Interaction,
        kind: ToolKind,
    ): MissFeedback<Cost> {
        val rule = override(interaction) ?: title(kind)
        val previous = counts.getOrDefault(interaction, NONE).coerceAtLeast(NONE)
        val count = if (previous == Int.MAX_VALUE) previous else previous.inc()
        counts[interaction] = count
        return MissFeedback(
            rule.line,
            count,
            count >= rule.limit,
            previous < rule.limit && count >= rule.limit,
            rule.cost,
        )
    }

    private companion object {
        const val NONE = 0
    }
}
