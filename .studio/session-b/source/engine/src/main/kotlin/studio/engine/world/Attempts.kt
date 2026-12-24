@file:UseSerializers(
    SavedPinId::class,
)

package studio.engine.world

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.engine.save.SavedList
import studio.engine.save.SavedPinId
import studio.kernel.PinId
import studio.script.model.ir.Presentation

/** Compact local episode history. Labels and story outcomes stay in the pack. */
@Suppress("LongParameterList")
@Serializable
public data class InteractionRecord(
    val index: Int,
    val presentation: Presentation,
    val state: AttemptState,
    val tries: Int,
    val settled: Int?,
    @Serializable(with = SavedList::class)
    val pins: PersistentList<PinId>,
    val hints: Int,
)

internal fun Pending.records(): PersistentList<InteractionRecord> =
    attempts.entries
        .sortedBy { it.key }
        .mapNotNull { (index, attempt) ->
            val presentation = attempt.presentation ?: return@mapNotNull null
            InteractionRecord(
                index,
                presentation,
                attempt.state,
                attempt.tries,
                attempt.settled,
                attempt.pins,
                attempt.hints,
            )
        }.toPersistentList()
