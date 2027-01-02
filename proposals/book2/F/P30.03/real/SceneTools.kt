package studio.script.compiler.bind

import studio.kernel.*
import studio.script.compiler.ast.Item
import studio.script.compiler.lower.Lowering
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.PlaceDef
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation

/** Verify a decoded episode against fresh lowering. Never interpret an Ask operand as an item offset. */
internal fun List<SceneBinding>.bindVerified(
    source: TitleSource,
    tree: SeasonTree,
    episode: SeasonEpisode,
    decoded: EpisodePack,
    places: Map<PlaceId, PlaceDef>,
    threads: Map<Int, ThreadId>,
    firstBeat: (Item.Event) -> String?,
): Outcome<List<SceneBinding.Run>> {
    if (isEmpty()) return Outcome.Ok(emptyList())
    fun invalid(at: SourceRef = first().ref) = Outcome.Err(
        listOf(Problem(ProblemCode.BIND_INVALID, Severity.ERROR, "BIND_SCENE_TOOL_MAP", at))
    )
    val items = episode.ast?.items ?: return invalid()
    if (tree.episodes.singleOrNull { it === episode } == null) return invalid()
    val choices = items.indices.filter { items[it] is Item.Choice }
    // The upstream overrides use a ref-keyed map. A collision there cannot be undone here.
    if (choices.map { items[it].ref }.toSet().size != choices.size) return invalid()
    return Lowering.lower(source, tree, episode).flatMap { lowered ->
        val refs = lowered.sources.refs
        // Placeholders supplies these three fields after lowering. Compare the canonical IR only.
        val expected = lowered.pack.withInfoPages(decoded.infoPages)
            .withAssets(decoded.header.release, decoded.header.assetRefs).withHashes()
        if (!decoded.encode().contentEquals(expected.encode()) || refs.size != decoded.ops.size ||
            decoded.interactions.size != choices.size) return@flatMap invalid()
        val tools = mutableSetOf<Int>()
        var ordinal = 0
        for ((pc, op) in decoded.ops.withIndex()) {
            if (op !is Op.Ask) continue
            val index = choices.getOrNull(ordinal) ?: return@flatMap invalid()
            if (op.interaction != ordinal || refs[pc] != items[index].ref) return@flatMap invalid(items[index].ref)
            val interaction = decoded.interactions[ordinal++]
            if (interaction.present == Presentation.TOOL || interaction.tool != null) tools.add(index)
        }
        if (ordinal != choices.size) return@flatMap invalid()
        SceneBinding.bind(items, places, this, threads, tools, firstBeat)
    }
}
