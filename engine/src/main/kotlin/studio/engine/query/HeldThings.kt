package studio.engine.query

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentMap
import kotlinx.collections.immutable.toPersistentSet
import studio.engine.field.keptPicture
import studio.engine.session.SessionState
import studio.engine.vm.evidenceId
import studio.engine.world.Item
import studio.kernel.PinId
import studio.script.model.ir.OpContext

/**
 * What he could hold up to somebody: the pins of the story by their titles, his own by the words that stand in their
 * row, and a picture he took himself by its place, its minute and what it shows. A whole row that the story gave him as
 * well stands here once.
 */
public fun SessionState.heldThings(): PersistentMap<PinId, String> {
    val pins = visiblePins()
    val titles =
        view.pack
            ?.pins
            .orEmpty()
            .associate { it.id to it.title }
    val given = pins.held.mapNotNull(::pinOrigin)
    return buildMap {
        for (id in pins.held) put(id, titles[id] ?: id.value)
        for (own in pins.saved) {
            if (own.part == null && given.any { it.thread == own.thread && it.seq == own.seq }) continue
            val rows = view.items(OpContext.InThread(own.thread))
            val row = rows.getOrNull(rows.binarySearchBy(own.seq) { it.seq }) as? Item.Bubble ?: continue
            put(own.evidenceId, keptPicture(own)?.words ?: row.visibleFragment())
        }
    }.toPersistentMap()
}

/** What the one who asks has seen already. Nothing is shown twice. */
public fun SessionState.shownThings(): PersistentSet<PinId> {
    val asked = interaction ?: return persistentSetOf()
    return view.raw.pending
        .attempt(asked.index)
        .pins
        .toPersistentSet()
}
