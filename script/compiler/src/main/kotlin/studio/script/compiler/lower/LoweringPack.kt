package studio.script.compiler.lower

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.PinId
import studio.kernel.PlaceId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.report.Abilities
import studio.script.compiler.report.NeedKind
import studio.script.compiler.report.NeedState
import studio.script.compiler.resolve.PinRecord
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
import studio.script.model.pack.StructureHash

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

    fun pack(papers: Map<PinId, PinRecord>) =
        EpisodePack(
            header,
            timeline.ops,
            timeline.interactions,
            timeline.pages,
            papers.values.map { PinDef(it.pin.id, it.pin.title, it.pin.description) },
            places,
            direction = timeline.missDefaults(manifest.toolMiss).openLists(timeline),
        ).withFirstAuthoredTime(timeline.firstAuthoredTime)

    // With the later papers in it, every new chapter would restart the saves of this one.
    val own = pack(pins.upTo(ast.number))
    val whole = pack(pins.pins)
    val moved = own.pins.size < whole.pins.size
    return (if (moved) own.withFormerStructure(StructureHash.of(whole)) else own).withHashes()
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

/**
 * A tool whose phase is still to come can be bound already, and a word can be misspelt or missing in the list. No hand can use
 * such a tool, so nobody can miss with it either: whatever its binding says of misses or of a while, its list of answers is
 * open at once. A list that comes after a while would name only what this tool takes, and that is nothing.
 */
private fun Map<String, JsonObject>.openLists(timeline: PackTimeline): Map<String, JsonObject> {
    val result = toMutableMap()
    for ((pc, op) in timeline.ops.withIndex()) {
        val fields = result["choice.$pc"] ?: continue
        val tool = (op as? Op.Ask)?.let { timeline.interactions[it.interaction].tool } ?: continue
        val waits = Abilities.state(NeedKind.PROMPT, tool) != NeedState.Ready
        if (waits) {
            result["choice.$pc"] = JsonObject(fields + ("optionPolicy" to JsonPrimitive("always")))
        }
    }
    return result
}

private val listRules = listOf("missLimit", "optionPolicy", "optionDelayMs")

private fun ToolMisses.Rule.applyTo(fields: JsonObject): JsonObject {
    val merged = fields.toMutableMap()
    if (listRules.none(fields::containsKey)) {
        limit?.let { merged["missLimit"] = JsonPrimitive(it) }
        optionPolicy?.let { merged["optionPolicy"] = JsonPrimitive(it) }
        optionDelayMs?.let { merged["optionDelayMs"] = JsonPrimitive(it) }
    }
    cost?.let { merged.putIfAbsent("missCost", JsonPrimitive(it)) }
    line?.let { merged.putIfAbsent("missLine", JsonPrimitive(it)) }
    return JsonObject(merged)
}
