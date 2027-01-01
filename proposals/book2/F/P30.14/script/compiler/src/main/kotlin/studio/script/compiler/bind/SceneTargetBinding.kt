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
        fun reject(code: String) = Outcome.Err(listOf(Problem(ProblemCode.BIND_INVALID, Severity.ERROR, code, ref)))
        if (run.binding.phone != "in-hand") return reject("BIND_SCENE_AWAY_TARGETS")
        if (place.id != run.binding.place || choice !in run.span || choice !in run.choices ||
            run.choices[choice] != null || run.span.last !in items.indices
        ) return reject("BIND_SCENE_TARGET_CONTEXT")

        val question = items.getOrNull(choice) as? Item.Choice ?: return reject("BIND_SCENE_TARGET_CONTEXT")
        if (!run.owns(choice, question)) return reject("BIND_SCENE_TARGET_CONTEXT")
        if (targets.isEmpty() || targets.size != question.options.size) {
            return reject("BIND_SCENE_TARGET_COUNT")
        }
        val asset = overrideAsset ?: place.backdrop ?: return reject("BIND_SCENE_HOTSPOT_ASSET")
        val declared = regions[asset].orEmpty().groupingBy { it }.eachCount()
        val indices = buildMap {
            for ((index, target) in targets.withIndex()) {
                if (target.asset != asset) return reject("BIND_SCENE_HOTSPOT_ASSET")
                if (target.region.isBlank() || declared[target.region] != 1) return reject("BIND_SCENE_HOTSPOT_REGION")
                if (put(target.region, index) != null) return reject("BIND_TARGET_SHARED")
            }
        }
        return Outcome.Ok(Bound(indices, available.none { it == asset }))
    }
}
