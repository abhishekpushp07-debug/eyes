package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.bind.invalid
import studio.script.compiler.bind.question
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ContactKind
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.story.EndingTable
import studio.script.model.story.SealBook
import studio.script.model.story.StoryLine

/** The questions whose replies are put away unread, by episode and number. */
internal fun SeasonInput.sealed(): Set<Pair<Int, Int>> {
    val packs = episodes.associate { it.pack.header.episode to it.pack }
    val rows =
        books
            .of(SealBook.TABLE)
            ?.value
            ?.seal
            .orEmpty()
            .filter { it.at.season == tree.season.id }
    return rows.mapNotNull { row -> packs.question(row.at)?.let { row.at.episode to it } }.toSet()
}

/** Whether nothing gives a sealed answer away before its envelope opens, and whether the envelope is there when it opens. */
internal fun sealProblems(input: SeasonInput): List<Problem> {
    val book = input.books.of(SealBook.TABLE) ?: return emptyList()
    val player =
        input.source.cast.contacts
            .singleOrNull { it.kind == ContactKind.ME }
            ?.id ?: return emptyList()
    val earlier = mutableSetOf<StoryLine>()
    return book.value.seal.flatMapIndexed { index, row ->
        if (row.at.season != input.tree.season.id) return@flatMapIndexed emptyList()
        val at = book.at("seal[$index].at")
        if (!earlier.add(row.at)) {
            val advice = "One envelope can open at several lines: opens = [.., ..]."
            listOf(invalid(at, "This question is sealed twice. $advice", ProblemCode.BIND_CASE_INVALID))
        } else {
            SealRules(SealedQuestion(input, row, player, at), book.at("seal[$index].opens")).check()
        }
    }
}

/** One row of the book with what its rules share. */
internal class SealedQuestion(
    val input: SeasonInput,
    val row: SealBook.Row,
    val player: ContactId,
    val at: SourceRef,
) {
    val packs: List<EpisodePack> = input.episodes.map { it.pack }
    val words: RoadWords = RoadWords(input.episodes)
    val place: Fact.Passed = Fact.Passed(row.at.episode, row.at.pc)
    val openings: List<Fact.Passed> = row.opens.map { Fact.Passed(it.episode, it.pc) }

    fun episode(number: Int): LoweredEpisode = input.episodes.first { it.pack.header.episode == number }

    /** Asked, and not opened yet. */
    fun isClosed(road: Road): Boolean = place in road.facts && openings.none { it in road.facts }

    /** Where a question stands in its evening. */
    fun asks(answer: EndingTable.Settled): Int =
        episode(answer.episode).pack.ops.indexOfFirst { (it as? Op.Ask)?.interaction == answer.interaction }

    fun roads(more: List<Fact> = emptyList()): Outcome<Roads> {
        val guards = (openings + place).mapNotNull { episode(it.episode).pack.guard(it.op) }
        return Roads.of(packs, more + openings + place + guards.flatMap { it.flags }.map(Fact::Flagged), player)
    }

    fun fault(
        text: String,
        ref: SourceRef = at,
    ): Problem = invalid(ref, text, ProblemCode.BIND_CASE_INVALID)
}

/** The question itself, and the way from it to the line at which it opens. */
private class SealRules(
    private val seal: SealedQuestion,
    private val opens: SourceRef,
) {
    private val row = seal.row
    private val words = seal.words

    fun check(): List<Problem> {
        val asked = seal.episode(seal.place.episode)
        val ask = asked.pack.ops[seal.place.op] as? Op.Ask
        val def = ask?.let { asked.pack.interactions[it.interaction] } ?: return listOf(seal.fault(NO_QUESTION))
        val leaks = SealLeaks(seal, def)
        val shape = shape(def) ?: clock(asked.pack) ?: placed() ?: leaks.refusal()
        return if (shape != null) listOf(shape) else leaks.told() + roads() + leaks.read()
    }

    private fun shape(def: InteractionDef): Problem? =
        when {
            def.present !in LISTS && def.tool != CASE -> seal.fault(NO_LIST)
            def.resolve != Resolution.COMMIT -> seal.fault(COMES_BACK)
            else -> null
        }

    /** What the clock says is not his answer, so there would be nothing to put away. */
    private fun clock(pack: EpisodePack): Problem? {
        val direction = pack.direction["choice.${seal.place.op}"].orEmpty()
        return if (TIMED.none(direction::containsKey)) null else seal.fault(RUNS_OUT)
    }

    /** The envelope stands in a conversation or a scene, behind its question. */
    private fun placed(): Problem? = row.opens.firstNotNullOfOrNull(::misplaced)?.let { seal.fault(it, opens) }

    private fun misplaced(line: StoryLine): String? {
        if (line.season != row.at.season) return "It opens in another season."
        val place = Fact.Passed(line.episode, line.pc)
        return when {
            seal.episode(line.episode).pack.ops[line.pc] is Op.Grant -> AT_A_PIN
            place.isBehind(seal.place) -> null
            else -> "It opens (${words.place(place)}) before it is asked (${words.place(seal.place)})."
        }
    }

    private fun roads(): List<Problem> =
        when (val roads = seal.roads()) {
            is Outcome.Ok -> {
                val unasked = seal.openings.firstNotNullOfOrNull { unasked(it, roads.value) }
                listOfNotNull(unasked, twice(roads.value)) + unopened(roads.value)
            }

            is Outcome.Err -> {
                roads.problems.map { it.copy(severity = Severity.WARNING, ref = seal.at) }
            }
        }

    /** Whoever has opened an envelope cannot open it again. */
    private fun twice(roads: Roads): Problem? {
        val road = roads.end.filter { road -> opened(road).size >= TWICE }.minByOrNull { it.turns.size } ?: return null
        val places = opened(road).joinToString(" and ", transform = words::place)
        return seal.fault("On one road it opens twice ($places).${words.example(road)}", opens)
    }

    private fun opened(road: Road) = seal.openings.filter { it in road.facts }

    private fun unasked(
        opening: Fact.Passed,
        roads: Roads,
    ): Problem? {
        val road = roads.at(opening).filter { seal.place !in it.facts }.minByOrNull { it.turns.size } ?: return null
        val opened = "On the road ${failing(seal.place, road)} it opens (${words.place(opening)})"
        return seal.fault("$opened, but he was never asked (${words.place(seal.place)}).${words.example(road)}", opens)
    }

    private fun unopened(roads: Roads): List<Problem> {
        val road = roads.end.filter(seal::isClosed).minByOrNull { it.turns.size } ?: return emptyList()
        val where =
            seal.openings
                .map { failing(it, road) }
                .distinct()
                .joinToString(" or ")
        val fault = seal.fault("On the road $where it never opens.${words.example(road)}", opens)
        return listOf(fault.copy(severity = Severity.WARNING))
    }

    private fun failing(
        place: Fact.Passed,
        road: Road,
    ): String {
        val guard = seal.episode(place.episode).pack.guard(place.op)
        return FlagExpr(guard?.failing(road).orEmpty()).toString()
    }

    private companion object {
        const val TWICE = 2
        val LISTS = setOf(Presentation.CARD, Presentation.REPLY, Presentation.PROOF)
        const val NO_QUESTION = "Only a question can be sealed."
        const val NO_LIST = "A seal goes on a list, a proof or a case. This question wants something else of him."
        const val COMES_BACK =
            "This question comes back until he is right, or can be left open, and that tells him. " +
                "Give it resolve = \"commit\"."
        val TIMED = setOf("deadline", "onTimeout")
        const val RUNS_OUT =
            "Its time can run out, and then there is no answer in the envelope. A sealed question waits for him: " +
                "take deadline and onTimeout away."
        const val AT_A_PIN = "It opens at a pin, and nobody can read there. Take the line before or behind it."
    }
}

internal const val CASE: String = "case"

/** Later in the order in which the season is told. */
internal fun Fact.Passed.isBehind(other: Fact.Passed): Boolean =
    episode > other.episode || (episode == other.episode && op > other.op)
