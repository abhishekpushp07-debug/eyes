package studio.apps.files.archive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import studio.apps.files.readerColumn
import studio.kernel.ContactId
import studio.kernel.StoryDate
import studio.script.model.LexKeys
import studio.script.model.words.P58Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.shell.PageBackHandler

/** What is known of a conversation before its pages are ready. */
internal class ArchiveCover(
    val name: String,
    val date: StoryDate,
)

internal class ArchiveActions(
    val save: (Long) -> Unit,
    val answer: ((Long) -> Unit)?,
    val matchedLine: Int? = null,
)

private class ArchiveSelection(
    val seq: Long,
)

@Composable
internal fun archiveScreen(
    cover: ArchiveCover,
    reading: ArchiveReading?,
    player: ContactId,
    actions: ArchiveActions,
    initialSelection: Long? = null,
) {
    var searching by remember(reading) { mutableStateOf(false) }
    readerColumn(Modifier.fillMaxSize().background(Studio.colors.paper)) {
        val toggle = {
            reading?.search?.clear()
            searching = !searching
        }
        // Back leaves the search first, then the book.
        if (searching) PageBackHandler(toggle)
        val empty = reading?.book?.rows?.isEmpty()
        archiveHeader(cover, searching.takeIf { empty == false }, toggle)
        when {
            reading == null -> Unit
            empty == true -> nothingToRead()
            else -> openBook(OpenBook(reading, player, searching), actions, initialSelection)
        }
    }
}

private class OpenBook(
    val reading: ArchiveReading,
    val player: ContactId,
    val searching: Boolean,
)

@Composable
private fun ColumnScope.openBook(
    open: OpenBook,
    actions: ArchiveActions,
    initialSelection: Long?,
) {
    val reading = open.reading
    val list =
        remember(reading) {
            val row = actions.matchedLine?.let(reading.book::row)
            LazyListState(
                row ?: reading.book.row(reading.place),
                reading.place?.offset?.takeIf { row == null } ?: FIRST,
            )
        }
    keepPlace(reading, list)
    // Both at once would leave a page of a few lines above the keyboard.
    if (open.searching) bookSearchBar(reading, list) else monthStrip(reading.book, list)
    var selection by remember(reading) { mutableStateOf(initialSelection?.let(::ArchiveSelection)) }
    pages(open, list, actions.matchedLine, { selection?.seq }) { seq -> selection = ArchiveSelection(seq) }
    selection?.let { displayed ->
        val entry = remember(reading, displayed) { reading.book.entry(displayed.seq) }
        if (entry != null) archiveSelection(entry, actions) { selection === displayed }
    }
}

/** The name and the date stand from the first frame on. The search waits for the pages. */
@Composable
private fun archiveHeader(
    cover: ArchiveCover,
    searching: Boolean?,
    toggle: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().background(Studio.colors.surface1).padding(Studio.dimens.space16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(FILL)) {
            Text(cover.name, style = Studio.type.title)
            val words = Studio.lexicon
            Text(
                words.text(
                    LexKeys.FILES_META,
                    "kind" to words.text(LexKeys.FILES_ARCHIVE),
                    "date" to cover.date.format(),
                ),
                style = Studio.type.meta,
                color = Studio.colors.onSurfaceMedium,
            )
        }
        if (searching != null) {
            Pressable(
                toggle,
                Modifier.semantics { selected = searching },
                description = Studio.lexicon.text(LexKeys.CHAT_SEARCH_THREAD),
            ) { Icon(if (searching) Icons.Close else Icons.Search, null) }
        }
    }
}

@Composable
private fun nothingToRead() {
    Text(
        Studio.lexicon.text(P58Words.ARCHIVE_NONE),
        Modifier.padding(Studio.dimens.space16),
        Studio.type.body,
        Studio.colors.onPaper,
    )
}

/** Remember every line the page moves to, by a finger or by a jump, so that a closed book opens where it was left. */
@Composable
private fun keepPlace(
    reading: ArchiveReading,
    list: LazyListState,
) {
    LaunchedEffect(reading, list) {
        snapshotFlow { list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset }.collect { (row, offset) ->
            reading.place = reading.book.place(row, offset)
        }
    }
}

@Composable
private fun ColumnScope.pages(
    open: OpenBook,
    list: LazyListState,
    matched: Int?,
    selection: () -> Long?,
    select: (Long) -> Unit,
) {
    val rows = open.reading.book.rows
    val search = open.reading.search.takeIf { open.searching }
    LazyColumn(
        Modifier.weight(FILL).padding(horizontal = Studio.dimens.space12),
        state = list,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Studio.dimens.space8),
    ) {
        items(rows.size, key = { rows[it].key }, contentType = { rows[it] is BookRow.Day }) { index ->
            when (val row = rows[index]) {
                is BookRow.Day -> {
                    Text(
                        row.date.format(),
                        Modifier.padding(Studio.dimens.space8),
                        Studio.type.meta,
                        Studio.colors.onPaper,
                    )
                }

                is BookRow.Message -> {
                    val chosen = selection()
                    val found = search == null && chosen == null && row.line == matched
                    val style = RowStyle(row.entry.sender == open.player, chosen == row.key, found)
                    archiveRow(row.entry, marked(row, search), style) { select(row.key) }
                }
            }
        }
    }
}

private const val FIRST = 0
private const val FILL = 1f
