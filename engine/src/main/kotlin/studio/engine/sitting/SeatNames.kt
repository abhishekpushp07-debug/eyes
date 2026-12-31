package studio.engine.sitting

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.toPersistentMap
import studio.engine.session.SessionState
import studio.kernel.ContactId
import studio.script.model.Cast
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.story.RoomSpeeches
import studio.script.model.story.Sitting

/**
 * What may stand under the seats: the name the record used last; before that a name he has met elsewhere, his own, or what
 * his phone shows for a number. The others are figures. So is everybody in [veiled], known or not, until the record names him.
 * Whom he meets after the row [until] is still a figure.
 */
internal fun SessionState.seatNames(
    sitting: Sitting,
    said: List<RecordLine>,
    veiled: Set<ContactId>,
    until: Int = Int.MAX_VALUE,
): PersistentMap<ContactId, String> {
    val voices = voices(sitting)
    return sitting.seats
        .mapNotNull { seat ->
            val who = seat.who
            val number = voices.number(OpContext.InScene, who)
            val voice = voices.speaker(OpContext.InScene, who)
            // Words that came from a number are not taken for his, even when the engine knows better.
            val own = said.lastOrNull { it.voice == voice && it.line.by == who.takeIf { number == null } }
            val met = voices.isPlayer(who) || (who !in veiled && voices.hasMet(who, until))
            val name = own?.line?.called ?: number ?: voices.name(who).takeIf { own != null || met }
            name?.let { who to it }
        }.toMap()
        .toPersistentMap()
}

/** Everybody whom the script of this sitting calls by another name somewhere. This may look ahead, so it stays in the engine. */
internal fun EpisodePack.veiled(
    sitting: Sitting,
    cast: Cast,
): Set<ContactId> {
    val speeches = RoomSpeeches(cast)
    val written = (sitting.from.pc until sitting.until.pc).mapNotNull(ops::getOrNull)
    val brought =
        written.filterIsInstance<Op.Ask>().flatMap { ask ->
            interactions[ask.interaction].options.flatMap { it.outcome }
        }
    val names = cast.contacts.associate { it.id to it.name }
    return (written + brought)
        .flatMap { op ->
            when (op) {
                is Op.Narrate -> op.beats
                is Op.Scene -> op.beats
                else -> emptyList()
            }
        }.flatMap(speeches::hear)
        .filter { it.called != names[it.who] }
        .mapTo(mutableSetOf()) { it.who }
}
