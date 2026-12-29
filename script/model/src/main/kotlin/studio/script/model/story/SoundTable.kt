package studio.script.model.story

import kotlinx.serialization.KSerializer
import studio.kernel.StoryInstant
import studio.script.model.SnapshotSerializer

/**
 * A table is taken whole or not at all. One bad row would otherwise go missing in silence, and the player would
 * search for a thing that is not there. [fault] names what is wrong in the writer's own keys; null is sound.
 */
internal fun <T : Any> soundTable(
    name: String,
    rows: KSerializer<T>,
    fault: (T) -> String?,
): StoryTable<T> = StoryTable(name, SnapshotSerializer(rows) { table -> table.also { require(fault(it) == null) } })

/** The first row that is said twice. Two rows for one thing are a contradiction, never a merge. */
internal fun <T, K> Collection<T>.twice(key: (T) -> K): K? {
    val seen = mutableSetOf<K>()
    return map(key).firstOrNull { !seen.add(it) }
}

internal fun StoryInstant.spoken(): String = "$date $clock"

/** What is impossible about the facts of one picture. */
internal fun PictureFacts.fault(): String? =
    when {
        !valid() -> "say at least one fact, and device and place in one line of text"
        made != null && sent != null && sent < made -> "made (${made.spoken()}) is later than sent (${sent.spoken()})"
        else -> null
    }

internal fun String.isLine(): Boolean = isNotBlank() && none(Char::isISOControl)
