package studio.engine.sitting

import studio.kernel.ContactId
import studio.script.model.story.Sitting

/** Words spoken aloud in a room, as a clerk takes them down. */
internal class RoomSpeech(
    val who: ContactId,
    val words: String,
)

private val quoted = Regex(""""([^"]+)"?|“([^”]+)”?""")

/**
 * `Name: "words"` is speech when somebody with a seat has that name. What stands outside the quotes is seen or felt,
 * and a clerk does not write it. The reading of beats of Phase 30 takes this place when it joins.
 */
internal fun spoken(
    beat: String,
    seats: List<Sitting.Seat>,
): RoomSpeech? {
    val name = beat.substringBefore(':', "").trim()
    val seat = seats.firstOrNull { name in it.names } ?: return null
    val said = beat.substringAfter(':').trimStart()
    if (quoted.matchAt(said, said.indices.first) == null) return null
    val words = quoted.findAll(said).joinToString(" ") { it.value.trim('"', '“', '”').trim() }
    return RoomSpeech(seat.who, words)
}
