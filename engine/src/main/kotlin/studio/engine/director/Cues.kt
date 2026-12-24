package studio.engine.director

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.script.model.ContactKind
import studio.script.model.pack.TitlePack

/** Signals are requests only. A slow or missing listener must never delay the reveal loop. */
internal class CueBus {
    private val queue =
        MutableSharedFlow<Cue>(
            extraBufferCapacity = CAPACITY,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
    val events: SharedFlow<Cue> = queue.asSharedFlow()

    fun publish(
        cue: Cue?,
        paused: Boolean,
    ) {
        if (!paused && cue != null) queue.tryEmit(cue)
    }

    private companion object {
        const val CAPACITY = 32
    }
}

internal data class ItemSignals(
    val cue: Cue?,
    val tension: Tension?,
    val ambient: Ambient?,
)

internal fun TitlePack.signals(
    context: Ctx,
    item: Item,
    focus: Ctx?,
    stage: JsonObject?,
    changedContext: Boolean,
): ItemSignals {
    val id = (stage?.get("cue") as? JsonPrimitive)?.content ?: defaultCue(item, context == focus)
    val tension = (stage?.get("tension") as? JsonPrimitive)?.doubleOrNull?.let(::Tension)
    val ambient = (stage?.get("ambient") as? JsonPrimitive)?.content
    val reset = changedContext || item is Item.SceneHeader
    return ItemSignals(
        id?.takeUnless { it == NONE }?.let { Cue(it, context) },
        tension,
        ambient?.let(::Ambient) ?: if (reset) Ambient(NONE) else null,
    )
}

private fun TitlePack.defaultCue(
    item: Item,
    focused: Boolean,
): String? =
    when (item) {
        is Item.Bubble -> {
            when {
                cast.contacts.any { it.id == item.from && it.kind == ContactKind.ME } -> "message.sent"
                focused -> "message.incoming"
                else -> "message.elsewhere"
            }
        }

        is Item.Pill -> {
            eventCue(item.event.kind)
        }

        is Item.PinDrop -> {
            "pin.saved"
        }

        is Item.CardEarned -> {
            "card.earned"
        }

        else -> {
            null
        }
    }

private fun eventCue(kind: String): String? =
    when {
        kind == "group.removed" -> "member.removed"
        kind == "reminder" -> "reminder"
        kind.startsWith("call.") -> "call"
        else -> null
    }

internal fun endingCue(context: Ctx): Cue = Cue("episode.end", context)

private const val NONE = "none"
