package studio.engine.vm

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf

/** An accepted input extends a journal. Older versions remain valid replay points. */
public data class Journal(
    val inputs: PersistentList<Input> = persistentListOf(),
) {
    public fun append(input: Input): Journal = Journal(inputs.adding(input))
}
