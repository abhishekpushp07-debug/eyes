package studio.script.compiler.bind

import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.lower.words
import studio.script.compiler.resolve.Context
import studio.script.model.Cast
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
)

/**
 * The same rule as in the room. A message speaks with its sender, a pin with the message it was cut from, anything else with
 * the voice the writer declared or else for itself. An unknown number stays a voice of its own, whoever is behind it.
 */
internal class ProofVoices(
    private val anchors: Anchors,
    private val cast: Cast,
    private val declared: Map<String, String> = emptyMap(),
    private val sources: Map<PinId, Target> = emptyMap(),
) {
    fun of(proof: Target): Voice =
        when (proof) {
            is Phrase -> of(proof.of)
            is Target.Message -> sender(proof) ?: Voice(proof.thread.value)
            is Target.Pin -> pin(proof.id)
            else -> proof.paper()?.let { paper(it.value) ?: Voice(it.value) } ?: Voice(proof.toString())
        }

    private fun pin(id: PinId): Voice {
        val origin = sources[id]?.let(::of)
        // The writer's word for a pin must not name the number it was cut from.
        return origin?.takeIf { it.heard.startsWith(NUMBER) } ?: paper(id.value) ?: origin ?: Voice(id.value)
    }

    private fun paper(id: String): Voice? {
        val voice = declared[id] ?: return null
        return if (PinId(voice) in anchors.tree.pins.pins) Voice(id, declared[voice] ?: id) else speaker(voice)
    }

    private fun sender(message: Target.Message): Voice? {
        val from = anchors.line(message)?.let { anchors.tree.resolved.speakers[it.ref] }
        return from?.let { speaker(it.value, message.thread) }
    }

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
    }
}

/** The voices of one sitting: what its writer declared, and what the pins of this episode were cut from. */
internal fun SittingScope.voices(bound: BoundSitting): ProofVoices {
    val question = anchors.items.filterIsInstance<Item.Choice>().firstOrNull()
    val sources = question?.let { file.pinSources { raw -> proof(raw, it) } }.orEmpty()
    return ProofVoices(anchors, cast, bound.sitting.voices, sources)
}

/** The line of this episode a message target stands for. */
internal fun Anchors.line(message: Target.Message): Item.Message? =
    items.filterIsInstance<Item.Message>().firstOrNull {
        val thread = tree.resolved.contexts[it.ref] as? Context.InThread
        thread?.id == message.thread && message.fragment == episode.words(it)
    }

/** What the pins of this file were cut from. A source that is no message and no paper has no voice to lend. */
internal fun BindingFile.pinSources(read: (String) -> Target?): Map<PinId, Target> =
    blocks("pin")
        .mapNotNull { pin -> pin["source"]?.let(read)?.let { PinId(pin["id"].orEmpty()) to it } }
        .toMap()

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
