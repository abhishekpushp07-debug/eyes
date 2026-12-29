package studio.engine.sitting

import studio.kernel.ContactId
import studio.script.model.Cast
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
    names: Map<String, ContactId>,
): RoomSpeech? {
    val who = names[beat.substringBefore(':', "").trim()] ?: return null
    val said = beat.substringAfter(':').trimStart()
    if (quoted.matchAt(said, said.indices.first) == null) return null
    val words = quoted.findAll(said).joinToString(" ") { it.value.trim('"', '“', '”').trim() }
    return RoomSpeech(who, words)
}

/** How the script calls everybody with a seat. It can say who hides behind a number, so it never leaves the engine. */
internal fun Cast.called(seats: List<Sitting.Seat>): Map<String, ContactId> =
    contacts
        .filter { contact -> seats.any { it.who == contact.id } }
        .flatMap { contact -> (contact.aliases + contact.name).map { it to contact.id } }
        .toMap()
