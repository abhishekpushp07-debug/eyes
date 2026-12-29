package studio.engine.sitting

import studio.engine.query.pinOrigin
import studio.engine.query.visiblePins
import studio.engine.session.SessionState
import studio.engine.vm.searchableText
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.Fold
import studio.kernel.PinId
import studio.kernel.ThreadId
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

/**
 * Whose word a paper is, as far as the player can know it. An unknown number is a voice of its own, whoever it is, until
 * he holds the pin that names it: the writer declares `caller = "P07"` and `P07 = "nell"`. A paper may be named the same way.
 */
internal class Voices(
    private val frame: SessionState,
    private val declared: Map<String, String>,
) {
    private val cast = frame.view.raw.cast
    private val held by lazy { frame.visiblePins().held }

    fun of(item: Target): String =
        when (item) {
            is Target.Message -> frame.shownMessage(item)?.let { speaker(item.thread, it.from) } ?: item.toString()
            is Target.Pin -> pin(item.id)
            is Target.Thread -> chat(item.id)
            else -> item.paperId()?.let { paper(it.value) } ?: item.toString()
        }

    /** A row of proofs has the voices of its items, in order. Words marked in a message are still its sender's. */
    fun each(answer: Target): List<String> {
        val parts = answer.parts()
        return if (parts.isEmpty()) listOf(of(answer)) else parts.flatMap(::each)
    }

    /** A name he has already seen, or null when the reason can only say that it is one hand. */
    fun label(voice: String): String? {
        val contact = contact(voice) ?: return visiblePinTitle(voice)
        return contact.name.takeUnless { contact.kind == ContactKind.UNKNOWN_NUMBER }
    }

    private fun visiblePinTitle(id: String): String? =
        frame.view.pack
            ?.pins
            ?.firstOrNull { it.id.value == id && it.id in held }
            ?.title

    private fun pin(id: PinId): String {
        val origin = frame.pinOrigin(id)
        val sender =
            origin?.let { source ->
                val rows = frame.view.items(OpContext.InThread(source.thread))
                val row = rows.getOrNull(rows.binarySearchBy(source.seq) { it.seq }) as? Item.Bubble
                row?.let { speaker(source.thread, it.from) }
            }
        // The writer's word for a pin must not name the number it was cut from.
        return sender?.takeIf { it.startsWith(NUMBER) } ?: declared(id.value) ?: sender ?: id.value
    }

    private fun paper(id: String): String = declared(id) ?: id

    private fun chat(id: ThreadId): String {
        val others =
            cast.threads
                .firstOrNull { it.id == id }
                ?.members
                .orEmpty() - frame.view.raw.player
        return others.singleOrNull()?.let { speaker(id, it) } ?: paper(id.value)
    }

    private fun speaker(
        thread: ThreadId,
        from: ContactId,
    ): String {
        val masked = cast.threads.any { it.id == thread && it.kind == ThreadKind.UNKNOWN_NUMBER }
        val contact = contact(from.value)
        return if (masked && from != frame.view.raw.player && contact?.kind != ContactKind.UNKNOWN_NUMBER) {
            number(thread.value)
        } else {
            person(from.value)
        }
    }

    private fun person(id: String): String = if (contact(id)?.kind == ContactKind.UNKNOWN_NUMBER) number(id) else id

    private fun number(id: String): String = named(id) ?: (NUMBER + id)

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
        /** Outside the alphabet of ids, so a number is never mistaken for the contact behind it. */
        const val NUMBER = "number:"
    }
}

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

/** The revealed bubble a selected message stands for: the first that holds its words, as in the machine. */
internal fun SessionState.shownMessage(message: Target.Message): Item.Bubble? {
    val key = Fold.normalize(message.fragment)
    if (key.isEmpty()) return null
    return view.items(OpContext.InThread(message.thread)).firstOrNull {
        it is Item.Bubble && key in Fold.normalize(it.searchableText())
    } as? Item.Bubble
}
