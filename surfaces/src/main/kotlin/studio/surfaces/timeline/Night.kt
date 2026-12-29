package studio.surfaces.timeline

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import studio.kernel.StoryInstant
import studio.script.model.story.Clash
import studio.script.model.story.Gap
import studio.script.model.story.LaneFact
import studio.script.model.story.LaneId

/** The three questions the drawing asks about a night, for the clocks the player has turned. The board answers them. */
internal interface NightReading {
    /** One fact for each note, in the same order. */
    fun facts(turned: Set<String>): List<LaneFact>

    fun silences(turned: Set<String>): List<Gap>

    fun doubles(turned: Set<String>): List<Clash>
}

/** Everything the tool draws of one night. Nothing here knows a session. */
internal class Night(
    val lanes: ImmutableList<NightLane>,
    val notes: ImmutableList<NightNote>,
    val dials: ImmutableList<NightDial> = persistentListOf(),
    val reading: NightReading,
) {
    /** The same ends whichever clocks are turned, so that turning one never moves the ground under the finger. */
    val ends: Pair<Double, Double>? by lazy(LazyThreadSafetyMode.NONE) {
        val every = reading.facts(emptySet()) + reading.facts(dials.mapTo(mutableSetOf(), NightDial::id))
        if (every.isEmpty()) null else every.minOf { it.at }.minutes to every.maxOf { it.until }.minutes
    }

    /** The widest things on the rail: the first and the last day. */
    fun days(): List<String> {
        val (first, last) = ends ?: return listOf("")
        return listOf(dayOf(first), dayOf(last))
    }
}

/** Day and month. The year is on the papers. */
internal fun dayOf(minute: Double): String = StoryInstant(minute.toLong()).date.format().substringBeforeLast(' ')

internal data class NightLane(
    val id: LaneId,
    val name: String,
)

/** One kept thing in the [words] of its paper. [dial] names the clock that printed its time. */
internal data class NightNote(
    val words: String,
    val paper: String,
    val place: String? = null,
    val dial: String? = null,
)

/** A clock whose error he has read. [offset] is what must be added; [told] is the sentence that says so. */
internal data class NightDial(
    val id: String,
    val name: String,
    val offset: Int,
    val told: String = "",
)
