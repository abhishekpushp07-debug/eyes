package studio.script.compiler.check

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.bind.invalid
import studio.script.compiler.lower.LedgerLowering
import studio.script.compiler.lower.Written
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileOrigin
import studio.script.model.story.Held
import studio.script.model.story.Label
import studio.script.model.story.LeakRow
import studio.script.model.story.LedgerBook
import studio.script.model.story.LedgerTable
import studio.script.model.story.Paper

/** A register of this season, read. It lies in [episode]. */
internal class ReadPaper(
    val paper: Paper,
    val log: FileContent.Log,
    val episode: Int,
    val lines: List<PaperLine>,
    /** Where it stands in the file, `paper[2]`. */
    val path: String,
)

/** One row of the truth, and where it was written down. Two people can watch one place, but not hold one [thing]. */
internal class Holding(
    val held: Held,
    val thing: Boolean,
    val ref: SourceRef,
)

/** The truth behind the papers of a season. It is for the checks and never travels. */
internal class LedgerRows(
    val papers: List<ReadPaper>,
    val hands: List<Holding>,
) {
    val held: List<Held> get() = hands.map { it.held }
}

/** Reads the papers a ledger names, and finds every fault of the file. */
internal class LedgerReading(
    private val input: SeasonInput,
    private val book: Written<LedgerBook>,
) {
    private val files =
        input.source
            .fileDeclarations()
            .getOrNull()
            ?.byId
            .orEmpty()
    private val logs =
        input.tree.episodes
            .flatMap { episode ->
                episode.bindings.overrides.documents
                    .map { it to episode.number }
            }.filter { (document) -> document.kind == LOG }
            .associateBy { (document) -> document.id }
    private val problems = mutableListOf<Problem>()

    fun read(): Outcome<LedgerRows> {
        val value = book.value
        val known = value.fact.map { it.id }.toSet()
        for ((name, rows) in listOf("told" to value.told, "acts" to value.acts)) {
            rows.forEachIndexed { index, row ->
                if (row.fact !in known) fault("$name[$index].fact", "There is no [[fact]] '${row.fact}'")
            }
        }
        value.leak.forEachIndexed { index, row ->
            if (row.fact !in known) fault("leak[$index].fact", "There is no [[fact]] '${row.fact}'")
        }
        val papers = value.paper.mapIndexedNotNull { index, row -> paper("paper[$index]", row) }
        val holds =
            value.held.mapIndexed { index, row ->
                val path = "held[$index]"
                one(path, "thing" to row.thing, "place" to row.place)
                if (row.until?.let { it <= row.from } == true) fault("$path.until", "It ends before it begins")
                val held = Held(row.thing ?: row.place.orEmpty(), row.by, row.from, row.until, row.given)
                Holding(held, row.thing != null, book.at(path))
            }
        val hands =
            papers.flatMap { read ->
                read.lines.mapNotNull { it.held }.map { Holding(it, read.paper.thing != null, book.at(read.path)) }
            }
        val rows = LedgerRows(papers, hands + holds)
        return if (problems.isEmpty()) Outcome.Ok(rows) else Outcome.Err(problems.toList())
    }

    /** Null for a paper of another season, and for one that cannot be read. */
    private fun paper(
        path: String,
        row: Paper,
    ): ReadPaper? {
        val before = problems.size
        one(path, "thing" to row.thing, "place" to row.place)
        one(path, "by" to row.by, "who" to row.who)
        one(path, "covers" to row.covers, "until" to row.until)
        if (row.covers?.let { it < FIRST } == true) fault("$path.covers", "A line counts for a minute or more")
        val file = files[row.file]
        if (file?.link?.key != LOG) fault("$path.file", "'${row.file}' is no register in files.toml")
        val (document, episode) = logs[file?.link?.value].takeIf { problems.size == before } ?: return null
        val table = FileContent.Log.Table.read(document.block.data) ?: return null
        val lines =
            PaperLines(row, input.source.cast) { fault(path, "$it of '${row.file}'") }
                .read(checkNotNull(file).details.date, table)
        val log = FileContent.Log(document.id, FileOrigin(input.tree.season.id, episode))
        return ReadPaper(row, log, episode, lines, path)
    }

    /** Both say two things, neither says nothing. */
    private fun one(
        path: String,
        first: Pair<String, Any?>,
        second: Pair<String, Any?>,
    ) {
        if ((first.second == null) != (second.second == null)) return
        val at = if (second.second == null) path else "$path.${second.first}"
        fault(at, "Write either '${first.first}' or '${second.first}'")
    }

    private fun fault(
        path: String,
        message: String,
    ) {
        problems.add(invalid(book.at(path), message, ProblemCode.BIND_FACT_INVALID))
    }

    private companion object {
        const val FIRST = 1
        const val LOG = "log"
    }
}

/** Finds the faults of the ledger, and puts into every episode what a pack may know of it. */
internal object LedgerBooks : SeasonCheck, TableMaker {
    override fun check(input: SeasonInput): List<Problem> = EarlierPapers.check(input) + faults(input)

    private fun faults(input: SeasonInput): List<Problem> {
        val book = input.books.of(LedgerBook.TABLE) ?: return emptyList()
        val read = LedgerReading(input, book).read()
        val rows = read.getOrNull() ?: return read.problemsOrEmpty()
        val lines = LedgerLines(input, book)
        return lines.problems.ifEmpty {
            KnowledgeCheck(lines).check() + CustodyCheck(input, rows, lines).check() + FairLeak(book, lines).check()
        }
    }

    override fun make(
        input: SeasonInput,
        into: MadeTables,
    ) {
        val book = input.books.of(LedgerBook.TABLE) ?: return
        val rows = LedgerReading(input, book).read().getOrNull() ?: return
        val told = LedgerLowering(LedgerLines(input, book)).rows()
        for (episode in input.episodes.map { it.pack.header.episode }) {
            val labels =
                rows.papers.filter { it.episode <= episode }.mapNotNull { row ->
                    row.paper.pin?.let { Label(it, row.paper.file) }
                }
            val leaks = book.value.leak.filter { it.at.season == input.tree.season.id && it.at.episode == episode }
            val asked = leaks.map { leak -> LeakRow(leak.at.pc, leak.fact, leak.came.map { it.pc }) }
            val table = LedgerTable(told[episode].orEmpty(), labels.distinct(), asked)
            if (table != LedgerTable()) into.put(episode, LedgerTable.TABLE, table)
        }
        EarlierPapers.keep(input, rows.papers, into)
    }
}
