package studio.apps.ledger.page

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.NotebookPage
import studio.engine.world.EpisodeKey

/** The engine projects a null for every blank. No answer strings are needed by the layout. */
@Immutable
internal class LedgerPage(
    val episode: EpisodeKey,
    val number: Int,
    val date: String,
    runs: List<PageRun>,
    bank: List<String>,
) {
    val runs = runs.toPersistentList()
    val bank = bank.toPersistentList()
    val blanks = runs.count { it is PageRun.Blank }
}

internal fun NotebookPage.display(): LedgerPage {
    val runs =
        buildList {
            var next = FIRST
            lines.forEachIndexed { index, line ->
                if (index != FIRST) add(PageRun.LineBreak)
                for (part in line) {
                    if (part == null) {
                        add(PageRun.Blank(next++))
                    } else {
                        addAll(part.pageText())
                    }
                }
            }
        }
    return LedgerPage(episode, number, date.format(), runs, bank)
}

private const val FIRST = 0
private val RUN = Regex("""\S+\s*|\s+""")

internal fun String.pageText(): List<PageRun.Text> = RUN.findAll(this).map { PageRun.Text(it.value) }.toList()
