package studio.sim

internal enum class ReadingKind {
    MESSAGE,
    PILL,
    NARRATION,
    PROMPT,
    LABEL,
    OUTCOME,
}

internal data class ReadingSpan(
    val kind: ReadingKind,
    val words: Int,
    val delivered: Boolean,
    val selected: Boolean = false,
) {
    init {
        require(words >= ZERO)
    }

    val visible: Boolean
        get() = delivered && ((kind != ReadingKind.LABEL && kind != ReadingKind.OUTCOME) || selected)
}

internal data class ReadingRange(
    val minimum: Int,
    val median: Double,
    val maximum: Int,
) {
    val minimumMinutes: Double get() = minimum / WORDS_PER_MINUTE
    val medianMinutes: Double get() = median / WORDS_PER_MINUTE
    val maximumMinutes: Double get() = maximum / WORDS_PER_MINUTE

    private companion object {
        const val WORDS_PER_MINUTE = 200.0
    }
}

/** Count each delivered source span once. Never tokenize rendered UI chrome. */
internal object PathLength {
    fun words(deliveries: Iterable<ReadingSpan>): Int =
        deliveries.fold(ZERO) { total, span -> if (span.visible) Math.addExact(total, span.words) else total }

    fun summarize(counts: Collection<Int>): ReadingRange {
        require(counts.isNotEmpty() && counts.all { it >= ZERO })
        val sorted = counts.sorted()
        val median = (sorted[sorted.lastIndex / TWO].toLong() + sorted[sorted.size / TWO]) / PAIR
        return ReadingRange(sorted.first(), median, sorted.last())
    }
}

private const val PAIR = 2.0
private const val TWO = 2
private const val ZERO = 0
