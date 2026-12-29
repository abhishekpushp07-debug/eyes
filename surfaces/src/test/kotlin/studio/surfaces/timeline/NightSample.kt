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
                NightNote(words, words, fact.place?.value?.replace('_', ' '), marks[index]['%'])
            }.toImmutableList(),
        clocks.toImmutableList(),
        SampleReading(facts, marks.map { it['%'] }, clocks, roads.map(::road)),
        SampleSpeech,
    )
}

internal object NightSamples {
    val split =
        night(
            "ticket 20:00 @pier",
            "desk 21:15-22:10 @hall",
            "bill 21:35 @gate",
            "call 22:30 @pier",
            "guard 22:30 @gate",
            "last 24:05 @hall",
        )
    val three =
        night(
            "door 19:40 @hall /mina",
            "way 19:44 /mina",
            "tea 20:05-20:50 @yard /mina",
            "book 21:02 @gate %book /mina",
            "soon 21:10 /mina",
            "guard 21:40 @gate /mina",
            "home 22:31-23:20 @home /mina",
            "good_night 24:12 /mina",
            "call 19:52-19:58 /phone",
            "mast 20:31 @mast_4 /phone",
            "mast 21:21 @mast_9 /phone",
            "mast 21:24 @mast_9 /phone",
            "mast 22:05 @mast_2 /phone",
            "missed_call 23:58 /phone",
            "ticket 20:00 @pier /otto",
            "desk 21:15-22:10 @hall /otto",
            "bill 21:35 @yard /otto",
            "car 23:05-23:35 @road /otto",
            dials = listOf("book -7"),
        )
}

private object SampleSpeech : NightSpeech {
    override fun day(date: StoryDate) = date.format().substringBeforeLast(' ')

    override fun length(minutes: Int) = "$minutes minutes"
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
