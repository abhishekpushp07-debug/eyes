package studio.apps.files.archive

import java.util.Collections

internal data class ArchiveDay<D, M>(
    val date: D,
    val messages: List<M>,
)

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
        var current = mutableListOf<M>()
        messages.forEach { message ->
            val date = dayOf(message)
            if (isEmpty() || last().date != date) {
                current = mutableListOf()
                add(ArchiveDay(date, Collections.unmodifiableList(current)))
            }
            current.add(message)
        }
    }
