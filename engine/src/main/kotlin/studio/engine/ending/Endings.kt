package studio.engine.ending

import studio.engine.world.SeasonState
import studio.script.model.story.EndingTable

/**
 * The ending of the road he took. It is worked out each time and never saved, so a corrected table corrects its name and no
 * save can contradict itself. Null until the last episode is over, and for a table that names none or two.
 */
internal fun EndingTable.reached(season: SeasonState): EndingTable.Ending? {
    val last = season.results.getOrNull(after.dec()) ?: return null
    return of(last.flags, season.settled(after))
}

private fun SeasonState.settled(through: Int): Set<EndingTable.Settled> =
    buildSet {
        for ((index, result) in results.take(through).withIndex()) {
            for (record in result.attempts) {
                record.settled?.let { add(EndingTable.Settled(index.inc(), record.index, it)) }
            }
        }
    }
