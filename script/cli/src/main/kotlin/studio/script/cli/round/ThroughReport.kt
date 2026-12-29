package studio.script.cli.round

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import studio.sim.EpisodeThrough
import studio.sim.SimulationFailures
import studio.sim.StuckSeason
import studio.sim.ThroughEpisode

/**
 * What the robots found in the seasons of a round: a [page] for whoever builds it, and the same as a file for
 * `studioc round check`. [digest] is the one of what they played, so nobody can hold up the report of another build.
 * Neither holds a word of the story. The places that were shut on purpose stand in both, and they do not count.
 */
internal class ThroughReport(
    private val played: ThroughEpisode,
    private val digest: String,
    private val closed: Set<String> = emptySet(),
) {
    val findings: List<RoundFinding> =
        listOfNotNull(tooFew()) + played.episodes.mapNotNull(::stuck) + broken(played.open.broken) +
            played.open.story.map { RoundFinding(Clears.WRITER, it) }

    fun page(): List<String> =
        listOf("${played.title} through ${played.episodes.last().name}: ${played.seasons} seasons, seed ${played.seed}") +
            rows().atMost(EPISODES) +
            listOfNotNull(closed.sorted().joinToString().takeIf(String::isNotEmpty)?.let { "Closed on purpose: ${it.short()}" }) +
            findings.map { "${it.clears.says} · ${it.says}" }.atMost(FINDINGS) +
            if (findings.isEmpty()) "Nothing stands in the way" else "In the way: ${findings.size}"

    fun json(): String {
        val last = played.episodes.last().name.substringAfter(NUMBER).toInt()
        val more =
            mapOf(
                "seasons" to JsonPrimitive(played.seasons),
                "seed" to JsonPrimitive(played.seed),
                "closed" to buildJsonArray { closed.sorted().forEach(::add) },
                "episodes" to episodes(),
            )
        return "${JsonObject(RobotsReport(played.title, last, digest, findings).json() + more)}\n"
    }

    /** A few seasons find nothing and prove nothing. */
    private fun tooFew(): RoundFinding? =
        RoundFinding(Clears.US, "only ${played.seasons} seasons were played, and a round wants $ENOUGH")
            .takeIf { played.seasons < ENOUGH }

    private fun stuck(episode: EpisodeThrough): RoundFinding? =
        episode.stuck.firstOrNull()?.let { first ->
            val where = first.line?.let { "on line $it " }.orEmpty()
            val many = "${episode.name}: ${episode.stuck.size} of ${episode.entered} seasons got stuck"
            RoundFinding(Clears.US, "$many. The first ${where}with seed ${first.seed}: ${first.why}")
        }

    private fun broken(rules: SimulationFailures): List<RoundFinding> =
        listOf("the title" to rules.rules, "the engine" to rules.invariants)
            .filter { (_, times) -> times > NONE }
            .map { (whose, times) -> RoundFinding(Clears.US, "rules of $whose broken: $times") }

    /** Episodes side by side of which the same is to be told share a line. */
    private fun rows(): List<String> {
        val said = played.episodes.map { it.name to it.told() }
        val firsts = said.indices.filter { it == NONE || said[it].second != said[it.dec()].second }
        return firsts.zip(firsts.drop(1) + said.size) { first, next ->
            val name = said[first].first + if (next - first > 1) " to ${said[next.dec()].first}" else ""
            "$name: ${said[first].second}"
        }
    }

    private fun EpisodeThrough.told(): String =
        listOfNotNull(
            "$entered in, $ended out",
            "lines nobody came to: ${unseen.size}".takeIf { unseen.isNotEmpty() },
            "answers nobody gave: ${unanswered.size}".takeIf { unanswered.isNotEmpty() },
        ).joinToString()

    private fun episodes() =
        buildJsonArray {
            for (episode in played.episodes) {
                addJsonObject {
                    put("episode", episode.name)
                    put("in", episode.entered)
                    put("out", episode.ended)
                    putJsonArray("stuck") { episode.stuck.take(SHOWN).forEach { add(it.json()) } }
                    putJsonArray("unseen") { episode.unseen.forEach(::add) }
                    putJsonArray("unanswered") { episode.unanswered.forEach { add("${it.line}/${it.answer}") } }
                }
            }
        }

    private fun StuckSeason.json() =
        JsonObject(mapOf("seed" to JsonPrimitive(seed), "line" to JsonPrimitive(line), "why" to JsonPrimitive(why)))

    companion object {
        const val ENOUGH = 10_000
        private const val NONE = 0
        private const val NUMBER = ".e"

        /** The page has forty lines at most: the head, the closed places, the end, and these. */
        private const val EPISODES = 14
        private const val FINDINGS = 23

        /** Of the seasons that got stuck in one episode. How many there were says "in" and "out". */
        private const val SHOWN = 20
        private const val WIDTH = 100

        private fun String.short() = if (length > WIDTH) take(WIDTH) + "…" else this

        private fun List<String>.atMost(lines: Int): List<String> =
            if (size <= lines) this else take(lines.dec()) + "and ${size - lines.dec()} more, all of them in ${RobotsReport.FILE}"
    }
}
