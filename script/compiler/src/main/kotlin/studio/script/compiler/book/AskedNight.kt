package studio.script.compiler.book

import studio.script.compiler.check.Fact
import studio.script.compiler.check.Road
import studio.script.compiler.check.Source
import studio.script.compiler.check.isBehind
import studio.script.compiler.lower.blocks
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Target
import studio.script.model.story.Clash
import studio.script.model.story.Gap
import studio.script.model.story.LaneFact
import studio.script.model.story.TimelineTable
import studio.script.model.story.clashes
import studio.script.model.story.gaps

/** The line as it can lie before one question, on each of the roads that lead there. */
internal class AskedNight(
    things: LineThings,
    val table: TimelineTable,
    val question: Fact.Passed,
    packs: List<EpisodePack>,
) {
    val things: List<LineThing> = things.all()
    val dials: List<LineDial> = things.dials()
    private val branches = packs.associate { it.header.episode to it.ops.blocks() }
    private val needs = this.things.associateWith { needs(it.ways) }
    private val told = dials.associateWith { needs(it.ways) }

    /** Only what touches an answer is worth looking at on every road. */
    fun watched(asked: List<Asked>): Set<Fact> {
        val near = things.filter { thing -> asked.any { thing.touches(it.long() ?: it) } }
        val clocks = dials.filter { dial -> near.any { it.fact.clock == dial.clock.id } }
        val branches = near.flatMap { it.past + listOfNotNull(it.through) }.mapNotNull { it.step() }
        return (near.map(needs::get) + clocks.map(told::get)).flatMapTo(branches.toMutableSet()) { it.orEmpty() }
    }

    /** With every clock turned that he has read of. What a wrong answer brings may be there, so both are tried. */
    fun stands(
        asked: Asked,
        road: Road,
    ): Boolean =
        when (asked) {
            is Asked.Silence -> listOf(true, false).all { silent(asked, line(road, known(road), it)) }
            is Asked.Pair -> clash(asked, line(road, known(road))) != null
        }

    /** Whether he can hand it in, right or wrong: a pair of things he has, or a silence that some clock makes. */
    fun canMark(
        asked: Asked,
        road: Road,
    ): Boolean =
        when (asked) {
            is Asked.Silence -> {
                val near = things.filter { it.touches(asked) }.mapNotNullTo(mutableSetOf()) { it.fact.clock }
                val turned = known(road).filter { it in near }.take(MOST_CLOCKS)
                val settings = turned.fold(listOf(emptySet<String>())) { all, id -> all + all.map { it + id } }
                settings.any { set -> listOf(true, false).any { silent(asked, line(road, set, it)) } }
            }

            is Asked.Pair -> {
                val laid = line(road, emptySet())
                asked.things.size == PAIR && asked.things.all { thing -> laid.any { it.source.isSame(thing) } }
            }
        }

    private fun silent(
        asked: Asked.Silence,
        laid: List<LaneFact>,
    ): Boolean = laid.gaps(table.shortest).any { it.isAsked(asked) }

    /** Two facts of these two things that cannot both be true. */
    fun clash(
        asked: Asked.Pair,
        laid: List<LaneFact>,
    ): Clash? {
        if (asked.things.size != PAIR) return null
        val (one, other) = asked.things.map { thing -> laid.filter { it.source.isSame(thing) } }
        val pairs = one.flatMap { a -> other.map { b -> listOf(a, b) } }
        return pairs.firstNotNullOfOrNull { it.clashes(table.ways).firstOrNull() }
    }

    fun line(
        road: Road,
        turned: Set<String>,
        strays: Boolean = true,
    ): List<LaneFact> = things.filter { on(it, road) && (strays || !it.stray) }.map { laid(it, turned) }

    fun laid(
        thing: LineThing,
        turned: Set<String>,
    ): LaneFact {
        val dial = dials.find { it.clock.id == thing.fact.clock && it.clock.id in turned }
        return thing.fact.laid(dial?.clock?.offset ?: RIGHT)
    }

    fun on(
        thing: LineThing,
        road: Road,
    ): Boolean = needs[thing].isMet(road) && thing.through?.isOn(road) != false && thing.past.none { it.isOn(road) }

    fun known(road: Road): Set<String> = dials.filter { told[it].isMet(road) }.mapTo(mutableSetOf()) { it.clock.id }

    /** A silence of days is one night only while somebody else is there in between, so everybody has a say about it. */
    private fun Asked.long(): Asked? =
        (this as? Asked.Silence)?.takeIf { it.to - it.from > TWO_DAYS }?.copy(lane = null)

    /** Whether it has a say about an answer, by the clock it shows or by the true one. */
    private fun LineThing.touches(asked: Asked): Boolean =
        when (asked) {
            is Asked.Pair -> {
                asked.things.any { fact.source.isSame(it) }
            }

            is Asked.Silence -> {
                val clocks = dials.mapTo(mutableSetOf()) { it.clock.id }
                (asked.lane ?: fact.lane) == fact.lane &&
                    listOf(emptySet(), clocks).map { laid(this, it) }.any {
                        it.at + -it.about.toLong() <= asked.to && it.until + it.about.toLong() >= asked.from
                    }
            }
        }

    private fun Source.isOn(road: Road): Boolean =
        !place.isBehind(question) && step().let { it == null || it in road.facts }

    private fun Set<Fact>?.isMet(road: Road): Boolean = this == null || any { it in road.facts }

    /** One of these a road must have brought about by then. Null when every road has, empty when none can. */
    private fun needs(ways: Ways): Set<Fact>? {
        val before = ways?.filterNot { it.place.isBehind(question) } ?: return null
        return before.mapTo(mutableSetOf()) { it.step() ?: return null }
    }

    /** A branch comes as a whole, so its first operation speaks for all of it. Outside of branches all roads meet. */
    private fun Source.step(): Fact? {
        if (fact is Fact.Chose || lies) return fact
        val branch = branches.getValue(place.episode)[place.op] ?: return null
        return if (fact is Fact.Passed) Fact.Passed(place.episode, branch.inc()) else fact
    }

    private companion object {
        const val RIGHT = 0
        const val PAIR = 2

        /** As `nights` cuts them. */
        const val TWO_DAYS = 2_880

        /** As many as the tool itself tries. */
        const val MOST_CLOCKS = 8
    }
}

private fun Gap.isAsked(silence: Asked.Silence): Boolean =
    at == silence.from && until == silence.to && (silence.lane == null || lane == silence.lane)
