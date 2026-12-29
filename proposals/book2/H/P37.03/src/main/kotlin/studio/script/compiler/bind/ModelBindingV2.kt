package studio.script.compiler.bind

import studio.kernel.AssetId

/** Optional extension after Book 1 validation. Costs and still regions come from inspection. */
internal data class ModelBindingV2(
    val states: List<State>? = null,
    val light: String? = null,
    val scale: Boolean = false,
    val longest: Double? = null,
) {
    data class State(
        val id: String,
        val label: String,
        val stills: List<Still>,
        val bounds: Sphere,
        val alternate: AssetId? = null,
        val show: Set<String> = emptySet(),
        val hide: Set<String> = emptySet(),
        val variant: String? = null,
    )

    data class Still(val asset: AssetId, val raking: Boolean = false)
    data class Sphere(val x: Double, val y: Double, val z: Double, val radius: Double)
    data class Cost(val bytes: Long, val triangles: Long, val materials: Int, val largestEdge: Int)

    enum class Issue {
        BIND_MODEL_STATE_INVALID,
        BIND_MODEL_STATE_STILLS,
        BIND_MODEL_RAKING_STILL,
        BIND_MODEL_STATE_BOUNDS,
        BIND_MODEL_REGION_MISSING,
        BIND_MODEL_LIGHT,
        BIND_MODEL_SCALE,
        ASSET_MODEL_BUDGET,
    }

    fun validate(
        base: AssetId,
        baseStills: List<Still>,
        nodes: Set<String>,
        labels: Set<String>,
        images: Map<AssetId, Set<String>>,
        questions: Map<String, Set<String>?>,
        costs: Map<AssetId, Cost>,
        applicableVariants: Set<String> = emptySet(),
    ): Set<Issue> = buildSet {
        if (light != null && light != "held") add(Issue.BIND_MODEL_LIGHT)
        val metres = longest?.toFloat()
        if (metres == null && scale || metres != null && (!metres.isFinite() || metres <= 0f)) {
            add(Issue.BIND_MODEL_SCALE)
        }

        fun checkStills(id: String?, stills: List<Still>) {
            val resolved = stills.mapNotNull { images[it.asset] }
            if (resolved.size != stills.size || stills.size < 2 || stills.distinctBy { it.asset }.size != stills.size) {
                add(Issue.BIND_MODEL_STATE_STILLS)
            }
            if (light == "held" && stills.none { it.raking }) add(Issue.BIND_MODEL_RAKING_STILL)
            for ((region, onlyIn) in questions) {
                if ((onlyIn == null || id in onlyIn) && resolved.none { region in it }) {
                    add(Issue.BIND_MODEL_REGION_MISSING)
                }
            }
        }

        val ids = states.orEmpty().mapTo(mutableSetOf()) { it.id }
        if (states != null && (states.isEmpty() || ids.size != states.size)) add(Issue.BIND_MODEL_STATE_INVALID)
        for ((region, scope) in questions) {
            if (region.isBlank() || scope != null && (scope.isEmpty() || !ids.containsAll(scope))) {
                add(Issue.BIND_MODEL_REGION_MISSING)
            }
        }
        val assets = mutableSetOf(base)
        if (states == null) checkStills(null, baseStills)
        for (state in states.orEmpty()) {
            val changes = state.show + state.hide
            if (state.id.isBlank() || state.label.isBlank() || state.label !in labels ||
                state.show.any { it in state.hide } || !nodes.containsAll(changes) ||
                state.variant != null && (state.variant.isBlank() || state.variant !in applicableVariants) ||
                state.alternate != null && (changes.isNotEmpty() || state.variant != null || state.alternate == base)
            ) add(Issue.BIND_MODEL_STATE_INVALID)
            state.alternate?.let(assets::add)
            checkStills(state.id, state.stills)
        }

        val spheres = states.orEmpty().map { it.bounds }
        val anchor = spheres.minByOrNull { it.radius }
        if (anchor != null && spheres.any { !it.fits(anchor) }) add(Issue.BIND_MODEL_STATE_BOUNDS)

        var bytes = 700_000L
        var triangles = 20_000L
        var materials = 3
        for (asset in assets) {
            val cost = costs[asset]
            if (cost == null || cost.bytes !in 1..bytes || cost.triangles !in 0..triangles ||
                cost.materials !in 0..materials || cost.largestEdge !in 0..1024
            ) {
                add(Issue.ASSET_MODEL_BUDGET)
                break
            }
            bytes -= cost.bytes
            triangles -= cost.triangles
            materials -= cost.materials
        }
    }

    private fun Sphere.fits(anchor: Sphere): Boolean {
        if (!radius.isFinite() || radius <= 0.0) return false
        val offset = Math.hypot(Math.hypot(x - anchor.x, y - anchor.y), z - anchor.z)
        return offset / anchor.radius + radius / anchor.radius <= 1.05
    }
}
