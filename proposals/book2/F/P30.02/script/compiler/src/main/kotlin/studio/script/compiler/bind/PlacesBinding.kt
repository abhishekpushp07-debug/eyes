package studio.script.compiler.bind

import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.PlaceId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.model.Grade
import studio.script.model.PlaceDef
import studio.script.model.SpotDef

/** Decoded [[place]] tables in file order. Supply Narration.places across the whole title. */
internal object PlacesBinding {
    private val keys = setOf("id", "name", "backdrop", "depth", "ambient", "grade", "spots")
    private val spotKeys = setOf("id", "name")

    fun bind(
        registry: Map<PlaceId, String>,
        tables: List<Pair<SourceRef, Map<String, Any>>>,
    ): Outcome<List<PlaceDef>> {
        val places = linkedMapOf<PlaceId, PlaceDef>()
        for ((ref, row) in tables) {
            fun fail(reason: String) =
                Outcome.Err(listOf(Problem(ProblemCode.BIND_INVALID, Severity.ERROR, reason, ref)))

            if (row.keys.any { it !in keys }) return fail("BIND_PLACE_FIELD")
            val id = row.id("id") ?: return fail("BIND_PLACE_ID")
            val name = registry[id] ?: return fail("BIND_PLACE_UNKNOWN")
            if (id in places) return fail("BIND_PLACE_DUPLICATE")
            if (name.isBlank() || row["name"] != name) return fail("BIND_PLACE_NAME")
            val grade = when (row.getOrDefault("grade", "interior")) {
                "day" -> Grade.DAY
                "dusk" -> Grade.DUSK
                "night" -> Grade.NIGHT
                "interior" -> Grade.INTERIOR
                else -> return fail("BIND_PLACE_GRADE")
            }
            val backdrop = row.asset("backdrop")
            val depth = row.asset("depth")
            if ("backdrop" in row && backdrop == null) return fail("BIND_PLACE_BACKDROP")
            if ("depth" in row && depth == null) return fail("BIND_PLACE_DEPTH")
            val ambient = row["ambient"] as? String
            if ("ambient" in row && row.asset("ambient") == null) return fail("BIND_PLACE_AMBIENT")

            val entries = row.getOrDefault("spots", emptyList<Any>()) as? List<*> ?: return fail("BIND_PLACE_SPOTS")
            val spots = linkedMapOf<String, SpotDef>()
            for (entry in entries) {
                if (entry !is Map<*, *> || entry.keys != spotKeys) return fail("BIND_SPOT_FIELD")
                val key = entry.id("id")?.value ?: return fail("BIND_SPOT_ID")
                val label = entry["name"] as? String ?: return fail("BIND_SPOT_NAME")
                if (label.isBlank()) return fail("BIND_SPOT_NAME")
                if (key in spots) return fail("BIND_SPOT_DUPLICATE")
                spots[key] = SpotDef(key, label)
            }
            places[id] = PlaceDef(id, name, backdrop, depth, ambient, grade, spots.values)
        }
        return Outcome.Ok(buildList {
            for ((id, name) in registry) add(places[id] ?: PlaceDef(id, name))
        })
    }

    private fun Map<*, *>.id(key: String) = (get(key) as? String)?.let { PlaceId.of(it).getOrNull() }

    private fun Map<*, *>.asset(key: String) = (get(key) as? String)?.let { AssetId.of(it).getOrNull() }
}
