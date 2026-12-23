package studio.script.compiler.lower

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.SourceRef
import studio.script.compiler.bind.InteractionBinding
import studio.script.compiler.bind.Overrides
import studio.script.model.ir.Body
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

internal fun PackTimeline.direct(
    data: Overrides,
    refs: List<SourceRef>,
    player: ContactId,
): PackTimeline {
    val extra = mutableMapOf<String, JsonObject>()
    data.documents.forEach { extra[it.kind + "." + it.id] = it.block.data }
    val updated = interactions.toMutableList()
    val result =
        ops.mapIndexed { pc, op ->
            val ref = refs[pc]
            if (op !is Op.Enter) extra.record(data, ref, pc)
            val choice = data.choices[ref]
            if (op is Op.Ask) {
                if (choice != null) extra["choice.$pc"] = choice.fields()
                val interaction = interactions[op.interaction]
                if (interaction.canExpire()) {
                    val end = closeIndex(pc, choice?.until, refs)
                    val until =
                        if (choice?.until == null && interaction.present == Presentation.ACTION) {
                            actionWindow(pc, end, player)
                        } else {
                            end
                        }
                    updated[op.interaction] = interaction.closing(until)
                }
            }
            val assets = data.art[ref]?.assets.orEmpty()
            if (op is Op.Say && assets.isNotEmpty()) op.attach(assets) else op
        }
    return copy(ops = result, interactions = updated, direction = extra)
}

private fun InteractionBinding.fields(): JsonObject {
    val values = block.data - setOf("at", "option", "until", "thread")
    val option = onTimeout ?: return JsonObject(values)
    return JsonObject(values + ("onTimeout" to JsonPrimitive(option)))
}

private fun MutableMap<String, JsonObject>.record(
    data: Overrides,
    ref: SourceRef,
    pc: Int,
) {
    data.stage[ref]?.let { this["stage.$pc"] = JsonObject(it.block.data - "at") }
    data.art[ref]?.let { this["art.$pc"] = JsonObject(it.block.data - "at") }
    data.pins[ref]?.let { this["pin.$pc"] = it.block.data }
}

private fun PackTimeline.closeIndex(
    pc: Int,
    until: SourceRef?,
    refs: List<SourceRef>,
): Int =
    (pc.inc()..ops.lastIndex).firstOrNull {
        if (until == null) ops[it] is Op.Enter else refs[it] == until
    } ?: ops.lastIndex

/** A manual find in a short scene needs one opportunity to open the chat before it disappears. */
private fun PackTimeline.actionWindow(
    pc: Int,
    end: Int,
    player: ContactId,
): Int {
    val next = ops.getOrNull(pc.inc()) as? Op.Grant ?: return end
    if (next.mode != GrantMode.MANUAL) return end
    val stop =
        (pc.inc()..ops.lastIndex).firstOrNull { index ->
            when (val op = ops[index]) {
                is Op.Say -> op.from == player
                is Op.Ask -> interactions[op.interaction].resolve != Resolution.OPTIONAL
                is Op.Page -> true
                else -> false
            }
        } ?: return end
    return maxOf(end, stop.inc())
}

private fun InteractionDef.canExpire(): Boolean =
    resolve == Resolution.OPTIONAL || (present == Presentation.PROOF && resolve != Resolution.COMMIT)

private fun InteractionDef.closing(end: Int): InteractionDef =
    InteractionDef(present, tool, resolve, prompt, anchor, options, end)

private fun Op.Say.attach(names: List<String>): Op.Say {
    val media = body as? Body.Media ?: return this
    val attached = names.map { AssetId(it) }
    val next = with(media) { Body.Media(kind, count, seconds, caption, transcript, attached) }
    return copy(body = next)
}
