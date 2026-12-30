package studio.script.model.story

import kotlinx.serialization.Serializable
import studio.kernel.PlaceId
import studio.kernel.StoryInstant
import studio.script.model.frozenList
import studio.script.model.ir.PlaceSerializer
import studio.script.model.ir.SetOf
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Target

/** One line of the timeline: a person, a phone, a car. A phone is not the hand that held it, so each has its own. */
@Serializable
@JvmInline
public value class LaneId(
    public val value: String,
) {
    override fun toString(): String = value
}

/** What a row of the finished line stands on. */
public sealed interface TimelineRow {
    public val lane: LaneId
    public val at: StoryInstant
    public val until: StoryInstant
    public val sources: List<Target>
}

/**
 * One source puts one lane at one time. [shown] is what the source prints, [offset] is what must be added when its
 * clock is wrong, and [at] is the true minute. It vouches for [lasts] minutes; a message or a sighting for none.
 * Somebody who says "about nine" may mean [about] minutes earlier or later.
 */
@Suppress("LongParameterList")
public data class LaneFact(
    val source: Target,
    override val lane: LaneId,
    val shown: StoryInstant,
    val lasts: Int = 0,
    val place: PlaceId? = null,
    val offset: Int = 0,
    val about: Int = 0,
) : TimelineRow {
    init {
        require(lasts >= NONE && about >= NONE) { "A fact cannot end before it begins" }
    }

    override val at: StoryInstant get() = shown + offset.toLong()
    override val until: StoryInstant get() = at + lasts.toLong()
    override val sources: List<Target> get() = listOf(source)
}

/** The minutes between two facts of one lane that nobody vouches for. */
public data class Gap(
    val after: LaneFact,
    val before: LaneFact,
) : TimelineRow {
    override val lane: LaneId get() = after.lane
    override val at: StoryInstant get() = after.until
    override val until: StoryInstant get() = before.at
    val minutes: Int get() = (until - at).toInt()
    override val sources: List<Target> get() = listOf(after.source, before.source)

    /** What a player hands in when he marks it. */
    val answer: Target get() = SpanTarget(at, until, lane.value)
}

/** Two sources put one lane in two places. [needs] is the road between them; zero when both hold it at once. */
public data class Clash(
    val first: LaneFact,
    val second: LaneFact,
    val needs: Int = 0,
) : TimelineRow {
    override val lane: LaneId get() = second.lane
    override val at: StoryInstant get() = minOf(first.until, second.at)
    override val until: StoryInstant get() = maxOf(second.at, minOf(first.until, second.until))
    override val sources: List<Target> get() = listOf(first.source, second.source)

    /** What a player hands in when he says that these two cannot both be true. */
    val answer: Target get() = SetOf(sources.toSet())
}

/** The road between two places, the same both ways. Zero minutes joins two names of one spot. */
@Serializable
public data class Way(
    @Serializable(with = PlaceSerializer::class)
    val from: PlaceId,
    @Serializable(with = PlaceSerializer::class)
    val to: PlaceId,
    val minutes: Int,
)

/** By true time, cut where no lane has anything for more than two days: a night long ago is a night of its own. */
public fun Collection<LaneFact>.nights(): List<List<LaneFact>> {
    val nights = mutableListOf<MutableList<LaneFact>>()
    var reach: StoryInstant? = null
    for (fact in sortedBy { it.at }) {
        val last = reach
        if (last == null || fact.at - last > TWO_DAYS) nights.add(mutableListOf())
        nights.last().add(fact)
        reach = maxOf(last ?: fact.until, fact.until)
    }
    return nights
}

/**
 * Every silence of at least [atLeast] minutes, in the order it began. A longer fact covers what lies inside it, and no
 * silence reaches from one of the [nights] into another. Where a time is only about right, it has to be long enough
 * however early or late that was.
 */
public fun Collection<LaneFact>.gaps(atLeast: Int): List<Gap> =
    nights()
        .flatMap { it.lanes().values }
        .flatMap { facts -> facts.gapsOfOne(maxOf(atLeast, ONE_MINUTE)) }
        .sortedBy { it.at }

/**
 * Somebody further back may still have been there, and somebody further on may be back already, so all of them count. The
 * silence is named by the last and the first time that was said, for then nothing lies in it. Of those who said the same
 * minute the least sure is named, so that the number is not surer than they are.
 */
private fun List<LaneFact>.gapsOfOne(atLeast: Int): List<Gap> {
    val back =
        asReversed()
            .map { it.at + -it.about.toLong() }
            .runningReduce { soonest, one -> minOf(soonest, one) }
            .asReversed()
    var last = first()
    var gone = last.until
    return buildList {
        for ((index, fact) in this@gapsOfOne.withIndex()) {
            if (back[index] - gone >= atLeast) {
                val first = this@gapsOfOne.drop(index).takeWhile { it.at == fact.at }
                add(Gap(last, first.maxBy { it.about }))
            }
            last = maxOf(fact, last, LEAVING)
            gone = maxOf(gone, fact.until + fact.about.toLong())
        }
    }
}

/** Who was there last. Of two that end together the one that is less sure, and then the later one. */
private val LEAVING = compareBy<LaneFact>({ it.until }, { it.about })

/**
 * Every fact that cannot be true together with an earlier one of its lane, with the closest such fact for each other
 * spot. To ask about one pair, give only that pair. A pair no [ways] names clashes only while both hold the lane, for
 * nobody has said how far it is. Times that are only about right clash if they do at every minute that may be meant.
 */
public fun Collection<LaneFact>.clashes(ways: Collection<Way> = emptyList()): List<Clash> {
    val roads = Roads(ways)
    return lanes().values.flatMap { it.clashesOfOne(roads) }.sortedBy { it.at }
}

/** Two names of one spot share every road. Where they were given different ones, the shorter is enough to be there. */
private class Roads(
    ways: Collection<Way>,
) {
    private val spots = mutableMapOf<PlaceId, PlaceId>()
    private val roads = mutableMapOf<Set<PlaceId>, Int>()

    init {
        val (names, long) = ways.partition { it.minutes == NONE }
        for (way in names) {
            val from = spot(way.from)
            val to = spot(way.to)
            for (place in spots.filterValues { it == from }.keys + from) spots[place] = to
        }
        for (way in long) roads.merge(setOf(spot(way.from), spot(way.to)), way.minutes, ::minOf)
    }

    fun spot(place: PlaceId): PlaceId = spots[place] ?: place

    fun between(
        from: PlaceId,
        to: PlaceId,
    ): Int? = roads[setOf(from, to)]
}

private fun List<LaneFact>.clashesOfOne(roads: Roads): List<Clash> =
    buildList {
        val vague = this@clashesOfOne.any { it.about > NONE }
        val last = LinkedHashMap<PlaceId, List<LaneFact>>()
        for (fact in this@clashesOfOne) {
            val here = fact.place?.let(roads::spot) ?: continue
            for ((spot, held) in last) {
                if (spot != here) held.firstNotNullOfOrNull { it.against(fact, roads.between(spot, here)) }?.let(::add)
            }
            val held = last[here].orEmpty()
            // One that ends later says all that the others say, unless somebody is not sure of his time.
            last[here] = (listOf(fact) + held).sortedByDescending { it.until }.let { if (vague) it else it.take(ONE) }
        }
    }

/**
 * One of the two may have been first when their times are only about right, so both orders are tried. They hold him at once
 * only if they do in both. Otherwise there is a minute at which only the road is too long.
 */
private fun LaneFact.against(
    later: LaneFact,
    road: Int?,
): Clash? {
    val apart = (about + later.about).toLong()
    val needs = needs(later, road, apart) ?: return null
    val turned = if (apart > NONE) later.needs(this, road, apart) ?: return null else needs
    return Clash(this, later, maxOf(needs, turned))
}

/** The road that is missing when [later] came [apart] minutes later still; zero when both hold the lane at once. */
private fun LaneFact.needs(
    later: LaneFact,
    road: Int?,
    apart: Long,
): Int? {
    val came = later.at + apart
    return when {
        came < until || came == at -> NONE
        road != null && came - until < road -> road
        else -> null
    }
}

/** Facts of each lane by true time; sources of one minute keep the order in which they were given. */
public fun Collection<LaneFact>.lanes(): Map<LaneId, List<LaneFact>> = sortedBy { it.at }.groupBy { it.lane }

/** The finished line as one paper: what is known, with the silences and contradictions the player marked in it. */
public class Chronology(
    facts: Collection<LaneFact>,
    marks: Collection<TimelineRow> = emptyList(),
) {
    /**
     * By true time. At one minute a fact stands before the mark that begins with it, and facts keep the order in which
     * they were given: the order of the table, never the order in which the player found them.
     */
    public val rows: List<TimelineRow> =
        (facts + marks.filterNot { it is LaneFact }).distinct().sortedBy { it.at }.frozenList()
}

private const val NONE = 0
private const val ONE = 1
private const val ONE_MINUTE = 1
private const val TWO_DAYS = 2_880
