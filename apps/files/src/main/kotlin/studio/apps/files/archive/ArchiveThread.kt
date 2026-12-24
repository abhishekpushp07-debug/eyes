package studio.apps.files.archive

import androidx.compose.runtime.Immutable
import java.util.Collections

/** Each date owns its completed batch. The grouping buffer never escapes. */
@Immutable
internal class ArchiveDay<D, M>(
    val date: D,
    messages: List<M>,
) {
    val messages: List<M> = Collections.unmodifiableList(ArrayList(messages))
}

internal class ArchiveThread<D, M>(
    messages: List<M>,
    dayOf: (M) -> D,
) {
    val days = archiveDays(messages, dayOf)
}

/** Preserve source order, including separate occurrences of the same date after another day. */
private fun <D, M> archiveDays(
    messages: List<M>,
    dayOf: (M) -> D,
): List<ArchiveDay<D, M>> =
    buildList {
        var start = messages.indices.first
        while (start < messages.size) {
            val date = dayOf(messages[start])
            var end = start.inc()
            while (end < messages.size && dayOf(messages[end]) == date) end++
            add(ArchiveDay(date, messages.subList(start, end)))
            start = end
        }
    }
