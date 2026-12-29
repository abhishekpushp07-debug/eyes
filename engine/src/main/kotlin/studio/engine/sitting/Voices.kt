package studio.engine.sitting

import studio.engine.query.Selectors
import studio.engine.query.pinOrigin
import studio.engine.query.shownName
import studio.engine.query.sourceLabel
import studio.engine.query.visibleFragment
import studio.engine.query.visiblePins
import studio.engine.session.SessionState
import studio.engine.vm.asItStands
import studio.engine.vm.searchableText
import studio.engine.vm.sourceThread
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.Fold
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.DetailTarget
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Moment
import studio.script.model.ir.OpContext
import studio.script.model.ir.RegionAt
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import studio.script.model.ir.parts
import studio.script.model.story.RoomSpeeches
import studio.script.model.story.Sitting

/**
 * Whose word a paper is, as far as the player can know it. An unknown number is a voice of its own, whoever it is, until
 * he holds the pin that names it: the writer declares `caller = "P07"` and `P07 = "nell"`. A paper may be named the same way.
 */
internal class Voices(
    private val frame: SessionState,
    private val declared: Map<String, String>,
    /** Chats of the past whose file he has. */
    opened: Set<ThreadId> = emptySet(),
) {
    private val cast = frame.view.raw.cast
    private val held by lazy { frame.visiblePins().held }
    private val speeches by lazy { RoomSpeeches(cast) }
    private val forwards = Forwards(frame, opened)

    fun of(item: Target): String =
        when (item) {
            is Target.Message -> {
                frame.shownMessage(item)?.let { written(OpContext.InThread(item.thread), it) }
                    ?: item.toString()
            }

            is Target.Pin -> {
                pin(item.id)
            }

            is Target.Thread -> {
                chat(item.id)
            }

            else -> {
                item.paperId()?.let { paper(it.value) } ?: item.toString()
            }
        }

    /** A row of proofs has the voices of its items, in order. Words marked in a message are still its sender's. */
    fun each(answer: Target): List<String> {
        val parts = answer.parts()
        return if (parts.isEmpty()) listOf(of(answer)) else parts.flatMap(::each)
    }

    /** A name he has already seen, or null when the reason can only say that it is one hand. */
    fun label(voice: String): String? {
        val contact = contact(voice) ?: return visiblePinTitle(voice)
        return contact.name.takeIf { !contact.isNumber() && hasMet(contact.id) }
    }

    /** His name has stood over a message, at the head of a chat or before words he spoke. A seat alone names nobody. */
    fun hasMet(id: ContactId): Boolean =
        frame.view.items(OpContext.InScene).any { it.names(id) } ||
            cast.threads.any { thread ->
                val rows = if (thread.kind in NAMELESS) emptyList() else frame.view.items(OpContext.InThread(thread.id))
                val head = thread.kind != ThreadKind.GROUP && id in thread.members
                rows.any { head || it.names(id) }
            }

    private fun Item.names(id: ContactId): Boolean =
        when (this) {
            is Item.Bubble -> {
                from == id
            }

            is Item.Narration -> {
                val name = name(id)
                name != null &&
                    beats.any { beat ->
                        name in beat && speeches.hear(beat).any { it.who == id && it.called == name }
                    }
            }

            else -> {
                false
            }
        }

    /** The name in the cast, which he may not know yet. */
    fun name(id: ContactId): String? = contact(id.value)?.name

    /** The paper that speaks for itself, for it has nobody's voice. */
    fun file(voice: String): AssetId? = voice.takeIf { it.startsWith(PAPER) }?.let { AssetId(it.removePrefix(PAPER)) }

    fun isPlayer(id: ContactId): Boolean = id == frame.view.raw.player

    /** What his phone shows over a line in place of a name, or null when it shows who it is. */
    fun number(
        place: Ctx,
        from: ContactId,
    ): String? =
        when {
            contact(from.value).isNumber() -> cast.shownName(from)
            place.isMasked() && !isPlayer(from) -> frame.sourceLabel((place as OpContext.InThread).id)
            else -> null
        }

    /** Whose word it is when somebody says something here. */
    fun speaker(
        place: Ctx,
        from: ContactId,
    ): String {
        val nameless = number(place, from) != null && !contact(from.value).isNumber()
        return if (nameless) numbered((place as OpContext.InThread).id.value) else person(from.value)
    }

    /** Whoever passes a sentence on adds no voice to it. While he has not seen the first writer, all copies are one unknown. */
    private fun written(
        place: OpContext.InThread,
        message: Item.Bubble,
    ): String {
        if (!message.isPassedOn()) return speaker(place, message.from)
        val first = forwards.first(message) ?: return WORDS + message.thing()
        return speaker(first.place, first.bubble.from)
    }

    private fun visiblePinTitle(id: String): String? =
        frame.view.pack
            ?.pins
            ?.firstOrNull { it.id.value == id && it.id in held }
            ?.title

    private fun pin(id: PinId): String {
        val sender = frame.pinOrigin(id)?.let(::sender) ?: carried(id)
        // The writer's word for a pin must not name the number it was cut from, or the unknown who said it first.
        return sender?.takeIf { it.startsWith(NUMBER) || it.startsWith(WORDS) } ?: declared(id.value) ?: sender
            ?: id.value
    }

    private fun sender(source: Selectors.PinOrigin): String? {
        val place = OpContext.InThread(source.thread)
        val rows = frame.view.items(place)
        val row = rows.getOrNull(rows.binarySearchBy(source.seq) { it.seq }) as? Item.Bubble
        return row?.let { written(place, it) }
    }

    /** The message lies in an earlier episode. The chat it was cut from still tells who wrote it, unless several did. */
    private fun carried(id: PinId): String? {
        val source =
            sourceThread(
                frame.view.raw.inventory.pins[id]
                    ?.source,
            ).takeIf { id in held } ?: return null
        val others = others(source)
        val writer =
            others.singleOrNull() ?: return (NUMBER + id.value).takeIf { others.any { contact(it.value).isNumber() } }
        return speaker(OpContext.InThread(source), writer)
    }

    private fun paper(id: String): String = declared(id) ?: (PAPER + id)

    private fun chat(id: ThreadId): String =
        others(id).singleOrNull()?.let { speaker(OpContext.InThread(id), it) } ?: declared(id.value)
            ?: (CHAT + id.value)

    private fun others(id: ThreadId): List<ContactId> =
        cast.threads
            .firstOrNull { it.id == id }
            ?.members
            .orEmpty() - frame.view.raw.player

    private fun Ctx.isMasked(): Boolean =
        this is OpContext.InThread && cast.threads.any { it.id == id && it.kind == ThreadKind.UNKNOWN_NUMBER }

    private fun Contact?.isNumber(): Boolean = this?.kind == ContactKind.UNKNOWN_NUMBER

    private fun person(id: String): String = if (contact(id).isNumber()) numbered(id) else id

    private fun numbered(id: String): String = named(id) ?: (NUMBER + id)

    private fun declared(id: String): String? {
        val voice = declared[id] ?: return null
        return if (isPin(voice)) named(id) else person(voice)
    }

    /** The name behind a pin the player holds. */
    private fun named(id: String): String? = declared[id]?.takeIf { PinId(it) in held }?.let(declared::get)

    private fun isPin(id: String): Boolean =
        PinId(id) in frame.view.raw.inventory ||
            frame.view.pack
                ?.pins
                .orEmpty()
                .any { it.id.value == id }

    private fun contact(id: String) = cast.contacts.firstOrNull { it.id.value == id }

    private companion object {
        /** Outside the alphabet of ids, so none of these is ever mistaken for the contact of the same id. */
        const val NUMBER = "number:"
        const val PAPER = "paper:"
        const val CHAT = "chat:"
        const val WORDS = "words:"

        /** No name of anybody who writes here has been on his screen. A chat of the past waits for its file. */
        val NAMELESS = setOf(ThreadKind.UNKNOWN_NUMBER, ThreadKind.ARCHIVE)
    }
}

internal fun SessionState.voices(
    sitting: Sitting,
    opened: Set<ThreadId> = emptySet(),
): Voices = Voices(this, sitting.voices, opened)

/** The file or clip an item lies in. Two lines of one register are one paper. */
internal fun Target.paperId(): AssetId? =
    when (this) {
        is Target.File -> id
        is Target.Line -> file
        is LogRowTarget -> file
        is Target.Hotspot -> asset
        is DetailTarget -> asset
        is Moment -> clip
        is Stretch -> clip
        is RegionAt -> clip
        else -> null
    }

/**
 * The revealed bubble a selected message stands for: the very one, else one that is these words, else one that holds them.
 * The compiler writes the words of a message as search words, and only such words are looked for as search words.
 */
internal fun SessionState.shownMessage(message: Target.Message): Item.Bubble? {
    val rows = view.items(OpContext.InThread(message.thread)).filterIsInstance<Item.Bubble>()
    val compiled = message.fragment == Fold.normalize(message.fragment)

    fun String.key() = if (compiled) Fold.normalize(this) else asItStands()
    val words = message.fragment.key().ifEmpty { return null }
    return rows.firstOrNull { it.visibleFragment() == message.fragment }
        ?: rows.firstOrNull { it.searchableText().key() == words }
        ?: rows.firstOrNull { words in it.searchableText().key() }
}
