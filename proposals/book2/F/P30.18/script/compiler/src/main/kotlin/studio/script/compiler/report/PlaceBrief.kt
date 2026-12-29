package studio.script.compiler.report

import java.nio.file.Path
import studio.kernel.AssetId
import studio.kernel.PlaceId
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.SceneBinding
import studio.script.compiler.bind.SceneTargetBinding
import studio.script.model.PlaceDef

/** Local compiler reports only. Quotes never belong in a playable pack. */
internal object PlaceBrief {
    data class Visit(
        val place: PlaceId,
        val override: AssetId?,
        val lines: List<String>,
        val locations: List<String>,
        val firstBeat: String?,
        val regions: List<Pair<String, String>>,
        val boundQuestions: Int,
        val artOwedQuestions: Int,
    )

    fun visit(
        episode: EpisodeAst,
        run: SceneBinding.Run,
        override: AssetId?,
        questions: Map<Int, SceneTargetBinding.Bound>,
        location: (Item) -> String?,
        firstBeat: (Item.Event) -> String?,
    ): Visit {
        val items = episode.items.slice(run.span)
        val regions = buildList {
            for ((index, binding) in questions.toSortedMap()) {
                require(index in run.choices && run.choices[index] == null)
                val options = (episode.items[index] as Item.Choice).options
                require(binding.byRegion.values.sorted() == options.indices.toList())
                for ((region, i) in binding.byRegion) add(region to options[i].label)
            }
        }
        return Visit(
            run.binding.place, override, items.map { "${episode.number}:${it.ref.line}" }.distinct(),
            items.mapNotNull(location), items.filterIsInstance<Item.Event>().firstNotNullOfOrNull(firstBeat),
            regions.distinct(), questions.size, questions.values.count { it.artOwed },
        )
    }

    data class Counts(val placeholderPlaces: Int, val placeholderOverrides: Int)

    fun write(directory: Path, places: List<PlaceDef>, visits: List<Visit>, available: Set<AssetId>): Counts {
        val byPlace = visits.groupBy { it.place }
        val ids = places.map { it.id }.toSet()
        require(ids.size == places.size && ids.containsAll(byPlace.keys))
        val art = mutableListOf<List<Any?>>()
        val sound = mutableListOf<List<Any?>>()
        var missing = 0
        var missingOverrides = 0
        for (place in places) {
            val seen = byPlace[place.id].orEmpty()
            sound.add(listOf(place.id, place.ambient) + quotes(seen))
            val groups = seen.groupBy { it.override }
            for (override in listOf(null) + groups.keys.filterNotNull()) {
                val uses = groups[override].orEmpty()
                val asset = override ?: place.backdrop
                val placeholder = asset == null || asset !in available
                if (placeholder) {
                    if (override == null) missing++ else missingOverrides++
                }
                val regions = uses.flatMap { it.regions }.distinct().joinToString("\n") { (id, label) -> "$id: $label" }
                val depth = override == null && place.depth != null
                art.add(listOf(place.id, asset, override != null, place.grade, depth, regions, placeholder) + quotes(if (override == null) seen else uses))
            }
        }
        val columns = listOf("episode:line", "locations", "first_beats")
        val fields = listOf("place", "asset", "override", "grade", "depth", "regions", "placeholder")
        writeBriefCsv(directory.resolve("place-art.csv"), fields + columns, art)
        writeBriefCsv(directory.resolve("place-sound.csv"), listOf("place", "room_tone") + columns, sound)
        writeBriefCsv(
            directory.resolve("place-release.csv"), listOf("placeholder_places", "placeholder_overrides"),
            listOf(listOf(missing, missingOverrides)),
        )
        writeBriefCsv(
            directory.resolve("place-coverage.csv"),
            listOf("place", "bound", "bound, art owed"),
            places.map { place ->
                val seen = byPlace[place.id].orEmpty()
                listOf(place.id, seen.sumOf { it.boundQuestions }, seen.sumOf { it.artOwedQuestions })
            },
        )
        return Counts(missing, missingOverrides)
    }

    private fun quotes(uses: List<Visit>): List<String> = listOf(
        uses.flatMap { it.lines }.distinct().joinToString(","),
        uses.flatMap { it.locations }.joinToString("\n"),
        uses.mapNotNull { it.firstBeat }.joinToString("\n"),
    )
}
