package studio.surfaces.timeline

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ir.Target
import studio.script.model.story.Clash
import studio.script.model.story.Gap
import studio.script.model.story.LaneFact
import studio.script.model.story.LaneId
import kotlin.math.floor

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
    val speech: NightSpeech,
) {
    /** The same ends whichever clocks are turned, so that turning one never moves the ground under the finger. */
    val ends: Pair<Double, Double>? by lazy(LazyThreadSafetyMode.NONE) {
        val every = reading.facts(emptySet()) + reading.facts(dials.mapTo(mutableSetOf(), NightDial::id))
        if (every.isEmpty()) null else every.minOf { it.at }.minutes to every.maxOf { it.until }.minutes
    }

    /** The widest things on the rail: the first and the last day. */
    fun days(): List<String> {
        val (first, last) = ends ?: return listOf("")
        return listOf(day(first), day(last))
    }

    fun day(minute: Double): String = speech.day(dateOf(minute))

    private fun dateOf(minute: Double): StoryDate = StoryInstant(floor(minute).toLong()).date

    /** What it is called beside the other nights. The year is said only where it is not the one of the [last]. */
    fun date(last: Night): String {
        val (own, other) = listOf(this, last).map { night -> dateOf(night.ends?.first ?: return "") }
        return if (own.year == other.year) speech.day(own) else own.format()
    }

    /** Where its things come from. */
    val sources: Set<Target> by lazy(LazyThreadSafetyMode.NONE) {
        reading.facts(emptySet()).mapTo(mutableSetOf()) { it.source }
    }
}

internal data class NightLane(
    val id: LaneId,
    val name: String,
)

/** One kept thing in the [words] of its paper. [dial] names the clock that printed its time, [line] is that of a chat. */
internal data class NightNote(
    val words: String,
    val paper: String,
    val place: String? = null,
    val dial: String? = null,
    val line: Int? = null,
)

/**
 * A clock whose error he has read. [offset] is what must be added; [told] is the sentence on [paper] that says so, empty
 * when he has known it since an earlier episode.
 */
internal data class NightDial(
    val id: String,
    val name: String,
    val offset: Int,
    val told: String = "",
    val paper: String = "",
)
