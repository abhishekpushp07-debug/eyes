package studio.apps.files.play

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import kotlinx.coroutines.withContext
import studio.engine.find.Finds
import studio.script.model.words.P70Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.heading
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons

/**
 * What the list shows of his papers for these words, and on which line of each they stand. It is not [ready] while anything is
 * still being read or looked for.
 */
internal class FoundPapers(
    val rows: List<PaperRow>,
    private val ready: Boolean = true,
    private val places: Map<String, Int> = emptyMap(),
    private val open: (key: String, line: Int?) -> Unit = { _, _ -> },
) {
    val empty: Boolean get() = ready && rows.isEmpty()

    fun open(paper: PaperRow) = open(paper.key, places[paper.key]?.takeIf { it > TITLE })
}

/** The last rows stay until the new ones are found, as those of the files do. */
@Composable
internal fun foundPapers(query: String): FoundPapers {
    val laid = LocalLaidPapers.current ?: return FoundPapers(emptyList())
    val rows = laid.shelf.rows
    var found by remember { mutableStateOf<Pair<String, Map<String, Int>>?>(null) }
    LaunchedEffect(rows, query) {
        found =
            if (query.isBlank()) {
                null
            } else {
                query to withContext(laid.background) { rows.placesOf(query) }
            }
    }
    val shown = found
    val whole = laid.shelf.whole
    if (query.isBlank() || shown == null) return FoundPapers(rows, whole && query.isBlank(), open = laid.open)
    val (words, places) = shown
    return FoundPapers(rows.filter { it.key in places }, whole && words == query, places, laid.open)
}

/** The first line of each paper with these words, from one on, or [TITLE]. */
private fun List<PaperRow>.placesOf(query: String): Map<String, Int> =
    buildMap {
        for (row in this@placesOf) {
            val found = Finds.paper(listOf(row.title) + row.lines, flows = false).find(query) ?: continue
            found.places.firstOrNull()?.let { put(row.key, it.line.dec()) }
        }
    }

/** Below everything that lies on the phone: a paper of an earlier evening that comes late moves nothing under his finger. */
internal fun LazyListScope.paperRows(papers: FoundPapers) {
    if (papers.rows.isEmpty()) return
    item(key = HEADING, contentType = HEADING) {
        Text(
            Studio.lexicon.text(P70Words.WRITTEN),
            Modifier.padding(vertical = Studio.dimens.space12).heading(),
            style = Studio.type.label,
            color = Studio.colors.accent,
        )
    }
    items(papers.rows, key = { "$HEADING:${it.key}" }, contentType = { "entry" }) { paperRow(it) { papers.open(it) } }
}

@Composable
private fun paperRow(
    paper: PaperRow,
    open: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = open)
            .padding(vertical = Studio.dimens.space12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space12),
    ) {
        Icon(Icons.File, null, Modifier.size(Studio.dimens.space24), Studio.colors.onSurfaceMedium)
        Column {
            Text(paper.title)
            Text(paper.note, style = Studio.type.meta, color = Studio.colors.onSurfaceMedium)
        }
    }
}

private const val HEADING = "written"
private const val TITLE = 0
