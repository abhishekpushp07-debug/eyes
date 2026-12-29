package studio.engine.place

import studio.engine.place.Places.Reading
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

private const val TAPE = "tape"
private const val MARK = ":"
private const val PARTS = 4
private const val ENDS = 2
