package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.ThreadId
import studio.script.model.story.BEFORE_EPISODE
import studio.script.model.story.WatchRule

private typealias Terms = Set<FlagExpr.Term>

/** Joins the conditions of a line, of its answer and of the doors it passes. Two that exclude each other make no road. */
internal class ReadRoads(
    private val talk: Talk,
) {
    private val everywhere = listOf<Terms>(emptySet())
    private val seats = talk.seats.groupBy({ it.thread }, { it.person })

    fun of(speech: Speech): List<ReadRoad> {
        val at = speech.at ?: return speech.readers().map { ReadRoad(it, first, BEFORE_EPISODE, null, null, null) }
        val here = talk.given(at)
        val inside =
            speech.readers().flatMap { person ->
                val thread = speech.thread?.takeIf { person !in setOf(speech.from, speech.holder, talk.player) }
                val seat = thread?.let { Door.Seat(it, person) }
                val ways = (seat?.let { standing(it, at) } ?: everywhere).map { here + it }
                if (seat == null || !speech.delivered) ways.roads(person, at, null) else ways.opened(seat, at, here)
            }
        val always = inside.filter { it.given == here.by(at)?.expr() }.mapTo(mutableSetOf()) { it.person }
        val along = speech.thread?.let { watchers(it, at, here) }.orEmpty()
        return inside + along.filter { it.person !in always }
    }

    /** What was only delivered reaches him when he is next seen there. After a time that is sure nothing later counts. */
    private fun List<Terms>.opened(
        seat: Door.Seat,
        after: Moment,
        here: Terms,
    ): List<ReadRoad> {
        val times = talk.wakes[seat].orEmpty().filter { it > after }
        val sure = times.firstOrNull { here.containsAll(talk.given(it)) }
        val counted = times.filter { sure == null || it <= sure }
        return counted.flatMap { moment -> map { it + talk.given(moment) }.roads(seat.person, moment, null) }
    }

    private val first = talk.chapters.firstOrNull()?.number ?: BEFORE_EPISODE

    private fun Speech.readers(): Set<ContactId> =
        setOfNotNull(from, holder, talk.player) + near.orEmpty() + seats[thread].orEmpty()

    private fun watchers(
        thread: ThreadId,
        at: Moment,
        here: Terms,
    ): List<ReadRoad> {
        val now = talk.chapter(at.op)
        val roads =
            now.rules.values.filter { thread in it.threads }.flatMap { rule ->
                val ways = standing(Door.Window(rule.id), at).map { it + here + rule.terms }
                ways.roads(rule.reader, at, rule.id)
            }
        val later =
            talk.chapters.dropWhile { it !== now }.flatMap { chapter ->
                chapter.rules.values.filter { it.past && thread in it.threads }.flatMap { rule ->
                    openings(rule, chapter).filter { it.first > at }.flatMap { (moment, ways) ->
                        ways.map { it + here + rule.terms + talk.given(moment) }.roads(rule.reader, moment, rule.id)
                    }
                }
            }
        return roads + later.sortedWith(compareBy({ it.episode }, { it.pc }))
    }

    /** The moments of a chapter at which a window opens that was shut: at a border, or by an answer it waits for. */
    private fun openings(
        rule: WatchRule,
        chapter: Chapter,
    ): List<Pair<Moment, List<Terms>>> {
        val door = Door.Window(rule.id)
        val borders = talk.turns[door].orEmpty().filter { it.opens && !it.carried && it.at.op in chapter.ops }
        val answers =
            rule.terms.filterNot { it.negated }.flatMap { term ->
                talk.setters[term.flag].orEmpty().filter { it in chapter.ops }.flatMap { op ->
                    val ask = talk.step(op).question
                    ask
                        ?.options
                        .orEmpty()
                        .indices
                        .filter {
                            term.flag in
                                ask
                                    ?.sets(
                                        it,
                                    ).orEmpty()
                        }.map { Moment(op, it) }
                }
            }
        return borders.map { it.at to everywhere } + answers.map { it to standing(door, it) }
    }

    /** In which worlds the door stands open just before the words of this moment. */
    private fun standing(
        door: Door,
        at: Moment,
    ): List<Terms> {
        val start = if (door in talk.seated) everywhere else emptyList()
        return talk.turns[door].orEmpty().takeWhile { it.at <= at }.fold(start) { ways, turn ->
            val given = if (turn.carried) emptySet() else talk.given(turn.at)
            if (turn.opens) {
                (ways + listOf(given)).tidy()
            } else {
                ways
                    .flatMap { way ->
                        given.map { way + it.opposite() }
                    }.tidy()
            }
        }
    }

    private fun List<Terms>.roads(
        person: ContactId,
        at: Moment,
        rule: String?,
    ): List<ReadRoad> {
        val chapter = talk.chapter(at.op)
        return mapNotNull { it.by(at) }.tidy().map { given ->
            ReadRoad(person, chapter.number, at.op - chapter.ops.first, at.option, given.expr(), rule)
        }
    }

    /** A flag that nothing has set by then stands nowhere, so it forbids nothing and allows nothing. */
    private fun Terms.by(at: Moment): Terms? {
        val (open, never) =
            partition { term ->
                talk.setters[term.flag].orEmpty().any {
                    it < at.op ||
                        (it == at.op && at.option != null)
                }
            }
        return open.toSet().takeIf { never.all { it.negated } }
    }

    private fun Terms.expr(): FlagExpr? =
        takeIf { it.isNotEmpty() }?.let { FlagExpr(sortedBy { term -> term.flag.value }) }

    /** Drops what cannot be and what another way already says. */
    private fun List<Terms>.tidy(): List<Terms> {
        val possible = filter { way -> way.none { it.opposite() in way } }.distinct()
        // Open in both branches is open.
        val joined = possible.flatMap { way -> way.filter { way - it + it.opposite() in possible }.map { way - it } }
        val all = (possible + joined).distinct()
        return all.filter { way -> all.none { it != way && way.containsAll(it) } }
    }

    private val WatchRule.terms: Terms get() = given?.terms.orEmpty().toSet()
}

internal fun FlagExpr.Term.opposite(): FlagExpr.Term = copy(negated = !negated)
