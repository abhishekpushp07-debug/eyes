package studio.engine.place

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.place.Places.Ask
import studio.engine.place.Places.Reading
import studio.engine.query.hasPinRoom
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.ViewState
import studio.kernel.PinId
import studio.script.model.ir.Target
import studio.script.model.scene.PlaceRef

/**
 * The name of a reading the player keeps: the place and the two points, never the number. The number is read again
 * from the place, so a kept reading cannot contradict the tape. The points stand in the order of the alphabet, because
 * the order of the place may change with a new version of the title. No story pin can have such a name: see `PinId.of`.
 */
public fun Places.evidence(
    place: PlaceRef,
    first: String,
    second: String,
): PinId? {
    val points = listOf(first, second).sorted()
    val pin = PinId((listOf(TAPE, place.id.value) + points).joinToString(MARK))
    return pin.takeIf { kept(place, it) != null }
}

/** What was kept under this name; null for another place, for a point that is gone and for any other pin. */
public fun Places.kept(
    place: PlaceRef,
    evidence: PinId,
): Reading? {
    val parts = evidence.value.split(MARK)
    if (parts.size != PARTS) return null
    val (kind, room, first, second) = parts
    if (kind != TAPE || room != place.id.value || first > second) return null
    return reading(place, first, second)
}

/** The same for the part of a pin, which is what [answer] gives for the tape. */
public fun Places.kept(
    place: PlaceRef,
    part: Target,
): Reading? {
    val (first, second) = part.names(place)?.takeIf { it.size == ENDS } ?: return null
    return reading(place, first, second)
}

/** The lengths of this [place] in his save, by their names and as he kept them. One whose point is gone is left out. */
public fun Places.lengths(
    state: SessionState,
    place: PlaceRef,
): PersistentList<PinId> =
    state.viewState.player.kept
        .mapNotNull { part -> kept(place, part)?.let { evidence(place, it.from, it.to) } }
        .toPersistentList()

/**
 * Only what the tape reads in a room he holds, once each, while he has a place for it. The save gets the two points, as
 * an [answer][Places.answer] has them: it takes no pin whose name is none of the story, and would be damaged by one.
 */
internal fun SessionState.withLength(intent: Intent.KeepLength): ViewState {
    val length =
        Places.held(this).firstNotNullOfOrNull { room ->
            Places.kept(room, intent.name)?.let { Places.answer(room, Ask.TAPE, listOf(it.from, it.to)) }
        } ?: return viewState
    val mine = viewState.player.kept
    val next =
        when {
            !intent.kept -> mine.removing(length)
            length in mine || !hasPinRoom() -> mine
            else -> mine.adding(length)
        }
    return viewState.copy(player = viewState.player.copy(kept = next))
}

private const val TAPE = "tape"
private const val MARK = ":"
private const val PARTS = 4
private const val ENDS = 2
