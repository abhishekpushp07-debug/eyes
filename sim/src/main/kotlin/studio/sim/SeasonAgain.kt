package studio.sim

import studio.script.compiler.lower.LoweredEpisode
import java.nio.file.Path

/** One season that a report names by its seed, played alone. */
public data class SeasonAgain(
    /** The [evenings] he came to, as a writer calls them. */
    val evenings: List<String>,
    /** Why he stood still on the last one of them, or null when he came to its end. */
    val stuck: StuckSeason?,
    /** Where it goes on differently when the phone is put down at the places of the report. */
    val apart: WentApart?,
)

/** What was answered goes to [journal], so that `studioc step` can show where he stands. */
internal fun Playtest.again(
    seed: Long,
    played: List<LoweredEpisode>,
    apart: WentApart?,
    journal: Path,
): SeasonAgain {
    val evenings = replay(seed)
    val last = evenings.last()
    val season = FailedRun(ONLY, seed, last.stop, evenings.map { it.journal }, last.evidence?.diagnosis)
    writeFailure(journal, season)
    val came = played.take(evenings.size)
    return SeasonAgain(
        came.map { it.pack.address },
        season.takeIf { it.stop != Stop.ENDED }?.stuck(came.last()),
        apart,
    )
}

private const val ONLY = 0
