package studio.apps.ledger.page

import androidx.compose.runtime.Composable
import studio.engine.query.NotebookPage
import studio.ui.kit.Studio

/** A signed page has no editor, word bank or question actions when read from evidence. */
public fun signedPageSource(): @Composable (NotebookPage) -> Unit =
    source@{ page ->
        val words = page.written ?: return@source
        readPage(page.display(), words, notebookInk(Studio.colors, Studio.type), null, null)
    }
