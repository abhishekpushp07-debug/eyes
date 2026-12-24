package studio.engine.search

import studio.kernel.ContactId
import studio.kernel.Fold
import studio.kernel.StoryInstant

internal data class SearchFilters<C : Any>(
    val contexts: Set<C> = emptySet(),
    val senders: Set<ContactId> = emptySet(),
    val fields: Set<SearchField> = emptySet(),
) {
    fun accepts(entry: SearchEntry<C>): Boolean =
        (contexts.isEmpty() || entry.location.context in contexts) &&
            (senders.isEmpty() || entry.sender in senders) &&
            (fields.isEmpty() || entry.location.field in fields)
}

internal data class Query<C : Any>(
    val terms: String,
    val from: StoryInstant? = null,
    val to: StoryInstant? = null,
    val filters: SearchFilters<C> = SearchFilters(),
) {
    fun accepts(entry: SearchEntry<C>): Boolean {
        if (!filters.accepts(entry)) return false
        val at = entry.at ?: return from == null && to == null
        return (from == null || at >= from) && (to == null || at <= to)
    }
}

internal data class Hit<C : Any>(
    val entry: SearchEntry<C>,
    /** Zero-based positions in the folded token stream, never character positions in the original string. */
    val offsets: List<Int>,
    val rank: Rank,
)

internal class SearchTerms(
    text: String,
) {
    val words = Fold.tokens(text)
    val phrases: List<IntRange> =
        buildList {
            var next = START
            var quoted = false
            text.split('"', '“', '”').forEach { part ->
                val end = next + Fold.tokens(part).size
                if (quoted && next < end) add(next until end)
                quoted = !quoted
                next = end
            }
        }

    val prefix = words.isNotEmpty() && phrases.none { words.lastIndex in it }

    companion object {
        private const val START = 0
    }
}

private fun Query<*>.timeOnly(): Boolean = terms.isBlank() && (from != null || to != null)

internal fun <C : Any> SearchIndex<C>.query(query: Query<C>): List<Hit<C>> {
    val terms = SearchTerms(query.terms)
    val byTime = terms.words.isEmpty()
    if (byTime && !query.timeOnly()) return emptyList()
    // Very broad prefixes can visit every posting of every term in a field. Visit each field once instead.
    val prefix = terms.words.size == SINGLE && terms.prefix
    val first = terms.words.firstOrNull().orEmpty()
    val key = if (prefix && first.length == SINGLE) "" else first
    // Broad queries already visit the full snapshot. Keep a single sortable result array.
    val results = hitBuffer(key)
    candidates(key, prefix) { row ->
        if (query.accepts(row.entry)) row.rank(terms)?.let(results::add)
    }
    results.sortWith { a, b ->
        val priority = a.rank.compareTo(b.rank)
        when {
            priority != EQUAL -> priority
            byTime -> chronological(a.entry, b.entry)
            else -> chronological(b.entry, a.entry)
        }
    }
    return results
}

private fun <C : Any> SearchIndex<C>.hitBuffer(key: String): MutableList<Hit<C>> =
    if (key.isEmpty()) ArrayList(localCount) else mutableListOf()

private fun <C : Any> chronological(
    a: SearchEntry<C>,
    b: SearchEntry<C>,
): Int {
    val byMinute = compareValues(a.at, b.at)
    return if (byMinute == EQUAL) a.location.seq.compareTo(b.location.seq) else byMinute
}

private const val EQUAL = 0
private const val SINGLE = 1
