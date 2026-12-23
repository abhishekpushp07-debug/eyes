package studio.script.compiler.lower

import kotlinx.serialization.json.JsonObject
import studio.kernel.AssetId
import studio.kernel.SourceRef
import studio.script.compiler.bind.Overrides
import studio.script.model.ir.Body
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

internal fun PackTimeline.direct(
    data: Overrides,
    refs: List<SourceRef>,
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
                if (choice != null) {
                    val fields = choice.block.data - setOf("at", "option", "until", "thread")
                    extra["choice.$pc"] = JsonObject(fields)
                }
                val interaction = interactions[op.interaction]
                if (interaction.canExpire()) {
                    val end = closeIndex(pc, choice?.until, refs)
                    updated[op.interaction] = interaction.closing(end)
                }
            }
            val assets = data.art[ref]?.assets.orEmpty()
            if (op is Op.Say && assets.isNotEmpty()) op.attach(assets) else op
        }
    return copy(ops = result, interactions = updated, direction = extra)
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
