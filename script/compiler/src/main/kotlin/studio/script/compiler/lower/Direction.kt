package studio.script.compiler.lower

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.SourceRef
import studio.script.compiler.bind.InteractionBinding
import studio.script.compiler.bind.Overrides
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.ir.Body
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

internal fun Overrides.routes(season: SeasonTree): Map<SourceRef, Context> =
    buildMap {
        for ((ref, binding) in choices) {
            val route = binding.route ?: continue
            val thread =
                season.resolved.threads.threads.keys
                    .find { route == "thread($it)" }
            val context =
                when {
                    route == "scene" -> Context.InScene
                    thread != null -> Context.InThread(thread)
                    else -> Context.InApp(season.apps.single { route == "app($it)" })
                }
            put(ref, context)
        }
    }

internal fun PackTimeline.direct(
    data: Overrides,
    refs: List<SourceRef>,
    player: ContactId,
): PackTimeline {
    val extra = mutableMapOf<String, JsonObject>()
    data.sounds?.let { extra["sounds"] = it }
    data.documents.forEach { extra[it.kind + "." + it.id] = it.block.data }
    val updated = interactions.toMutableList()
    val result =
        ops.mapIndexed { pc, op ->
            val ref = refs[pc]
            if (op !is Op.Enter) extra.record(data, ref, pc)
            if (op is Op.Grant && op.mode == GrantMode.MANUAL) {
                val key = "pin.$pc"
                val until = offerWindow(pc, updated, refs)
                extra[key] = JsonObject(extra[key].orEmpty() + ("until" to JsonPrimitive(until)))
            }
            val choice = data.choices[ref]
            if (op is Op.Ask) {
                if (choice != null) extra["choice.$pc"] = choice.fields()
                updated[op.interaction] = window(op, pc, choice?.until, refs, player)
            }
            if (op is Op.Say) op.bindMessage(data, ref) else op
        }
    return copy(ops = result, interactions = updated, direction = extra)
}

private fun Op.Say.bindMessage(
    data: Overrides,
    ref: SourceRef,
): Op.Say {
    val assets = data.art[ref]?.assets.orEmpty()
    val bound = if (assets.isEmpty()) this else attach(assets)
    if (data.stage[ref]?.block?.get("lockKeeps") != "true") return bound
    return bound.copy(meta = bound.meta.copy(lockKeeps = true))
}

private fun InteractionBinding.fields(): JsonObject {
    val values = block.data - setOf("at", "option", "until", "thread", "nth", "from")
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
    data.models[ref]?.let {
        this["model.$pc"] = it.block.data
        val model = "model" to JsonPrimitive(it.binding.source.asset.value)
        this["pin.$pc"] = JsonObject(this["pin.$pc"].orEmpty() + model)
    }
}

private fun PackTimeline.closeIndex(
    pc: Int,
    until: SourceRef?,
    refs: List<SourceRef>,
): Int =
    (pc.inc()..ops.lastIndex).firstOrNull {
        if (until == null) ops[it] is Op.Enter else refs[it] == until
    } ?: ops.lastIndex

private fun PackTimeline.window(
    op: Op.Ask,
    pc: Int,
    until: SourceRef?,
    refs: List<SourceRef>,
    player: ContactId,
): InteractionDef {
    val interaction = interactions[op.interaction]
    if (!interaction.canExpire()) return interaction
    val end = closeIndex(pc, until, refs)
    val action = until == null && interaction.present == Presentation.ACTION
    return interaction.closing(if (action) actionWindow(pc, end, player) else end)
}

/** A conditional offer has the same window as the action that made it available. */
private fun PackTimeline.offerWindow(
    pc: Int,
    updated: List<InteractionDef>,
    refs: List<SourceRef>,
): Int {
    val previous = ops.getOrNull(pc.dec()) as? Op.Ask
    val action = previous?.let { updated[it.interaction] }
    return action?.takeIf { it.present == Presentation.ACTION }?.closesAt ?: closeIndex(pc, null, refs)
}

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
