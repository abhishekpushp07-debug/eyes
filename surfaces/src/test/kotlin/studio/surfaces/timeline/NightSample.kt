package studio.surfaces.timeline

import kotlinx.collections.immutable.toImmutableList
import studio.kernel.PlaceId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.Words
import studio.script.model.ir.Target
import studio.script.model.story.Gap
import studio.script.model.story.LaneFact
import studio.script.model.story.LaneId
import studio.script.model.story.Way
import studio.script.model.story.clashes
import studio.script.model.story.gaps

/**
 * A night from lines like `gate_book 21:00-21:10 @gate %register /mina`: paper, time, place, clock and lane. A time over
 * 24:00 is the next day, and `#desk_book` is where the paper lies when that is not its first word. `~10` is ten minutes
 * earlier or later. A dial is written `register -7`, a road `gate pier 40`.
 */
internal fun night(
    vararg lines: String,
    dials: List<String> = emptyList(),
    roads: List<String> = emptyList(),
    speech: NightSpeech = SampleSpeech,
): Night {
    val facts = lines.map(::laneFact)
    val marks = lines.map(::marksOf)
    val clocks =
        dials.map { it.split(' ') }.map { (id, minutes) ->
            NightDial(id, "Gate $id", minutes.toInt(), "The gate runs ahead by seven", "Kit")
        }
    val names = facts.map { it.lane }.distinct()
    return Night(
        names.map { NightLane(it, it.value) }.toImmutableList(),
        facts
            .mapIndexed { index, fact ->
                val words = lines[index].substringBefore(' ').replace('_', ' ')
                NightNote(
                    words,
                    (marks[index]['#'] ?: words).replace('_', ' '),
                    fact.place?.value?.replace('_', ' '),
                    marks[index]['%'],
                )
            }.toImmutableList(),
        clocks.toImmutableList(),
        SampleReading(facts, marks.map { it['%'] }, clocks, roads.map(::road)),
        speech,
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
    val papers =
        night(
            "Ticket_for_one,_night_boat 20:00 @pier_two #Boat_office",
            "Cart_in,_one_crate,_two_people 21:09 @east_gate %register #Gate_register",
            "I_am_at_the_desk,_come_up 21:02 @reading_room #Kit",
            "Lamp_out 21:40 @reading_room #Night_round",
            "Door_locked 21:41 #Night_round",
            "The_last_boat_was_full 24:05 @pier_two #Kit",
            dials = listOf("register -7"),
            roads = listOf("reading_room east_gate 10"),
        )
    private val evening =
        arrayOf(
            "door 19:40 @hall /mina",
            "way 19:44 /mina",
            "tea 20:05-20:50 @yard /mina",
            "book 21:02 @gate %register /mina",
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
        )

    /** Two of them did not look at a clock. */
    val about =
        night(
            "door 20:30 @hall",
            "Kit_heard_her 21:00 @yard ~10",
            "boat 21:45 @pier",
            "row 22:20-22:50 @gate %register ~5",
            "lamp 20:50 /otto",
            "tea 21:35 ~15 @yard /otto",
            dials = listOf("register -7"),
        )
    val three = night(*evening)

    /** The same evening after he has read that the register is fast. */
    val clock = night(*evening, dials = listOf("register -7"))
}

private object SampleSpeech : NightSpeech {
    private val talk = NightSentences(Words.of("en"))

    override fun day(date: StoryDate) = date.format().substringBeforeLast(' ')

    override fun length(minutes: Int) = "$minutes minutes"

    override fun clock(dial: NightDial) = talk.clock(dial)

    override fun right(dial: NightDial) = talk.right(dial)

    override fun forgotten(dial: NightDial) = talk.forgotten(dial)

    override fun about(said: String) = talk.about(said)

    override fun at(fact: LaneFact) = talk.at(fact)

    override fun silence(
        gap: Gap,
        sure: Boolean,
    ) = talk.silence(gap, sure)

    override fun split(
        first: LaneFact,
        second: LaneFact,
        one: String,
        other: String,
    ) = talk.split(first, second, one, other)

    override fun time(fact: LaneFact) = talk.time(fact)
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
        about = marks['~']?.toInt() ?: SURE,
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
private const val SURE = 0
private const val MARK = 1
private const val HOUR = 60L
private const val SHORTEST = 5
