package studio.panel

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * How far the panel came in one season. Whether that is enough is said in one place only, `tools/book3/season_gate.py`:
 * here people are counted, and who has not begun is not one of them.
 */
public class SeasonReach private constructor(
    private val reach: GroupCounts<Reach>,
    /**
     * How many stopped, by the last episode they finished, 0 for none. Where fewer than five stopped after one episode
     * no episode has a number: all who stopped minus the others would tell it.
     */
    public val stoppedAfter: Map<Int, Int>,
) {
    public val players: Int get() = reach.players
    public val ended: Int get() = reach.of(Reach.ENDED)

    /** Not at an ending yet, and seen in the last [PanelReport.SILENT_DAYS] days. */
    public val playing: Int get() = reach.of(Reach.PLAYING)
    public val stopped: Int get() = reach.of(Reach.STOPPED)

    /**
     * `panel.json` for the gate. [hash] is the build they play, the SHA-256 of its `index.json`, and [engine] what
     * `season_reports.py --engine` says of the app they play it with.
     */
    public fun report(
        title: String,
        hash: String,
        engine: String,
        said: SaidOfEnding? = null,
    ): String =
        buildJsonObject {
            put("report", "panel")
            put("title", title)
            put("hash", hash)
            put("engine", engine)
            put("seen", players)
            putJsonArray("faults") {}
            putJsonObject("numbers") {
                put("players", players)
                put("ended", ended)
                put("playing", playing)
                said?.counts.orEmpty().forEach { (ending, filed) -> put("said:$ending", filed) }
            }
        }.toString()

    private enum class Reach { ENDED, PLAYING, STOPPED }

    /** One player, who has [behind] episodes behind him. */
    private class Road(
        val behind: Int,
        val reach: Reach,
    )

    public companion object {
        /**
         * [files] in the order in which they arrived, several with one mark are one player. Behind the episode [last]
         * the ending stands. Nothing for fewer than five players.
         */
        public fun of(
            files: List<PanelFile>,
            last: PanelEpisode,
            today: PanelDay,
        ): SeasonReach? {
            val yes = PanelReport.yesOf(files)
            val roads =
                files
                    .filter { yes.getValue(it.mark).counts != null }
                    .groupBy({ it.mark }, { it.records })
                    .values
                    .map { records -> records.flatten().filter { it.at.season == last.season } }
                    .filter { it.isNotEmpty() }
                    .map { it.road(last, today) }
            val reach = GroupCounts.over(roads.map { setOf(it.reach) }) ?: return null
            val stops = roads.filter { it.reach == Reach.STOPPED }.groupBy({ it.behind }, { setOf(it.reach) })
            val after = GroupCounts.split(stops).orEmpty().mapValues { it.value.players }
            return SeasonReach(reach, after.toSortedMap())
        }

        /** Whoever is in an episode has the one before it behind him, even when a line of his page was lost. */
        private fun List<PanelRecord>.road(
            last: PanelEpisode,
            today: PanelDay,
        ): Road {
            val behind = maxOf { if (it is PanelRecord.Finished) it.at.episode else it.at.episode.dec() }
            val silent = today.number - maxOf { it.day.number } >= PanelReport.SILENT_DAYS
            val reach =
                when {
                    behind >= last.episode -> Reach.ENDED
                    silent -> Reach.STOPPED
                    else -> Reach.PLAYING
                }
            return Road(behind, reach)
        }
    }
}
