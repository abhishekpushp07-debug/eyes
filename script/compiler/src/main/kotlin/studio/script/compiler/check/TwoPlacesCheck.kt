package studio.script.compiler.check

import studio.kernel.Graphemes
import studio.kernel.PlaceId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.book.Asked
import studio.script.compiler.book.TIMELINE_TOOL
import studio.script.compiler.book.TimelineBook
import studio.script.compiler.book.asked
import studio.script.compiler.book.isSame
import studio.script.model.ir.Target
import studio.script.model.story.Clash
import studio.script.model.story.clashes

/**
 * One person in two places, told from the script alone. It stays silent about ways of play that exclude each other,
 * about a clash that a question asks for, and about two scenes in a row that share a minute: there they walk along.
 */
internal class TwoPlacesCheck(
    input: SeasonInput,
    private val book: TimelineBook? = null,
) {
    private val lines = PeopleLines(input, book)
    private val ways = book?.ways.orEmpty()
    private val names =
        input.episodes.fold(book?.places.orEmpty()) { all, next ->
            next.pack.places +
                all
        }
    private val meant =
        input.episodes
            .flatMap { it.pack.interactions }
            .filter { it.tool == TIMELINE_TOOL }
            .flatMap { it.options }
            .flatMap { it.targets }
            .mapNotNull { (it.asked() as? Asked.Pair)?.things }

    /** Two presences of one person that cannot both be true. [isMeant] when a question asks for just these two. */
    class Finding(
        val first: Presence,
        val second: Presence,
        val clash: Clash,
        val isMeant: Boolean,
    )

    /** What nobody has asked for, and so is a fault. */
    fun findings(): List<Finding> = every().filterNot { it.isMeant }

    /** Also what the writer has built her question on. */
    fun every(): List<Finding> =
        lines.all
            .filter { it.fact.place != null }
            .groupBy { it.fact.lane }
            .values
            .flatMap(::ofOne)

    fun check(): List<Problem> =
        both().map { (found, words) ->
            Problem(ProblemCode.STORY_TWO_PLACES, Severity.WARNING, "$words\n${advice(found)}", found.second.ref)
        }

    /** The same two scenes once, however many people they tear apart, and the words for it. */
    fun both(found: List<Finding> = findings()): List<Pair<Finding, String>> =
        found
            .groupBy { setOf(it.first.stand, it.second.stand) }
            .values
            .map { same -> same.first() to words(same.map { lines.name(it.clash.lane) }.distinct(), same.first()) }

    private fun ofOne(line: List<Presence>): List<Finding> {
        val here = line.distinctBy { listOf(it.fact.at, it.fact.until, it.fact.place, it.spot, it.stated) }
        val pairs = here.flatMapIndexed { index, one -> here.drop(index.inc()).map { one to it } }
        return pairs.filter { (a, b) -> a.fact.place != b.fact.place }.mapNotNull { (a, b) ->
            val clash = listOf(a.fact, b.fact).clashes(ways).singleOrNull() ?: return@mapNotNull null
            if (samePaper(a, b) || walked(a, b, clash) || !together(a, b)) return@mapNotNull null
            val (first, second) = if (clash.first == a.fact) a to b else b to a
            Finding(first, second, clash, asked(a, b))
        }
    }

    /** One paper is one witness. What it says of itself twice is for the reader to see. */
    private fun samePaper(
        a: Presence,
        b: Presence,
    ): Boolean = a.stated?.found?.paper != null && a.stated.found.paper == b.stated?.found?.paper

    /** Two scenes in a row that share a minute, and nobody has said how long the way is. */
    private fun walked(
        a: Presence,
        b: Presence,
        clash: Clash,
    ): Boolean {
        val later = clash.second.copy(shown = clash.second.shown + A_MINUTE)
        val known = listOf(clash.first, later).clashes(ways).isNotEmpty()
        return !known && a.stated == null && b.stated == null && lines.nextScene(a, b)
    }

    private fun together(
        a: Presence,
        b: Presence,
    ): Boolean = lines.play.meets(setOfNotNull(a.spot, b.spot))

    /** A question asks for this pair, or for two things that say the same as these two. */
    private fun asked(
        a: Presence,
        b: Presence,
    ): Boolean =
        meant.any { things ->
            things.any { x -> says(a, x) && things.any { y -> x != y && says(b, y) } }
        }

    private fun says(
        one: Presence,
        thing: Target,
    ): Boolean =
        one.stated
            ?.fact
            ?.source
            ?.isSame(thing) == true ||
            book?.facts.orEmpty().any {
                it.fact.source.isSame(thing) && it.fact.lane == one.fact.lane && it.fact.place == one.fact.place
            }

    private fun words(
        who: List<String>,
        finding: Finding,
    ): String {
        val (first, second) = listOf(finding.first, finding.second).map { it.fact }
        val (here, there) = listOf(finding.first, finding.second).map(::line)
        val from = name(first.place)
        val to = name(second.place)
        val people = who.joinToString(" and ")
        val needs = finding.clash.needs
        return if (needs == NONE) {
            "$people cannot be at $from and at $to at ${finding.clash.at.clock}.\n$here\n$there"
        } else {
            "$people cannot come from $from to $to in time: the way takes $needs minutes.\n$here\n$there"
        }
    }

    private fun advice(finding: Finding): String =
        if (finding.clash.needs == NONE) {
            "Change a time or a place. If the two are one spot, add a [[road]] of 0 minutes to the timeline book."
        } else {
            "Change a time, a place or the [[road]] between them."
        }

    private fun line(one: Presence): String {
        val short = Graphemes.take(one.words, QUOTE)
        val words = if (short == one.words) short else short.trimEnd() + "…"
        return "${one.ref.file}, line ${one.ref.line} · ${one.fact.at.clock} · ${name(one.fact.place)} · $words"
    }

    private fun name(place: PlaceId?): String = names[place] ?: place?.value.orEmpty()

    private companion object {
        const val NONE = 0
        const val A_MINUTE = 1L
        const val QUOTE = 64
    }
}
