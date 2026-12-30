package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.FactId
import studio.kernel.Fold
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.bind.invalid
import studio.script.compiler.lower.Written
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Presentation
import studio.script.model.story.Fact
import studio.script.model.story.LedgerBook
import studio.script.model.story.StoryLine
import studio.script.model.story.Witness

/** Words that carry a fact. */
internal class Telling(
    val fact: FactId,
    val speech: Speech,
)

/** Somebody does or says what he can only do when he knows it. */
internal class Deed(
    val fact: FactId,
    val who: Set<ContactId>,
    val at: Moment,
    val ref: SourceRef,
)

/** Where the script tells the facts of the ledger, and where somebody acts on one. Lines of another season stay out. */
internal class LedgerLines(
    private val input: SeasonInput,
    private val book: Written<LedgerBook>,
) {
    val readable: Readable = WatchBooks.readable(input)
    val problems = mutableListOf<Problem>()
    val talk: Talk = readable.talk

    val told: List<Telling> =
        rows("told", book.value.told, Fact::told).flatMap { (path, row) ->
            val at = moment(path, row) ?: return@flatMap emptyList()
            val words = if (row.who.isEmpty()) words(at) else listOf(spoken(row, at))
            if (words.none { it.thread != null || it.near != null }) {
                fault(path, "Nobody hears this line. Write a [[told]] that says 'who'")
            }
            words.map { Telling(row.fact, it) }
        }

    val acts: List<Deed> =
        rows("acts", book.value.acts, Fact::acts).mapNotNull { (path, row) ->
            val at = moment(path, row) ?: return@mapNotNull null
            val who = row.who.ifEmpty { words(at).mapNotNull { it.from } }.toSet()
            if (who.isEmpty()) fault(path, "Nobody speaks in this line. Write an [[acts]] that says 'who'")
            Deed(row.fact, who, at, ref(row.at))
        }

    /** In which worlds has the player seen one of these lines when the question is asked? */
    fun seen(
        shown: List<StoryLine>,
        by: Moment,
    ): Reach {
        val player = setOfNotNull(talk.player)
        val lines = shown.filter(::isHere)
        val words = lines.map { Speech(ref(it), Moment(op(it)), null, null, player, emptyList()) }
        return player.map { readable.reaches(words, it, by) }.firstOrNull() ?: Reach.Yes
    }

    fun at(path: String): SourceRef = book.at(path)

    fun isHere(line: StoryLine): Boolean = line.season == input.tree.season.id

    /** A line that stands with its fact and a row that stands for itself are the same thing. */
    private fun rows(
        name: String,
        written: List<Witness>,
        lines: (Fact) -> List<StoryLine>,
    ): List<Pair<String, Witness>> {
        val short =
            book.value.fact.flatMapIndexed { index, fact ->
                lines(fact).mapIndexed { line, at -> "fact[$index].$name[$line]" to Witness(fact.id, at) }
            }
        val all = short + written.mapIndexed { index, row -> "$name[$index]" to row }
        return all.filter { (_, row) -> isHere(row.at) }
    }

    /** Null when the row does not say which answer it means. */
    private fun moment(
        path: String,
        row: Witness,
    ): Moment? {
        val op = op(row.at)
        val question = talk.step(op).question
        val words = row.option
        if (question == null || words == null) {
            if (question != null) fault(path, "This is a question. Write a row of its own that says which 'option'")
            if (words != null) fault("$path.option", "There is no question at this line")
            return Moment(op).takeIf { question == null && words == null }
        }
        val option = question.starting(words).singleOrNull()
        if (option == null) fault("$path.option", "No single answer begins with these words")
        return option?.let { Moment(op, it) }
    }

    private fun InteractionDef.starting(words: String): List<Int> {
        val key = Fold.normalize(words)
        return options.indices.filter { index ->
            listOfNotNull(options[index].say, options[index].label).any { Fold.normalize(it).startsWith(key) }
        }
    }

    /** What the player says with an answer counts, not what comes back. A thing that he shows says it without words. */
    fun words(at: Moment): List<Speech> {
        val all = talk.speeches.filter { it.at?.op == at.op && it.at.option == at.option }
        if (at.option == null) return all
        val shown = if (talk.step(at.op).question?.present == Presentation.PROOF) talk.settled(at) else emptyList()
        return all.filter { it.from == talk.player }.ifEmpty { shown }.ifEmpty { all }
    }

    private fun spoken(
        row: Witness,
        at: Moment,
    ) = Speech(ref(row.at), at, null, null, row.who.toSet(), emptyList())

    fun op(line: StoryLine): Int =
        talk.chapters
            .first { it.number == line.episode }
            .ops.first + line.pc

    private fun ref(line: StoryLine): SourceRef =
        input.episodes
            .first { it.pack.header.episode == line.episode }
            .sources.refs[line.pc]

    private fun fault(
        path: String,
        message: String,
    ) {
        problems.add(invalid(book.at(path), message, ProblemCode.BIND_FACT_INVALID))
    }
}
