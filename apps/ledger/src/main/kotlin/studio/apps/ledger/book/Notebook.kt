package studio.apps.ledger.book

import studio.apps.ledger.page.PageRun
import java.util.Collections

/** Only revealed lines and the player's own words enter history, indexing and pins. */
internal class NotebookPage<Id>(
    val id: Id,
    val date: String,
    runs: List<PageRun>,
    words: List<String>,
) {
    val text: String =
        buildString {
            for (run in runs) {
                when (run) {
                    is PageRun.Text -> append(run.value)
                    is PageRun.Blank -> append(words.getOrNull(run.position).orEmpty())
                    PageRun.LineBreak -> append('\n')
                }
            }
        }
}

/** Feed chronological history, including null entries for episodes without a page. */
internal class Notebook<Id>(
    history: List<NotebookPage<Id>?>,
) {
    val pages: List<NotebookPage<Id>> =
        Collections.unmodifiableList(history.asReversed().filterNotNull().distinctBy { it.id })

    fun pin(
        id: Id,
        save: (NotebookPage<Id>) -> Unit,
    ) {
        pages.firstOrNull { it.id == id }?.let(save)
    }
}
