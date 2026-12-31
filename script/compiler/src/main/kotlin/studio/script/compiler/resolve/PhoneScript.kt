package studio.script.compiler.resolve

import studio.kernel.ContactId
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.read.TitleSource
import studio.script.compiler.sem.DOUBLE
import studio.script.compiler.sem.EventGrammar
import studio.script.compiler.sem.EventKinds
import studio.script.compiler.sem.STOPS
import studio.script.compiler.sem.plain
import studio.script.compiler.sem.roles
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.groupContact
import studio.script.model.story.Device

/** The script as each phone shows it: a conversation for every heading and phone, and its owner as the player in every line. */
internal class PhoneScript(
    private val source: TitleSource,
    private val phones: PhoneCast,
) {
    private val cast = source.written
    private val grammar = EventGrammar(source.manifest)

    fun settle(episode: EpisodeAst): EpisodeAst {
        val notes = phones.notes(episode)
        val items =
            episode.items.map { item ->
                phones.turnAt(notes, item.ref.line)?.let { on(it.device, item) } ?: item
            }
        return episode.copy(items = items)
    }

    private fun on(
        device: Device,
        item: Item,
    ): Item =
        when (item) {
            is Item.ThreadSwitch -> {
                if (phones.isApp(item.name)) item else item.copy(name = phones.conversation(device, item.name))
            }

            is Item.Message -> {
                if (phones.owns(device, item.who)) item.copy(who = source.manifest.vocab.me, me = true) else item
            }

            is Item.Event -> {
                item.copy(text = event(device, item.text.replace(dots, "$1…")))
            }

            is Item.Choice -> {
                item.copy(options = item.options.map { it.copy(outcome = answer(device, it.outcome)) })
            }

            else -> {
                item
            }
        }

    /** Between quotes stand the words of the story. The owner is named where a line of the answer begins, and nowhere else. */
    private fun answer(
        device: Device,
        text: String,
    ): String {
        val names = names(device).ifEmpty { return text }.joinToString("|", transform = Regex::escape)
        return text.replace(Regex("$QUOTED|$BEGINS(?:$names)(?:(?=: [$DOUBLE])|$TYPING)")) {
            when {
                it.value.first() in DOUBLE -> it.value
                it.value.endsWith(TYPING) -> YOU_TYPE
                else -> YOU
            }
        }
    }

    /** The phone knows its owner by that word too, whoever types, comes, goes or is brought in. */
    private fun event(
        device: Device,
        text: String,
    ): String {
        val event = grammar.classify(text)
        val people = event.fields.people()
        if (names(device).isEmpty() || people.none { cast.means(it, device.owner) }) return text
        if (event.kind == EventKinds.TYPING_START) return text.plain().replace(people.first() + TYPING, YOU_TYPE)
        if (!event.kind.startsWith("group.")) return text
        // All names at once and the longest first, so that a name within another one stays whole.
        val names = people.sortedByDescending { it.length }.joinToString("|", transform = Regex::escape)
        return text.plain().replace(Regex("(?<!$LETTER)(?:$names)(?!$LETTER)")) {
            if (cast.means(it.value, device.owner)) YOU else it.value
        }
    }

    /** None where the contact ME owns the phone, who is the player in every line already. */
    private fun names(device: Device): List<String> =
        cast.contacts
            .find { it.id == device.owner && it.kind != ContactKind.ME }
            ?.let { it.aliases + it.name }
            .orEmpty()

    private companion object {
        const val YOU = "You"
        const val TYPING = " is typing…"
        const val YOU_TYPE = "$YOU are typing…"

        /** A keyboard has no key for the one sign. */
        val dots = Regex("( (?:is|are) typing)\\.\\.\\.$")
        const val QUOTED = "[$DOUBLE][^$DOUBLE]*[$DOUBLE]"

        /** Where a line within an answer begins, as [studio.script.compiler.sem.Beats] reads it. */
        const val BEGINS = "(?<=^|[·*$STOPS] {1,3})"

        /** A vowel sign of Hindi is a mark and no letter, and it makes another name. */
        const val LETTER = "[\\p{L}\\p{M}\\p{N}]"
    }
}

/** The people an event speaks of, by the names its line gives them. */
internal fun Map<String, String>.people(): List<String> =
    filterKeys { it in roles }.values.flatMap { it.split(',') }.map(String::trim)

/** Whether this name in an event stands for [contact]. */
internal fun Cast.means(
    name: String,
    contact: ContactId,
): Boolean = groupContact(name)?.id == contact
