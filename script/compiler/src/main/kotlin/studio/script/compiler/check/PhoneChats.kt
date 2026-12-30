package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.emit.memberLabels
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.PhoneCast
import studio.script.compiler.resolve.Turn
import studio.script.compiler.sem.EventGrammar
import studio.script.compiler.sem.EventKinds
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.groupContact
import studio.script.model.ir.SysEvent

/** Every conversation belongs on the phone it is opened on. Who has joined a group in one episode is in it in the next. */
internal class PhoneChats(
    private val input: SeasonInput,
    private val phones: PhoneCast,
) {
    private val written = input.source.written
    private val player = written.contacts.find { it.kind == ContactKind.ME }?.id
    private val grammar = EventGrammar(input.source.manifest)
    private val contexts = input.tree.resolved.contexts
    private val tools = input.source.manifest.vocab.tools
    private val alone =
        phones.cast.threads
            .filter { it.kind in people && (it.members - setOfNotNull(player)).isEmpty() }
            .map { it.written }
    private val joined = mutableSetOf<Pair<String, ContactId>>()

    fun check(scene: PhoneScene): List<Problem> {
        var last: Turn? = null
        var heading: Item.ThreadSwitch? = null
        return scene.items.mapNotNull { item ->
            val turn = scene.turn(item.ref) ?: return@mapNotNull null
            if (turn != last) heading = null
            last = turn
            if (item is Item.ThreadSwitch) heading = item
            read(turn, item, heading)
        }
    }

    private fun read(
        turn: Turn,
        item: Item,
        heading: Item.ThreadSwitch?,
    ): Problem? {
        val chat = heading?.name.orEmpty().substringAfter('/')
        return when (item) {
            is Item.ThreadSwitch -> nobody(turn, item, chat)

            is Item.Event -> null.also { join(turn, item, chat) }

            // Its question would go to the chat that was open last, which may lie on another phone.
            is Item.Choice -> homeless(item.ref).takeIf { heading == null && item.needsChat() }

            is Item.Message -> heading?.let { outsider(turn, it, chat) }

            else -> null
        }
    }

    /** A chat with nobody but the owner of the phone in it: the note above is missing, or the name is new. */
    private fun nobody(
        turn: Turn,
        item: Item.ThreadSwitch,
        name: String,
    ): Problem? {
        if (item.name !in alone || meant(turn, name)) return null
        val elsewhere = phones.elsewhere(turn.device, name)
        val message =
            if (elsewhere == null) {
                "Nobody but the owner of the phone '${turn.device.id}' is in '$name'. " +
                    "Is the PHONE note above it right? Else declare the chat in cast.toml, with members = ['$player'] for notes."
            } else {
                "The id '$elsewhere' in cast.toml keeps '$name' on one phone. " +
                    "Rename the id, so that it does not begin with a phone, and the chat is on every phone that opens it."
            }
        return unsure(message, item.ref)
    }

    /** A chat with oneself, which cast.toml has to say: for this phone, or with nobody but ME in it. */
    private fun meant(
        turn: Turn,
        name: String,
    ): Boolean =
        written.threads.any { chat ->
            chat.written == name && (chat.id in phones.conversations(turn.device.id) || chat.members == listOf(player))
        }

    private fun join(
        turn: Turn,
        item: Item.Event,
        group: String,
    ) {
        val event = grammar.classify(item.text)
        if (event.kind !in arrivals) return
        for (label in SysEvent(event.kind, event.fields).memberLabels()) {
            val who = written.groupContact(label)?.id ?: continue
            joined.add(group to if (who == player) turn.device.owner else who)
        }
    }

    private fun outsider(
        turn: Turn,
        heading: Item.ThreadSwitch,
        group: String,
    ): Problem? {
        val owner = turn.device.owner
        // One word for each group and person is enough.
        if (!phones.outside(turn.device, group) || !joined.add(group to owner)) return null
        val message =
            "'$owner' is not in '$group'. Name them in the members of cast.toml, or let somebody bring them in first."
        return unsure(message, heading.ref)
    }

    /** The glass of a shut phone asks for its code before any chat is open. */
    private fun Item.Choice.needsChat(): Boolean =
        contexts[ref] == Context.InScene && tools[prompt.substringBefore('·').trim()] != UNLOCK

    private fun homeless(ref: SourceRef) =
        unsure("Write the heading of its chat above this question. A change of phone closes the one before.", ref)

    private fun unsure(
        message: String,
        ref: SourceRef,
    ) = fault(ProblemCode.STORY_PHONE_UNSURE, message, ref)

    private companion object {
        const val UNLOCK = "unlock"
        val people = setOf(ThreadKind.CHAT, ThreadKind.SMS, ThreadKind.UNKNOWN_NUMBER, ThreadKind.GROUP)
        val arrivals = setOf(EventKinds.GROUP_ADDED, EventKinds.GROUP_JOINED, EventKinds.GROUP_CREATED)
    }
}
