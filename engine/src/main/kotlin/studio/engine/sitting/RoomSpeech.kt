package studio.engine.sitting

import studio.kernel.ContactId
import studio.script.model.Cast
import studio.script.model.ContactKind

/** Words spoken aloud in a room, as a clerk takes them down. [called] is the name the script used, perhaps not the person's own. */
internal class RoomSpeech(
    val who: ContactId,
    val called: String,
    val words: String,
)

/**
 * Hears beats in their order. `Name: "words"` is speech, at the start of a beat or after a whole sentence. A beat that begins
 * with a quotation goes on for whoever spoke last. Any other quotation is a sign, a letter or a memory, and a clerk does not
 * write it. After words of somebody the cast does not know, the next ones are nobody's: they are not put into a wrong mouth.
 */
internal class RoomSpeeches(
    cast: Cast,
) {
    private val names =
        cast.contacts
            .flatMap { contact -> (contact.aliases + contact.name).map { it to contact.id } }
            .plus(cast.contacts.filter { it.kind == ContactKind.ME }.map { PLAYER to it.id })
            .toMap()
    private val quotation =
        names.keys
            .filter { it.isNotBlank() }
            .sortedByDescending { it.length }
            .joinToString(
                "|",
                prefix = "(?:(?<=^|$SENTENCE_END)(",
                postfix = ")\\s*:\\s*)?$QUOTED",
            ) { Regex.escape(it) }
            .toRegex()
    private var last: String? = null

    /** Whatever comes now has nothing to do with what was said before. */
    fun startAnew() {
        last = null
    }

    fun hear(beat: String): List<RoomSpeech> {
        val text = beat.trim()
        return quotation
            .findAll(text)
            .mapNotNull { match ->
                val (name, straight, curled) = match.destructured
                val before = text.take(match.range.first).trimEnd()
                if (name.isNotEmpty()) {
                    last = name
                } else if (before.endsWith(':')) {
                    last = null
                }
                last?.takeIf { name.isNotEmpty() || before.isEmpty() }?.let { called ->
                    RoomSpeech(names.getValue(called), called, (straight + curled).trim())
                }
            }.filter { it.words.isNotEmpty() }
            .toList()
    }

    private companion object {
        /** How the script calls the player. */
        const val PLAYER = "You"
        const val SENTENCE_END = """[.!?…।"”]\s{1,3}"""

        /** Marks of the other kind may stand inside. The last one may be missing. */
        const val QUOTED = """(?:"([^"]+)"?|“([^”]+)”?)"""
    }
}
