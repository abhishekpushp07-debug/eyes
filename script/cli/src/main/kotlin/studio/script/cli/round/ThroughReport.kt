package studio.script.cli.round

import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import studio.sim.CarriedOver
import studio.sim.Decision
import studio.sim.EpisodeThrough
import studio.sim.Fate
import studio.sim.PutDown
import studio.sim.Reader
import studio.sim.RoundSeasons
import studio.sim.SimulationFailures
import studio.sim.ThroughEpisode
import studio.sim.WentApart

/**
 * What the robots found in the seasons of a round: a [page] for whoever builds it, and the same as a file for
 * `studioc round check`. [digest] is the one of what they played, so nobody can hold up the report of another build.
 * Neither holds a word of the story. Two lists stand in both and do not count: the places that were shut on purpose, and
 * the choices that no later evening of the round remembers.
 */
internal class ThroughReport(
    played: RoundSeasons,
    private val digest: String,
    private val closed: Set<String> = emptySet(),
) {
    private val seasons = played.seasons
    private val putDown: PutDown = played.putDown
    private val carried: CarriedOver = played.carried

    val findings: List<RoundFinding> =
        listOfNotNull(tooFew()) + seasons.episodes.mapNotNull(::stuck) + apart() + broken(seasons.open.broken) +
            seasons.open.story.map { RoundFinding(Clears.WRITER, it) }

    fun page(): List<String> =
        listOf(
            "${seasons.title} through ${seasons.episodes.last().name}: ${seasons.seasons} seasons, seed ${seasons.seed}",
        ) +
            rows().atMost(EPISODES) +
            listOfNotNull(shut()) +
            "Played again, with the phone put down ${putDown.pauses.values.sum()} times: ${pauses()}" +
            "Choices: ${carried.decisions.size}, not remembered later in this round: ${carried.small.size}" +
            carried.small.map { "${it.place()} ${it.told()}" }.atMost(CHOICES) +
            findings.map { "${it.clears.says} · ${it.says}" }.atMost(FINDINGS) +
            if (findings.isEmpty()) "Nothing stands in the way" else "In the way: ${findings.size}"

    fun json(): String {
        val last =
            seasons.episodes
                .last()
                .name
                .substringAfter(NUMBER)
                .toInt()
        val file =
            buildJsonObject {
                RobotsReport(seasons.title, last, digest, findings).json().forEach { (name, value) -> put(name, value) }
                put("seasons", seasons.seasons)
                put("seed", seasons.seed)
                putJsonArray("closed") { closed.sorted().forEach(::add) }
                putJsonArray("episodes") { seasons.episodes.forEach { add(it.json()) } }
                putJsonObject("putDown") {
                    put("seasons", putDown.seasons)
                    putDown.pauses.forEach { (kind, times) -> put(kind.name.lowercase(), times) }
                    putJsonArray("apart") { putDown.apart.take(SHOWN).forEach { add(it.json()) } }
                }
                putJsonArray("choices") { carried.decisions.forEach { add(it.json()) } }
            }
        return "$file\n"
    }

    /** A few seasons find nothing and prove nothing. */
    private fun tooFew(): RoundFinding? =
        RoundFinding(Clears.US, "only ${seasons.seasons} seasons were played, and a round wants $ENOUGH")
            .takeIf { seasons.seasons < ENOUGH }

    private fun stuck(episode: EpisodeThrough): RoundFinding? =
        episode.stuck.firstOrNull()?.let { first ->
            val many = "${episode.name}: ${episode.stuck.size} of ${episode.entered} seasons got stuck"
            val where = "The first ${first.line.place()}with seed ${first.seed}: ${first.why}"
            RoundFinding(Clears.US, "$many. $where. ${again(first.seed)}")
        }

    /** Whoever puts the phone down has to find everything as he left it. */
    private fun apart(): List<RoundFinding> =
        putDown.apart.groupBy { it.episode }.map { (episode, seasons) ->
            val many = "$episode: ${seasons.size} of ${putDown.seasons} seasons went on differently"
            val first = seasons.first()
            val where = "The first ${first.line.place()}with seed ${first.seed}"
            RoundFinding(Clears.US, "$many after the phone was put down. $where. ${again(first.seed)}")
        }

    /** The robots count through the whole title, as [ThroughEpisode.through] does. */
    private fun again(seed: Long) =
        "`studioc sim ${seasons.title} --through ${seasons.through} --again $seed` plays it again"

    private fun Int?.place() = this?.let { "on line $it " }.orEmpty()

    private fun broken(rules: SimulationFailures): List<RoundFinding> =
        listOf("the title" to rules.rules, "the engine" to rules.invariants)
            .filter { (_, times) -> times > NONE }
            .map { (whose, times) -> RoundFinding(Clears.US, "rules of $whose broken: $times") }

    /** Episodes side by side of which the same is to be told share a line. */
    private fun rows(): List<String> {
        val said = seasons.episodes.map { it.name to it.told() }
        val firsts = said.indices.filter { it == NONE || said[it].second != said[it.dec()].second }
        return firsts.zip(firsts.drop(ONE) + said.size) { first, next ->
            val name = said[first].first + if (next.dec() > first) " to ${said[next.dec()].first}" else ""
            "$name: ${said[first].second}"
        }
    }

    private fun EpisodeThrough.told(): String =
        listOfNotNull(
            "$entered in, $ended out",
            "lines nobody came to: ${unseen.size}".takeIf { unseen.isNotEmpty() },
            "answers nobody gave: ${unanswered.size}".takeIf { unanswered.isNotEmpty() },
        ).joinToString()

    private fun shut(): String? =
        closed.sorted().joinToString().takeIf(String::isNotEmpty)?.let {
            "Closed on purpose: ${if (it.length > WIDTH) it.take(WIDTH) + "…" else it}"
        }

    private fun pauses() = putDown.pauses.entries.joinToString { "${it.key.name.lowercase()} ${it.value}" }

    private fun Decision.place() = "${carried.names[episode.dec()]}:$line"

    private fun Reader.place() = carried.names[episode.dec()] + line?.let { ":$it" }.orEmpty()

    private fun Decision.told(): String =
        when (fate) {
            Fate.READ, Fate.AFTER -> "is remembered only after this round, first at ${readers.first().place()}"
            Fate.OVERWRITTEN -> "is written over before anybody asks for it"
            Fate.NEVER -> if (today) "matters only on the same evening" else "is never asked for again"
        }

    private fun EpisodeThrough.json() =
        buildJsonObject {
            put("episode", name)
            put("in", entered)
            put("out", ended)
            putJsonArray("stuck") {
                for (season in stuck.take(SHOWN)) {
                    addJsonObject {
                        put("seed", season.seed)
                        put("line", season.line)
                        put("why", season.why)
                    }
                }
            }
            putJsonArray("unseen") { unseen.forEach(::add) }
            putJsonArray("unanswered") { unanswered.forEach { add("${it.line}/${it.answer}") } }
        }

    private fun WentApart.json() =
        buildJsonObject {
            put("seed", seed)
            put("episode", episode)
            put("line", line)
        }

    private fun Decision.json() =
        buildJsonObject {
            put("at", place())
            put("fate", fate.name.lowercase())
            put("today", today)
            putJsonArray("readers") { readers.forEach { add(it.place()) } }
        }

    companion object {
        const val ENOUGH = 10_000
        private const val NONE = 0
        private const val ONE = 1
        private const val NUMBER = ".e"

        /** The page has forty lines at most: these, the head, the closed places, the two sums and the end. */
        private const val EPISODES = 12
        private const val CHOICES = 7
        private const val FINDINGS = 16

        /** Of the seasons that got stuck in one episode. How many there were says "in" and "out". */
        private const val SHOWN = 20
        private const val WIDTH = 100

        private fun List<String>.atMost(lines: Int): List<String> =
            if (size <=
                lines
            ) {
                this
            } else {
                take(lines.dec()) +
                    "and ${size - lines.dec()} more, all of them in ${RobotsReport.FILE}"
            }
    }
}
