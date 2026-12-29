package studio.script.compiler.lower

import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.script.compiler.bind.FileDeclarations
import studio.script.compiler.bind.LedgerBook
import studio.script.compiler.bind.invalid
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.Cast
import studio.script.model.ir.FileContent

/** Finds the page behind a `[[paper]]` and reads it. Page and ledger are the same lines, so they cannot drift apart. */
internal class Papers(
    private val cast: Cast,
    private val directory: FileDeclarations?,
    season: SeasonTree,
) {
    private val logs =
        season.episodes
            .flatMap { it.bindings.overrides.documents }
            .filter { it.kind == LOG }
            .associateBy { it.id }

    fun read(paper: LedgerBook.Paper): Outcome<List<PaperLine>> {
        val file = directory?.byId?.get(paper.file) ?: return fault(paper, "There is no file '${paper.file}'")
        val log = logs[file.link.value]?.takeIf { file.link.key == LOG }
        val table = log?.let { FileContent.Log.Table.read(it.block.data) }
        if (table == null) return fault(paper, "'${paper.file}' is no [[log]] of this season")
        return PaperRows(paper, cast).read(file.details.date, table)
    }

    private fun fault(
        paper: LedgerBook.Paper,
        message: String,
    ): Outcome<Nothing> = Outcome.Err(listOf(invalid(paper.ref, message, ProblemCode.BIND_FACT_INVALID)))

    private companion object {
        const val LOG = "log"
    }
}
