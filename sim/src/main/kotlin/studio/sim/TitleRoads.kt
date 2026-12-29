package studio.sim

import studio.kernel.Outcome
import studio.kernel.SourceRef
import studio.script.compiler.emit.Emitter
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.ManifestRules
import studio.script.compiler.report.BranchMap
import studio.script.model.ContactKind
import studio.script.model.pack.TitlePack
import java.nio.file.Path

/** [FULL] is a proof: every state was played. After [SEASONS] a road that nobody walked can still be there. */
public enum class RoadWalk { FULL, SEASONS }

/**
 * One side of a condition that nobody walked: its passage, or with [past] the way over it. It is [closed] when no
 * answers lead there.
 */
public data class QuietRoad(
    val ref: SourceRef,
    val past: Boolean,
    val closed: Boolean,
)

/** [count] is the number of states or of seasons. [stuck] and [faults] say for each line how many of them stopped there. */
public data class RoadReport(
    val walk: RoadWalk,
    val count: Int,
    val stuck: Map<SourceRef, Int>,
    val faults: Map<SourceRef, Int>,
    val roads: Int,
    val quiet: List<QuietRoad>,
) {
    /** Lines and counts only: no word of the story. */
    public fun lines(): List<String> =
        buildList {
            add(if (walk == RoadWalk.FULL) "Every state searched · $count" else "Too large to search · $count seasons played")
            add("Stuck ${stuck.values.sum()}")
            stuck.forEach { (ref, times) -> add("  ${ref.place()} · $times") }
            add("Faults ${faults.values.sum()}")
            faults.forEach { (ref, times) -> add("  ${ref.place()} · $times") }
            add("Roads $roads · nobody walked ${quiet.size}")
            for (road in quiet) {
                val side = if (road.past) "past it" else "into it"
                add("  ${road.ref.place()} · $side" + if (road.closed) " · no answers lead there" else "")
            }
        }

    private fun SourceRef.place() = "$file line $line"
}

/** Every road of a title, whatever title it is. */
public class TitleRoads internal constructor(
    private val title: TitlePack,
    private val episodes: List<LoweredEpisode>,
) {
    /** Searches every state when there are at most [states], and else plays [seasons] from the [seed]. */
    public fun walk(
        seed: Long,
        states: Int = STATES,
        seasons: Int = SEASONS,
    ): RoadReport {
        val all = FullWalk(title, episodes, states).run()
        val walked = all ?: play(seed, seasons)
        val map = map()
        val quiet = map.filterKeys { it !in walked.roads }.values.map { it.copy(closed = it.closed || all != null) }
        val walk = if (all == null) RoadWalk.SEASONS else RoadWalk.FULL
        return RoadReport(walk, walked.count, lines(walked.stuck), lines(walked.faults), map.size, quiet)
    }

    private fun lines(places: Map<Pair<Int, Int>, Int>): Map<SourceRef, Int> =
        places.entries
            .sortedWith(compareBy({ it.key.first }, { it.key.second }))
            .groupingBy { (place, _) -> episodes[place.first].sources.refs[place.second] }
            .fold(0) { sum, (_, times) -> sum + times }

    private fun map(): Map<Triple<Int, Int, Boolean>, QuietRoad> =
        buildMap {
            val player = title.cast.contacts.first { it.kind == ContactKind.ME }.id
            for ((_, season) in episodes.withIndex().groupBy { it.value.pack.header.season }) {
                val index = season.associate { it.value.pack.header.episode to it.index }
                for (road in BranchMap.of(season.map { it.value }, player = player).roads) {
                    val place = Triple(index.getValue(road.at.episode), road.at.pc, road.taken)
                    put(place, QuietRoad(road.ref, road.taken, !road.open))
                }
            }
        }

    private fun play(
        seed: Long,
        seasons: Int,
    ): RoadsWalked {
        val played = Playtest(title, episodes, emptyList()).run(seasons, seed)
        val roads =
            played.episodes.flatMapIndexedTo(mutableSetOf()) { index, episode ->
                episode.coverage.branches.flatMap { (pc, sides) -> sides.map { Triple(index, pc, it) } }
            }
        val (faults, stuck) =
            played.report.failures.partition { it.stop == Stop.FAULTED }.toList().map { failed ->
                failed.groupingBy { it.episode.dec() to (it.diagnosis?.location?.op ?: 0) }.eachCount()
            }
        return RoadsWalked(seasons, roads, stuck, faults)
    }

    public companion object {
        internal const val STATES = 200_000
        internal const val SEASONS = 10_000

        /** Compiled from its folder as that stands now. */
        public fun open(folder: Path): Outcome<TitleRoads> =
            ManifestReader.read(folder).flatMap(ManifestRules::validate).flatMap { source ->
                Emitter.draft(source).flatMap { draft ->
                    val inputs = CompiledInputs.read(source.manifest.id) { draft.files[it] }
                    inputs.map { TitleRoads(it.title, it.traced(draft)) }
                }
            }
    }
}
