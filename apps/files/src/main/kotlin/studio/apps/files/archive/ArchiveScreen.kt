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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.launch
import studio.apps.files.readerColumn
import studio.kernel.ContactId
import studio.kernel.StoryDate
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.kit.tokens.minimumTouchTarget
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
        archiveHeader(cover, searching.takeIf { reading != null }, toggle)
        if (reading != null) {
            val list =
                remember(reading) {
                    val row = actions.matchedLine?.let(reading.book::row)
                    LazyListState(
                        row ?: reading.book.row(reading.place),
                        reading.place?.offset?.takeIf { row == null } ?: FIRST,
                    )
                }
            keepPlace(reading, list)
            if (searching) bookSearchBar(reading, list)
            if (reading.book.months.size > ONE) monthStrip(reading.book, list)
            var selection by remember(reading) { mutableStateOf(initialSelection?.let(::ArchiveSelection)) }
            val marks = if (searching) reading.search else null
            pages(ArchivePages(reading, list, player, marks, actions.matchedLine), { selection?.seq }) { seq ->
                selection = ArchiveSelection(seq)
            }
            selection?.let { displayed ->
                val entry = remember(reading, displayed) { reading.book.entry(displayed.seq) }
                if (entry != null) archiveSelection(entry, actions) { selection === displayed }
            }
        }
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

/** Remember the page after every movement, so that a closed book opens where it was left. */
@Composable
private fun keepPlace(
    reading: ArchiveReading,
    list: LazyListState,
) {
    LaunchedEffect(reading, list) {
        snapshotFlow { list.isScrollInProgress }.filterNot { it }.collect {
            reading.place = reading.book.place(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
        }
    }
}

@Composable
private fun monthStrip(
    book: ArchiveBook,
    list: LazyListState,
) {
    val current by remember(book, list) { derivedStateOf { book.month(list.firstVisibleItemIndex) } }
    val strip = rememberLazyListState(current)
    val scope = rememberCoroutineScope()
    LaunchedEffect(strip, current) { strip.scrollToItem(current) }
    LazyRow(Modifier.fillMaxWidth().background(Studio.colors.surface1).selectableGroup(), strip) {
        items(book.months.size, key = { book.months[it].row }, contentType = { "month" }) { index ->
            val month = book.months[index]
            val chosen = index == current
            Text(
                month.label,
                Modifier
                    .background(if (chosen) Studio.colors.surface3 else Studio.colors.surface1, Studio.shapes.pill)
                    .minimumTouchTarget()
                    .selectable(chosen, role = Role.Tab) { scope.launch { list.scrollToItem(month.row) } }
                    .padding(Studio.dimens.space12),
                Studio.type.label,
                if (chosen) Studio.colors.accent else Studio.colors.onSurfaceMedium,
            )
        }
    }
}

private class ArchivePages(
    val reading: ArchiveReading,
    val list: LazyListState,
    val player: ContactId,
    val search: BookSearch?,
    val matched: Int?,
)

@Composable
private fun ColumnScope.pages(
    pages: ArchivePages,
    selection: () -> Long?,
    select: (Long) -> Unit,
) {
    val rows = pages.reading.book.rows
    LazyColumn(
        Modifier.weight(FILL).padding(horizontal = Studio.dimens.space12),
        state = pages.list,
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
                    val found = pages.search == null && chosen == null && row.line == pages.matched
                    val style = RowStyle(row.entry.sender == pages.player, chosen == row.key, found)
                    archiveRow(row.entry, marked(row, pages.search), style) { select(row.key) }
                }
            }
        }
    }
}

private const val FIRST = 0
private const val ONE = 1
private const val FILL = 1f
