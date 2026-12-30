package studio.script.compiler.book

import studio.kernel.StoryInstant
import studio.script.compiler.check.Fact
import studio.script.compiler.check.Road
import studio.script.compiler.check.RoadWords
import studio.script.compiler.check.Source
import studio.script.compiler.check.isBehind
import studio.script.compiler.check.written
import studio.script.model.Cast
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target
import studio.script.model.story.LaneFact
import studio.script.model.story.LaneId

/** Says what stands in the way of an answer, by the names the writer gave to things. */
internal class NoAnswer(
    private val night: AskedNight,
    private val words: RoadWords,
    private val book: TimelineBook,
    private val cast: Cast,
) {
    /** The two ends of a silence. */
    private class End(
        val verb: String,
        val minute: StoryInstant,
        val of: (LaneFact) -> StoryInstant,
    )

    /** On the [road] it is not there. [everywhere]: nor on any other. */
    fun say(
        label: String,
        asked: Asked,
        road: Road,
        everywhere: Boolean,
    ): String {
        val (what, why) =
            when (asked) {
                is Asked.Silence -> {
                    val line = asked.lane?.let { " on the line of ${name(it)}" }.orEmpty()
                    "the silence from ${asked.from.clock} to ${asked.to.clock}$line" to silence(asked, road)
                }

                is Asked.Pair -> {
                    asked.things.joinToString(" against ") { it.called() } to pair(asked, road)
                }
            }
        val found = if (everywhere) "nobody can find that" else "not everybody can find that"
        val example = if (everywhere) "" else words.example(road)
        return "\"$label\" asks for $what, and $found: $why.$example"
    }

    private fun silence(
        asked: Asked.Silence,
        road: Road,
    ): String {
        val ends = listOf(End("ends", asked.from) { it.until }, End("begins", asked.to) { it.at })
        // Without a name of a line it is asked for on the one that comes nearest to it.
        val lane =
            asked.lane ?: night.things.map { it.fact.lane }.minBy { lane -> ends.count { !it.isHeld(lane, road) } }
        val turned = night.known(road)
        val inside =
            night.things
                .filter { it.fact.lane == lane && night.on(it, road) }
                .map { it to night.laid(it, turned) }
                .filter { (_, fact) -> fact.at < asked.to && fact.until > asked.from }
        if (inside.isNotEmpty()) {
            return inside.joinToString(" and ") { (thing, fact) -> "${called(thing, fact)} fills it" }
        }
        val open = ends.filterNot { it.isHeld(lane, road) }
        return if (open.isEmpty()) short(asked, lane) else open.joinToString(" and ") { it.missing(lane, road) }
    }

    private fun End.isHeld(
        lane: LaneId,
        road: Road,
    ): Boolean = night.line(road, night.known(road), strays = false).any { it.lane == lane && of(it) == minute }

    /** What would stand at this end if he had it, knew its clock or knew its number. */
    private fun End.missing(
        lane: LaneId,
        road: Road,
    ): String {
        val clocks = night.dials.mapTo(mutableSetOf()) { it.clock.id }
        val things = night.things.filter { it.fact.lane == lane || it.behind == lane }
        val thing =
            things.find { of(night.laid(it, clocks)) == minute } ?: return things.shown(this)?.let {
                "${it.fact.source.called()} prints ${minute.clock}, and by the right clock that was " +
                    "${of(night.laid(it, clocks)).clock}"
            } ?: "nothing on the line of ${name(lane)} $verb at ${minute.clock}"
        val called = called(thing, night.laid(thing, clocks))
        return when {
            thing.behind == lane -> "$called comes from a number without a name, so it stands on a line of its own"
            thing.stray -> "$called is not said to everybody"
            night.on(thing, road) -> "$called stands there only by the right clock, and ${unread(thing)}"
            else -> "$called ${absent(thing.ways, thing.home)}"
        }
    }

    /** The one that would stand at this end if its clock were right. */
    private fun List<LineThing>.shown(end: End): LineThing? = find { end.of(night.laid(it, emptySet())) == end.minute }

    private fun short(
        asked: Asked.Silence,
        lane: LaneId,
    ): String {
        val least = night.table.shortest
        return when {
            asked.to - asked.from < least -> {
                "nothing shorter than $least minutes is a silence in this book"
            }

            night.things.any { it.fact.lane == lane && it.fact.about > NONE } -> {
                "with a time that is only about right it may be shorter than $least minutes"
            }

            else -> {
                "it reaches from one night into another"
            }
        }
    }

    private fun pair(
        asked: Asked.Pair,
        road: Road,
    ): String {
        val sides = asked.things.map { thing -> thing to night.things.filter { it.fact.source.isSame(thing) } }
        val gone =
            sides.filter { (_, some) -> some.none { night.on(it, road) } }.map { (thing, some) ->
                "${thing.called()} ${some.firstOrNull()?.let {
                    absent(
                        it.ways,
                        it.home,
                    )
                } ?: "says nothing about a time"}"
            }
        if (gone.isNotEmpty()) return gone.joinToString(" and ")
        val here = sides.flatMap { it.second }.filter { night.on(it, road) }
        val clocks = night.dials.mapTo(mutableSetOf()) { it.clock.id }
        val known = night.known(road)
        if (night.clash(asked, night.line(road, clocks)) != null) {
            val wrong = here.first { it.fact.clock in clocks && it.fact.clock !in known }
            return "they disagree only by the right clock, and ${unread(wrong)}"
        }
        return "they do not disagree: ${here.joinToString(" and ") { stands(night.laid(it, known)) }}"
    }

    private fun stands(fact: LaneFact): String {
        val place = fact.place?.let(book.places::get)
        val where = if (place == null) "is somewhere, for the book names no place," else "is at $place"
        return "${name(fact.lane)} $where at ${fact.at.clock}"
    }

    /** What tells of the clock that printed this thing. */
    private fun unread(thing: LineThing): String {
        val dial = night.dials.first { it.clock.id == thing.fact.clock }
        return "what tells of the clock \"${dial.clock.name}\" ${absent(dial.ways, dial.home)}"
    }

    private fun absent(
        ways: Ways,
        home: FileOrigin,
    ): String {
        if (!ways.isNullOrEmpty()) return ways.joinToString(" or ", transform = ::absent)
        val here = FileOrigin(home.season, night.question.episode)
        return when {
            home == here -> "never reaches him"
            book.isBefore(home, here) -> "belongs to episode ${home.episode}, and only a clue is told again"
            else -> "comes only in episode ${home.episode}"
        }
    }

    private fun absent(way: Source): String {
        val line = words.place(way.place)
        return when {
            way.place.isBehind(night.question) -> "comes after this question ($line)"
            way.fact is Fact.Chose -> "comes only with one answer ($line)"
            way.guard != null -> "comes only on the road ${way.guard} ($line)"
            way.lies -> "is only offered, and the offer can pass ($line)"
            else -> "is not certain ($line)"
        }
    }

    private fun called(
        thing: LineThing,
        fact: LaneFact,
    ): String {
        val source = thing.fact.source
        val time = if (fact.lasts == NONE) "${fact.at.clock}" else "${fact.at.clock} to ${fact.until.clock}"
        if (source !is Target.Message) return "${source.called()} of $time"
        val line =
            thing.ways
                ?.firstOrNull()
                ?.let { " (${words.place(it.place)})" }
                .orEmpty()
        return (if (source.fragment == REFUSAL) "an answer to a wrong proof" else "a message") + " of $time$line"
    }

    private fun Target.called(): String =
        when (this) {
            is LogRowTarget -> "row($file, $number)"
            is Target.Line -> "line($file, $number)"
            else -> written()
        }

    private fun name(lane: LaneId): String =
        book.lanes.find { it.id == lane }?.name
            ?: cast.contacts.find { it.id.value == lane.value }?.name
            ?: "a number without a name"

    private companion object {
        const val NONE = 0
    }
}
