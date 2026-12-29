package studio.script.compiler.lower

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.PlaceId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.PinRegistry
import studio.script.compiler.resolve.SeasonTree
import studio.script.compiler.resolve.authoredClock
import studio.script.compiler.sem.EventGrammar
import studio.script.model.Cast
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ToolMisses
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PageDef
import studio.script.model.ir.PinDef

internal data class PackTimeline(
    val ops: List<Op>,
    val interactions: List<InteractionDef>,
    val pages: List<PageDef>,
    val direction: Map<String, kotlinx.serialization.json.JsonObject> = emptyMap(),
    val firstAuthoredTime: StoryClock? = null,
)

/** Use the emitted context. A location leaves its preceding thread even without a new heading. */
internal fun SeasonTree.openingClock(
    item: Item,
    context: OpContext,
    cast: Cast,
    grammar: EventGrammar,
): StoryClock? {
    if (item.authoredClock(grammar::classify) == null) return null
    if (context is OpContext.InThread) {
        val thread = resolved.threads.threads[context.id] ?: cast.threads.find { it.id == context.id }
        if (thread?.kind == ThreadKind.ARCHIVE) return null
    }
    return resolved.times[item.ref]?.clock
}

@Suppress("LongParameterList")
internal fun makePack(
    manifest: TitleManifest,
    season: SeasonId,
    ast: EpisodeAst,
    timeline: PackTimeline,
    pins: PinRegistry,
    places: Map<PlaceId, String>,
): EpisodePack {
    val header =
        PackHeader(
            manifest.id,
            season,
            ast.number,
            ast.title,
            ast.date,
            ast.logline,
            engineApi = manifest.engineApi,
        )
    // With the later papers in it, every new chapter would also restart the saves of this one.
    val entries =
        pins
            .upTo(ast.number)
            .values
            .map { PinDef(it.pin.id, it.pin.title, it.pin.description) }
    val pack =
        EpisodePack(
            header,
            timeline.ops,
            timeline.interactions,
            timeline.pages,
            entries,
            places,
            direction = timeline.missDefaults(manifest.toolMiss),
        )
    return pack.withFirstAuthoredTime(timeline.firstAuthoredTime).withHashes()
}

/** Keep older packs byte-identical. Only a bound question can need an alternative to its targets. */
internal fun PackTimeline.missDefaults(defaults: ToolMisses): Map<String, JsonObject> {
    if (defaults == ToolMisses()) return direction
    val result = direction.toMutableMap()
    ops.forEachIndexed { pc, op ->
        if (op !is Op.Ask) return@forEachIndexed
        val key = "choice.$pc"
        val fields = direction[key] ?: return@forEachIndexed
        val rule = defaults[interactions[op.interaction].tool] ?: return@forEachIndexed
        result[key] = rule.applyTo(fields)
    }
    return result
}

private fun ToolMisses.Rule.applyTo(fields: JsonObject): JsonObject {
    val merged = fields.toMutableMap()
    if (listOf("missLimit", "optionPolicy", "optionDelayMs").none(fields::containsKey)) {
        limit?.let { merged["missLimit"] = JsonPrimitive(it) }
        optionPolicy?.let { merged["optionPolicy"] = JsonPrimitive(it) }
        optionDelayMs?.let { merged["optionDelayMs"] = JsonPrimitive(it) }
    }
    cost?.let { merged.putIfAbsent("missCost", JsonPrimitive(it)) }
    line?.let { merged.putIfAbsent("missLine", JsonPrimitive(it)) }
    return JsonObject(merged)
}
