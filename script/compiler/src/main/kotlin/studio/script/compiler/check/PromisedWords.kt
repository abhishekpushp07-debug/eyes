package studio.script.compiler.check

import studio.kernel.FlagExpr
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.bind.Placed
import studio.script.compiler.bind.includesQuote
import studio.script.compiler.bind.invalid
import studio.script.compiler.bind.placed
import studio.script.compiler.lower.player
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.words
import studio.script.model.story.EndingTable.Settled
import studio.script.model.story.Mark
import studio.script.model.story.ThreadBook

/** What he is shown of a promise has to be what he has read when it is made, on whatever road he makes it. */
internal fun threadProblems(input: SeasonInput): List<Problem> {
    val book = input.books.of(ThreadBook.TABLE) ?: return emptyList()
    return book.value.thread.mapIndexedNotNull { index, row ->
        val made = input.placed(row.made)?.takeIf { row.words != null } ?: return@mapIndexedNotNull null
        PromisedWords(input, made, book.at("thread[$index].words")).check(row.words.orEmpty())
    }
}

private class PromisedWords(
    private val input: SeasonInput,
    private val made: Placed,
    private val ref: SourceRef,
) {
    private val packs = input.episodes.map { it.pack }
    private val evening = packs.first { it.header.episode == made.episode }

    fun check(words: String): Problem? {
        val spoken = if (words.isBlank()) emptyList() else evening.says(words)
        if (spoken.isEmpty()) return fault(NOBODY.format(made.episode))
        val read =
            when (val mark = made.mark) {
                is Mark.Reached -> before(Fact.Passed(mark.episode, mark.op), spoken)
                is Mark.Holds -> with(mark.flags, spoken)
            }
        return when (read) {
            is Outcome.Ok -> read.value?.let { fault("$UNREAD${RoadWords(input.episodes).example(it)}") }
            is Outcome.Err -> read.problems.first().copy(severity = Severity.WARNING, ref = ref)
        }
    }

    /** A road on which he comes to the line that makes the promise and has read none of [spoken]. */
    private fun before(
        line: Fact.Passed,
        spoken: List<Fact>,
    ): Outcome<Road?> {
        if (line in spoken) return Outcome.Ok(null)
        return roads(spoken + line).map { roads -> roads.at(line).without(spoken) }
    }

    /** The same for a promise that hangs on his answers. What is said behind the last of them comes too late. */
    private fun with(
        flags: FlagExpr,
        spoken: List<Fact>,
    ): Outcome<Road?> {
        val last = packs.takeWhile { it !== evening } + evening
        val answer = last.flatMap { it.asking(flags) }.lastOrNull()
        val early = spoken.filter { answer == null || !it.place().isBehind(answer) }
        return roads(early + flags.flags.map(Fact::Flagged)).map { roads ->
            roads.end.filter { flags.holds(it.flags()) }.without(early)
        }
    }

    private fun roads(facts: List<Fact>) = Roads.of(packs, facts, input.source.player)

    private fun List<Road>.without(spoken: List<Fact>): Road? =
        filter { road -> spoken.none { it in road.facts } }.minByOrNull { it.turns.size }

    private fun Fact.place(): Fact.Passed =
        if (this is Fact.Chose) Fact.Passed(made.episode, evening.asks(answer.interaction)) else this as Fact.Passed

    private fun fault(text: String) = invalid(ref, text, ProblemCode.BIND_CLAIM_NOT_IN_SCRIPT)

    private companion object {
        const val NOBODY =
            "Nobody says this in episode %s, where the promise is made. Quote the script word for word."
        const val UNREAD =
            "On one road he has not read this when the promise is made. " +
                "Quote a line that he always comes by, or the answer that makes it."
    }
}

/** Every line that says [words], and every answer of his that says them or brings them. */
private fun EpisodePack.says(words: String): List<Fact> {
    val lines = ops.indices.filter { ops[it].says(words) }.map { Fact.Passed(header.episode, it) }
    val answers =
        interactions.flatMapIndexed { index, ask ->
            val said = ask.options.indices.filter { ask.options[it].says(words) }
            said.map { Fact.Chose(Settled(header.episode, index, it)) }
        }
    return lines + answers
}

private fun OptionDef.says(words: String) = label.includesQuote(words) || outcome.any { it.says(words) }

private fun Op.says(words: String) = this is Op.Say && body.words().includesQuote(words)

private fun EpisodePack.asks(interaction: Int): Int = ops.indexOfFirst { (it as? Op.Ask)?.interaction == interaction }

/** The questions of this evening that can set or withhold one of these flags. */
private fun EpisodePack.asking(flags: FlagExpr): List<Fact.Passed> =
    interactions.indices
        .filter { index -> interactions[index].options.any { option -> option.flags.any { it in flags.flags } } }
        .map { Fact.Passed(header.episode, asks(it)) }
        .sortedBy { it.op }
