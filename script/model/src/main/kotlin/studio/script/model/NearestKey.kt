package studio.script.model

private const val START = 0
private const val STEP = 1

/** Case-insensitive edit distance, with a stable tie break independent of table order. */
public fun nearestKey(
    key: String,
    options: Collection<String>,
): String? {
    val query = key.lowercase()
    return options.minWithOrNull(compareBy<String> { lettersApart(query, it.lowercase()) }.thenBy { it })
}

/** How many letters to change, add or take out until one word is the other. */
public fun lettersApart(
    query: String,
    candidate: String,
): Int {
    val costs = IntArray(candidate.length + STEP) { it }
    query.forEachIndexed { i, c ->
        var diagonal = costs[START]
        costs[START] = i + STEP
        candidate.forEachIndexed { j, other ->
            val previous = costs[j + STEP]
            costs[j + STEP] = minOf(costs[j] + STEP, previous + STEP, diagonal + if (c == other) START else STEP)
            diagonal = previous
        }
    }
    return costs.last()
}
