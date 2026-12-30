package studio.script.model.story

import studio.kernel.ContactId
import studio.script.model.Cast
import studio.script.model.ContactKind

/**
 * Words spoken aloud in a room, as a clerk takes them down. [called] is the name the script used, perhaps not the person's own.
 * [places] tells where in the trimmed beat they stand, name and quotation marks and all.
 */
public class RoomSpeech(
    public val who: ContactId,
    public val called: String,
    public val words: String,
    public val places: List<IntRange> = emptyList(),
)

/**
 * Hears beats in their order. What stands right before a quotation tells whose it is:
 * - `Name:` at the start or at a break of the sentence begins a speech of its own. In `Nell turns to Chair: "..."` nobody
 *   the clerk can be sure of speaks;
 * - nothing, or a break of the sentence, lets the last speaker go on, in one line when it is the same beat;
 * - a word (`The sign says "open"`) or a colon (`A stranger: "..."`) makes it no speech, and after a colon nobody goes on:
 *   the next words are not put into a wrong mouth.
 */
public class RoomSpeeches(
    cast: Cast,
) {
    /** Of two people with one name the first is meant, as everywhere else in the script. */
    private val names =
        cast.contacts
            .filter { it.kind == ContactKind.ME }
            .map { PLAYER to it.id }
            .plus(cast.contacts.flatMap { contact -> (contact.aliases + contact.name).map { it to contact.id } })
            .reversed()
            .toMap()
    private val quotation =
        names.keys
            .filter { it.isNotBlank() }
            .sortedByDescending { it.length }
            .joinToString(
                "|",
                prefix = "(?:(?<=^|[$BREAKS]\\s{0,3})(",
                postfix = ")\\s*:\\s*)?$QUOTED",
            ) { Regex.escape(it) }
            .toRegex()
    private var last: String? = null

    /** Whatever comes now has nothing to do with what was said before. */
    public fun startAnew() {
        last = null
    }

    /** [lost] takes each quotation that stands where somebody could be speaking, and nobody known does. */
    public fun hear(
        beat: String,
        lost: (String) -> Unit = {},
    ): List<RoomSpeech> {
        val text = beat.trim()
        val said = mutableListOf<RoomSpeech>()
        for (match in quotation.findAll(text)) {
            val (name, straight, curled) = match.destructured
            val words = (straight + curled).trim()
            val before = text.take(match.range.first).trimEnd()
            val called = speaker(name, before)
            if (called == null && (before.endsWith(':') || before.mayGoOn())) lost(match.value)
            if (called == null || words.isEmpty()) continue
            val line = said.lastOrNull()?.takeIf { name.isEmpty() && it.called == called }
            if (line == null) {
                said += RoomSpeech(names.getValue(called), called, words, listOf(match.range))
            } else {
                said[said.lastIndex] =
                    RoomSpeech(line.who, called, "${line.words} $words", line.places.plusElement(match.range))
            }
        }
        return said
    }

    /** The name of whoever says it, if it is said at all. */
    private fun speaker(
        name: String,
        before: String,
    ): String? {
        if (name.isNotEmpty()) {
            last = name
        } else if (before.endsWith(':')) {
            last = null
        }
        return last.takeIf { name.isNotEmpty() || before.mayGoOn() }
    }

    private fun String.mayGoOn() = isEmpty() || last() in BREAKS

    private companion object {
        /** How the script calls the player. */
        const val PLAYER = "You"

        /** A sentence ends here or takes a breath, or a quotation has just been closed. */
        const val BREAKS = """.!?…।॥,—–)"”"""

        /** Marks of the other kind may stand inside. The last one may be missing. */
        const val QUOTED = """(?:"([^"]+)"?|“([^”]+)”?)"""
    }
}
