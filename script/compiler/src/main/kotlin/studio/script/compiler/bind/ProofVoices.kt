package studio.script.compiler.bind

import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.lower.words
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.saysTheSame
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.DetailTarget
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Moment
import studio.script.model.ir.Phrase
import studio.script.model.ir.RegionAt
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target

/** Whose word a proof is: as far as the bench can hear it, and whose it is in truth. */
internal data class Voice(
    val heard: String,
    val person: String = heard,
    /** All that the bench may hear, when it depends on what the player has read by then. */
    val names: Set<String> = setOf(heard),
) {
    /** On some road the bench would send the two back as one voice. */
    fun mayBe(other: Voice): Boolean = names.any { it in other.names }

    /** Who is behind both, for the sentence the writer reads. */
    fun shared(other: Voice): String =
        if (person == other.person) "are $person" else "may be ${names.first { it in other.names }}"
}

/**
 * The same rule as in the room. A message speaks with its sender, a pin with the message it was cut from, anything else with
 * the voice the writer declared or else for itself. An unknown number stays a voice of its own, whoever is behind it. Who
 * passes a sentence on adds no voice to it: it speaks with its first writer.
 */
internal class ProofVoices(
    private val scope: TargetScope,
    private val declared: Map<String, String> = emptyMap(),
    /** Pins of earlier episodes. */
    private val carried: Map<PinId, Voice> = emptyMap(),
) {
    private val anchors = scope.anchors
    private val cast = anchors.tree.cast
    private val writers = FirstWriters(scope)

    /** What the pins of this file were cut from. A source that is no message and no paper has no voice to lend. */
    private val sources: Map<PinId, String> =
        scope.file
            .blocks("pin")
            .mapNotNull { pin -> pin["source"]?.let { PinId(pin["id"].orEmpty()) to it } }
            .toMap()

    /** The voice of a proof as the writer has written it. */
    fun of(written: String): Voice? = read(written, ::laid)

    private fun read(
        written: String,
        voice: (Item.Message) -> Voice?,
    ): Voice? = anchors.quoted(written)?.let(voice) ?: scope.target(written, anchors.top())?.let(::of)

    fun of(proof: Target): Voice =
        when (proof) {
            is Phrase -> of(proof.of)
            is Target.Message -> anchors.line(proof)?.let(::laid) ?: Voice(proof.thread.value)
            is Target.Pin -> pin(proof.id)
            else -> proof.paper()?.let { paper(it.value) ?: Voice(it.value) } ?: Voice(proof.toString())
        }

    /**
     * The voices of these pins in a later episode. The room has only the chat they were cut from by then, so it may also
     * take the one who passed a sentence on for its writer.
     */
    fun later(): Map<PinId, Voice> =
        sources.mapValues { (id, source) ->
            val place = anchors.quoted(source)?.let(anchors::chat)
            val chat = cast.threads.firstOrNull { it.id == place }
            val other =
                chat?.members?.singleOrNull { member ->
                    cast.contacts.none { it.id == member && it.isPlayer() }
                }
            val sender = other?.let { speaker(it.value, chat.id) }
            pin(id).let { it.copy(names = it.names + sender?.names.orEmpty()) }
        }

    private fun pin(id: PinId): Voice {
        val origin = sources[id]?.let { read(it, ::sender) }
        val named = paper(id.value)
        return when {
            origin == null -> {
                named ?: carried[id] ?: Voice(id.value)
            }

            // The writer's word for a pin must not name the number it was cut from.
            origin.heard.startsWith(NUMBER) -> {
                origin
            }

            origin.heard.startsWith(WORDS) || origin.names.size > ONE -> {
                origin.copy(
                    names =
                        origin.names + named?.names.orEmpty(),
                )
            }

            else -> {
                named ?: origin
            }
        }
    }

    private fun paper(id: String): Voice? {
        val voice = declared[id] ?: return null
        return if (PinId(voice) in anchors.tree.pins.pins) Voice(id, declared[voice] ?: id) else speaker(voice)
    }

    /** Of two bubbles with the same words in one chat the room takes the first, whichever was meant. */
    private fun laid(line: Item.Message): Voice? {
        val chat = anchors.chat(line)
        val inChat = anchors.items.filterIsInstance<Item.Message>().filter { anchors.chat(it) == chat }
        val first = sender(inChat.first(line::saysTheSame))
        return sender(line)?.let { it.copy(names = it.names + first?.names.orEmpty()) }
    }

    private fun sender(line: Item.Message): Voice? {
        val copy = writers.of(line)
        if (copy == null) {
            return anchors.tree.resolved.speakers[line.ref]
                ?.let { speaker(it.value, anchors.chat(line)) }
        }
        val known = copy.writers.map { speaker(it.who.value, it.thread) }
        val nobody = Voice(WORDS + copy.words, "one forwarded message, \"${copy.words}\"").takeIf { copy.unknown }
        val all = known + listOfNotNull(nobody)
        return all.first().copy(names = all.mapTo(mutableSetOf()) { it.heard })
    }

    private fun Contact.isPlayer(): Boolean = kind == ContactKind.ME

    private fun speaker(
        id: String,
        thread: ThreadId? = null,
    ): Voice {
        val kind = cast.contacts.find { it.id == ContactId(id) }?.kind
        val masked = thread != null && cast.threads.any { it.id == thread && it.kind == ThreadKind.UNKNOWN_NUMBER }
        return when {
            kind == ContactKind.UNKNOWN_NUMBER -> Voice(NUMBER + id, declared[id]?.let { declared[it] ?: it } ?: id)
            masked && kind != ContactKind.ME -> Voice(NUMBER + thread.value, id)
            else -> Voice(id)
        }
    }

    private companion object {
        /** Outside the alphabet of ids, so a number is never mistaken for the person behind it. */
        const val NUMBER = "number:"
        const val WORDS = "words:"
        const val ONE = 1
    }
}

private fun Anchors.chat(line: Item.Message): ThreadId? = (tree.resolved.contexts[line.ref] as? Context.InThread)?.id

private fun Anchors.top() = SourceRef(episode.entry.file, FIRST_LINE)

private const val FIRST_LINE = 1

/** The line of the script that is quoted here. The phone shows no `[forwarded]`, so it may be missing before the words. */
private fun Anchors.quoted(written: String): Item.Message? {
    if (!written.startsWith("message(")) return null
    val ways = listOf("", "[forwarded] ", "[forwarded: ").map { written.replaceFirst("\"", "\"$it") }
    return ways.firstNotNullOfOrNull { at(it, top()).getOrNull() as? Item.Message }
}

/** The line of this episode a message target stands for. */
internal fun Anchors.line(message: Target.Message): Item.Message? =
    items.filterIsInstance<Item.Message>().firstOrNull {
        val thread = tree.resolved.contexts[it.ref] as? Context.InThread
        thread?.id == message.thread && message.fragment == episode.words(it)
    }

/** The file or clip an item lies in. Two lines of one register are one paper. */
internal fun Target.paper(): AssetId? =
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
