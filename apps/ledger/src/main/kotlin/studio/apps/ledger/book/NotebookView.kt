package studio.apps.ledger.book

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import studio.apps.ledger.page.PageInk

@Composable
internal fun renderNotebook(
    notebook: Notebook<String>,
    ink: PageInk,
    open: (NotebookPage<String>) -> Unit,
    modifier: Modifier = Modifier,
    today: (@Composable () -> Unit)? = null,
) {
    LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(EDGE.dp)) {
        if (today != null) item(key = "today", contentType = "editor") { today() }
        items(notebook.pages, key = { "page:${it.id}" }, contentType = { "signed" }) { page ->
            BasicText(
                text = page.date,
                style = ink.prose,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(ink.paper)
                        .border(EDGE_LINE.dp, ink.rule)
                        .heightIn(min = TOUCH.dp)
                        .clickable(role = Role.Button) { open(page) }
                        .padding(INSET.dp),
            )
        }
    }
}

private const val EDGE = 3
private const val TOUCH = 48
private const val INSET = 14

private const val EDGE_LINE = 1
