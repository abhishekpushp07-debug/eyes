package studio.surfaces.timeline

import kotlinx.collections.immutable.toImmutableList
import studio.kernel.PlaceId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ir.Target
import studio.script.model.story.LaneFact
import studio.script.model.story.LaneId
import studio.script.model.story.Way
import studio.script.model.story.clashes
import studio.script.model.story.gaps

/**
 * A night from lines like `gate_book 21:00-21:10 @gate %register /mina`: paper, time, place, clock and lane. A time over
 * 24:00 is the next day. A dial is written `register -7`, a road `gate pier 40`.
 */
internal fun night(
    vararg lines: String,
    dials: List<String> = emptyList(),
    roads: List<String> = emptyList(),
): Night {
    val facts = lines.map(::laneFact)
    val marks = lines.map(::marksOf)
    val clocks = dials.map { it.split(' ') }.map { (id, minutes) -> NightDial(id, id, minutes.toInt(), "told_$id") }
    val names = facts.map { it.lane }.distinct()
    return Night(
        names.map { NightLane(it, it.value) }.toImmutableList(),
        facts
            .mapIndexed { index, fact ->
                val words = lines[index].substringBefore(' ').replace('_', ' ')
                NightNote(words, words, fact.place?.value, marks[index]['%'])
            }.toImmutableList(),
        clocks.toImmutableList(),
        SampleReading(facts, marks.map { it['%'] }, clocks, roads.map(::road)),
    )
}

private class SampleReading(
    private val given: List<LaneFact>,
    private val dialOf: List<String?>,
    private val dials: List<NightDial>,
    private val roads: List<Way>,
) : NightReading {
    override fun facts(turned: Set<String>) =
        given.mapIndexed { index, fact ->
            val dial = dials.firstOrNull { it.id == dialOf[index] && it.id in turned }
            if (dial == null) fact else fact.copy(offset = dial.offset)
        }

    override fun silences(turned: Set<String>) = facts(turned).gaps(SHORTEST)

    override fun doubles(turned: Set<String>) = facts(turned).clashes(roads)
}

private fun marksOf(line: String) = line.split(' ').associate { it.first() to it.drop(MARK) }

private fun laneFact(line: String): LaneFact {
    val marks = marksOf(line)
    val times = line.split(' ')[MARK].split('-').map(::minuteOf)
    return LaneFact(
        source = Target.Text(line),
        lane = LaneId(marks['/'] ?: "mina"),
        shown = times.first(),
        lasts = (times.last() - times.first()).toInt(),
        place = marks['@']?.let(::PlaceId),
    )
}

private fun road(line: String): Way {
    val (from, to, minutes) = line.split(' ')
    return Way(PlaceId(from), PlaceId(to), minutes.toInt())
}

internal fun minuteOf(text: String): StoryInstant {
    val (hours, minutes) = text.split(':').map { it.toLong() }
    return MIDNIGHT + (hours * HOUR + minutes)
}

private val MIDNIGHT =
    StoryInstant(
        checkNotNull(StoryDate.parse("22 Feb 2028").getOrNull()),
        checkNotNull(StoryClock.parse("00:00").getOrNull()),
    )
private const val MARK = 1
private const val HOUR = 60L
private const val SHORTEST = 5
