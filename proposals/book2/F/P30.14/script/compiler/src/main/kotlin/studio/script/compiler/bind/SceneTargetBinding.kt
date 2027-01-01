package studio.script.compiler.bind

import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.model.PlaceDef
import studio.script.model.ir.Target

internal object SceneTargetBinding {
    data class Bound(val byRegion: Map<String, Int>, val artOwed: Boolean)

    /** Use inside EpisodeBinder.targets before flattening the option keys. */
    fun bind(
        run: SceneBinding.Run,
        items: List<Item>,
        checked: CheckedChoice,
        place: PlaceDef,
        overrideAsset: AssetId?,
        regions: Map<AssetId, Collection<String>>,
        available: Set<AssetId>,
        ref: SourceRef,
        current: InteractionBinding,
    ): Outcome<Bound> {
        if (run.binding.phone != "in-hand") return reject("BIND_SCENE_AWAY_TARGETS", ref)
        if (checked.choice !== current) return reject("BIND_SCENE_TARGET_CONTEXT", ref)
        val choice = current.item
        if (checked.targets.keys != choice.options.indices.toSet()) return reject("BIND_SCENE_TARGET_COUNT", ref)
        return ordered(run, items, choice, place, overrideAsset, regions, available, ref) { checked.targets[it] }
    }

    private fun reject(code: String, ref: SourceRef) =
        Outcome.Err(listOf(Problem(ProblemCode.BIND_INVALID, Severity.ERROR, code, ref)))

    /** Supply InteractionBinding.item and Overrides.targets from the same episode binding. */
    fun bind(
        run: SceneBinding.Run,
        items: List<Item>,
        choice: Item.Choice,
        place: PlaceDef,
        overrideAsset: AssetId?,
        targets: Map<SourceRef, List<Target>>,
        regions: Map<AssetId, Collection<String>>,
        available: Set<AssetId>,
        ref: SourceRef,
    ): Outcome<Bound> = ordered(run, items, choice, place, overrideAsset, regions, available, ref) { i ->
        targets[choice.options[i].ref]
    }

    private fun ordered(
        run: SceneBinding.Run,
        items: List<Item>,
        choice: Item.Choice,
        place: PlaceDef,
        overrideAsset: AssetId?,
        regions: Map<AssetId, Collection<String>>,
        available: Set<AssetId>,
        ref: SourceRef,
        targetsAt: (Int) -> List<Target>?,
    ): Outcome<Bound> {
        if (run.binding.phone != "in-hand") return reject("BIND_SCENE_AWAY_TARGETS", ref)
        val index = items.indexOfFirst { it === choice }
        if (!run.owns(index, choice)) return reject("BIND_SCENE_TARGET_CONTEXT", ref)

        // Binder keys choices and options separately. A shared key loses occurrence information.
        val refs = choice.options.map { it.ref }
        val unique = refs.toSet()
        if (unique.size != refs.size) return reject("BIND_SCENE_TARGET_CONTEXT", ref)
        for ((i, item) in items.withIndex()) {
            if (i == index || item !is Item.Choice) continue
            if (item.ref == choice.ref || item.options.any { it.ref in unique }) {
                return reject("BIND_SCENE_TARGET_CONTEXT", ref)
            }
        }
        val ordered = refs.indices.map { row ->
            targetsAt(row)?.singleOrNull() as? Target.Hotspot ?: return reject("BIND_SCENE_TARGET_COUNT", ref)
        }
        return bind(run, items, index, place, overrideAsset, ordered, regions, available, ref)
    }

    /** The list is in option order. Missing pixels never waive region validation. */
    fun bind(
        run: SceneBinding.Run,
        items: List<Item>,
        choice: Int,
        place: PlaceDef,
        overrideAsset: AssetId?,
        targets: List<Target.Hotspot>,
        regions: Map<AssetId, Collection<String>>,
        available: Set<AssetId>,
        ref: SourceRef,
    ): Outcome<Bound> {
        if (run.binding.phone != "in-hand") return reject("BIND_SCENE_AWAY_TARGETS", ref)
        if (place.id != run.binding.place || choice !in run.span || choice !in run.choices ||
            run.choices[choice] != null || run.span.last !in items.indices
        ) return reject("BIND_SCENE_TARGET_CONTEXT", ref)

        val question = items.getOrNull(choice) as? Item.Choice ?: return reject("BIND_SCENE_TARGET_CONTEXT", ref)
        if (!run.owns(choice, question)) return reject("BIND_SCENE_TARGET_CONTEXT", ref)
        if (targets.isEmpty() || targets.size != question.options.size) {
            return reject("BIND_SCENE_TARGET_COUNT", ref)
        }
        val asset = overrideAsset ?: place.backdrop ?: return reject("BIND_SCENE_HOTSPOT_ASSET", ref)
        val declared = regions[asset].orEmpty().groupingBy { it }.eachCount()
        val indices = buildMap {
            for ((index, target) in targets.withIndex()) {
                if (target.asset != asset) return reject("BIND_SCENE_HOTSPOT_ASSET", ref)
                if (target.region.isBlank() || declared[target.region] != 1) return reject("BIND_SCENE_HOTSPOT_REGION", ref)
                if (put(target.region, index) != null) return reject("BIND_TARGET_SHARED", ref)
            }
        }
        return Outcome.Ok(Bound(indices, available.none { it == asset }))
    }
}
