package studio.engine.search

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.kernel.ThreadId

/** Ordinals identify rows on this projected page only. They are never message sequence numbers. */
internal class GroupLabelIndex(
    thread: ThreadId,
    private val labels: PersistentList<String>,
) {
    private val index =
        labels.foldIndexed(SearchIndex.empty<ThreadId>()) { ordinal, current, label ->
            val location = Location(thread, ordinal.toLong(), SearchField.INFO_ROW)
            current.plus(SearchEntry(location, null), label)
        }

    fun find(text: String): PersistentList<Int> {
        if (text.isBlank()) return labels.indices.toPersistentList()
        return index
            .query(Query(text))
            .map {
                it.entry.location.seq
                    .toInt()
            }.sorted()
            .toPersistentList()
    }
}
