package studio.script.compiler.resolve

import studio.kernel.ContactId
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.read.TitleSource
import studio.script.compiler.sem.EventGrammar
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
                item.copy(text = joining(device, typing(device, item.text)))
            }

            is Item.Choice -> {
                item.copy(options = item.options.map { it.copy(outcome = said(device, typing(device, it.outcome))) })
            }

            else -> {
                item
            }
        }

    private fun said(
        device: Device,
        text: String,
    ) = names(device).fold(text) { all, name -> all.replace(Regex("$EDGE${Regex.escape(name)}(?=: \")"), YOU) }

    private fun typing(
        device: Device,
        text: String,
    ) = names(device).fold(text) { all, name ->
        all.replace(Regex("$EDGE${Regex.escape(name)} is typing…"), "$YOU are typing…")
    }

    /** Groups know the player by that word too, whoever comes, goes or is brought in. */
    private fun joining(
        device: Device,
        text: String,
    ): String {
        val event = grammar.classify(text)
        if (!event.kind.startsWith("group.") || names(device).isEmpty()) return text
        val own = event.fields.people().filter { cast.means(it, device.owner) }
        return own.fold(text) { all, name -> all.replace(Regex("$EDGE${Regex.escape(name)}(?![\\p{L}\\p{N}])"), YOU) }
    }

    /** None where the contact ME owns the phone, who is the player in every line already. */
    private fun names(device: Device): List<String> =
        cast.contacts
            .find { it.id == device.owner && it.kind != ContactKind.ME }
            ?.let { it.aliases + it.name }
            .orEmpty()

    private companion object {
        const val YOU = "You"
        const val EDGE = "(?<![\\p{L}\\p{N}])"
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

private val roles = setOf("who", "who2", "actor", "target", "member", "members", "contact")
