package studio.script.compiler.bind

import studio.kernel.*
import studio.script.compiler.CompileOptions
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.TitleWalker
import studio.script.model.pack.PackCodec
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

/** Reassemble the current binding files before resolving anchors. No caller-supplied bound tree. */
internal fun bindCurrentScene(
    source: TitleSource,
    options: CompileOptions,
    decoded: EpisodePack,
    fields: Map<String, String?>,
    ref: SourceRef,
    places: Map<PlaceId, PlaceDef>,
    threads: Map<Int, ThreadId>,
    firstBeat: (Item.Event) -> String?,
): Outcome<List<SceneBinding.Run>> {
    fun stale() = Outcome.Err(
        listOf(Problem(ProblemCode.BIND_INVALID, Severity.ERROR, "BIND_SCENE_STALE_INPUT", ref))
    )
    val prepared = try {
        val bindings = TitleWalker.files(source.titleDir).filter { it.toString().endsWith(".bind.toml") }
        if (bindings != source.bindings) return stale()
        Emitter.prepare(source, options)
    } catch (_: java.io.IOException) {
        return stale()
    }
    val compilation = prepared.compilation
    if (compilation.problems.any { it.severity == Severity.ERROR }) return Outcome.Err(compilation.problems)
    val bytes = PackCodec.V1.encode(decoded)
    if (compilation.packs.count { it.contentEquals(bytes) } != 1) return stale()
    val tree = prepared.seasons.singleOrNull { it.tree.season.id == decoded.header.season }?.tree ?: return stale()
    val episode = tree.episodes.singleOrNull { it.number == decoded.header.episode } ?: return stale()
    val items = episode.ast?.items ?: return stale()
    return SceneBinding.decode(items, fields, ref, Anchors(tree, episode)::at).flatMap { scene ->
        listOf(scene).bindVerified(source, tree, episode, decoded, places, threads, firstBeat)
    }
}
