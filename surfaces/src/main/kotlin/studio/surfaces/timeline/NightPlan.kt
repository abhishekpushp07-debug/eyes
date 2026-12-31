package studio.surfaces.timeline

import studio.kernel.StoryInstant
import studio.script.model.story.Clash
import studio.script.model.story.Gap
import studio.script.model.story.LaneFact
import studio.script.model.story.lanes
import java.util.IdentityHashMap
import kotlin.math.abs

/** A kept thing at its true minute. [index] is its place among the notes of the night. */
internal class Thing(
    val index: Int,
    val note: NightNote,
    val fact: LaneFact,
) {
    val from: Double = fact.at.minutes
    val to: Double = fact.until.minutes

    /** Its minute is the one that was meant. */
    val isSure: Boolean get() = fact.about == EXACT
}

/** A silence and the two things it lies between. [isSure] when nobody can have meant a minute inside it. */
internal class Quiet(
    val gap: Gap,
    val after: Thing,
    val before: Thing,
    val isSure: Boolean,
) {
    fun sure(isSure: Boolean) = Quiet(gap, after, before, isSure)
}

private fun List<Thing>.isSure(gap: Gap): Boolean {
    val (from, to) = gap.at.minutes to gap.until.minutes
    return all { it.isSure || it.to + it.fact.about <= from || it.from - it.fact.about >= to }
}

/** One lane in minutes. [room] is how far each thing stands from every thing whose words come first. */
internal class PlannedLane(
    val lane: NightLane,
    val things: List<Thing>,
    val silences: List<Quiet>,
    val doubles: List<TwoPlaces>,
) {
    val room: DoubleArray = roomForWords(DoubleArray(things.size) { things[it].from })

    /** How far the next thing above or below stands: room for a second line of words that never closes again. */
    val near: DoubleArray =
        DoubleArray(things.size) { index ->
            minOf(
                things.getOrNull(index - NEXT)?.let { things[index].from - it.from } ?: Double.MAX_VALUE,
                things.getOrNull(index + NEXT)?.let { it.from - things[index].from } ?: Double.MAX_VALUE,
            )
        }

    /** The thing in the other place, for each thing that has one. */
    val against: Map<Thing, Thing> =
        IdentityHashMap<Thing, Thing>().apply {
            for (pair in doubles.asReversed()) {
                put(pair.first, pair.second)
                put(pair.second, pair.first)
            }
        }
}

/** Two things that put one lane in two places, from the minute [from] to the minute [to]. */
internal class TwoPlaces(
    val first: Thing,
    val second: Thing,
    val from: Double,
    val to: Double,
)

/** A night read once for one setting of the clocks. Zooming and panning ask it nothing twice. */
internal class NightPlan(
    val night: Night,
    val turned: Set<String> = emptySet(),
) {
    val origin: Double = night.ends?.first ?: NOWHERE
    val lanes: List<PlannedLane>

    /** In the order of the notes. */
    val things: List<Thing>

    /** The thing of another setting of the clocks at its minute in this one. */
    fun again(thing: Thing): Thing = things[thing.index]

    /** The silence between the same two things, when they are neighbours here too. */
    fun again(quiet: Quiet): Quiet? = between(again(quiet.after), again(quiet.before))

    /** The thing of another night that is this one too, whatever the clocks say there. Null when he has let go of it since. */
    fun of(thing: Thing): Thing? = things.firstOrNull { it.fact.asPrinted() == thing.fact.asPrinted() }

    fun of(quiet: Quiet): Quiet? = between(of(quiet.after), of(quiet.before))

    /** The silence that lies between these two. It is the same one when another thing of the same minute names its end. */
    fun between(
        after: Thing?,
        before: Thing?,
    ): Quiet? {
        if (after == null || before == null) return null
        return lanes
            .firstOrNull { after in it.things && before in it.things }
            ?.silences
            ?.firstOrNull { it.after.to == after.to && it.before.from == before.from }
    }

    /** Whether these are the two sides of a split, the first strand first. */
    fun parts(things: List<Thing>): Boolean =
        lanes.any { lane -> lane.doubles.any { listOf(it.first, it.second) == things } }

    init {
        val facts = night.reading.facts(turned)
        val every = HashMap<LaneFact, Thing>(facts.size)
        facts.forEachIndexed { index, fact -> every[fact] = Thing(index, night.notes[index], fact) }
        things = facts.map(every::getValue)
        val byLane = facts.lanes()
        val silences = night.reading.silences(turned).groupBy(Gap::lane)
        val doubles = night.reading.doubles(turned).groupBy(Clash::lane)
        lanes =
            night.lanes.map { lane ->
                val own = byLane[lane.id].orEmpty().map(every::getValue)
                PlannedLane(
                    lane,
                    own,
                    silences[lane.id].orEmpty().map {
                        Quiet(it, every.getValue(it.after), every.getValue(it.before), own.isSure(it))
                    },
                    doubles[lane.id].orEmpty().map {
                        TwoPlaces(
                            every.getValue(it.first),
                            every.getValue(it.second),
                            it.at.minutes,
                            it.until.minutes,
                        )
                    },
                )
            }
    }
}

private fun LaneFact.asPrinted(): LaneFact = copy(offset = EXACT)

/** The same number for the same fact in every process and whichever clocks are turned. */
internal val LaneFact.sign: Int get() = asPrinted().toString().hashCode()

internal val StoryInstant.minutes: Double get() = epochMinute.toDouble()

/**
 * Whose words come first when there is little room: always the thing furthest from all that already speak. A word that
 * has once found room keeps it while the view comes closer, so nothing flickers under spreading fingers.
 */
private fun roomForWords(minutes: DoubleArray): DoubleArray {
    val room = DoubleArray(minutes.size) { Double.MAX_VALUE }
    val waiting = BooleanArray(minutes.size) { true }
    repeat(minutes.size) {
        var next = waiting.indexOf(true)
        for (index in next until minutes.size) if (waiting[index] && room[index] > room[next]) next = index
        waiting[next] = false
        for (index in minutes.indices) {
            if (waiting[index]) room[index] = minOf(room[index], abs(minutes[index] - minutes[next]))
        }
    }
    return room
}

private const val NEXT = 1
private const val NOWHERE = 0.0
private const val EXACT = 0
