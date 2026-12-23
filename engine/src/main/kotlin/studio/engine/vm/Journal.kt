package studio.engine.vm

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import studio.engine.world.World

/** An accepted input extends a journal. Older versions remain valid replay points. */
public data class Journal(
    val inputs: PersistentList<Input> = persistentListOf(),
) {
    public fun append(input: Input): Journal = Journal(inputs.adding(input))

    /** Session entry point. An ignored phone navigation is an accepted no-op. */
    public fun append(
        input: Input,
        before: World,
        after: Step,
    ): Journal = if (before === after.world) this else append(input)
}
