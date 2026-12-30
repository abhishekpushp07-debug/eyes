package studio.apps.ledger.book

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.PersistentList
import kotlinx.coroutines.launch
import studio.apps.ledger.page.PageInk
import studio.apps.ledger.page.readPage
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.phone.cards.CardCollection
import studio.ui.phone.cards.CardShelf
import studio.ui.phone.shell.PageBackHandler

@Composable
internal fun notebookHome(
    collection: CardCollection,
    ink: PageInk,
    archive: NotebookArchive,
) {
    val lex = Studio.lexicon
    val colors = Studio.colors
    var showCards by rememberSaveable(archive.playback) { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(colors.surface0)) {
        if (collection.available) {
            Row(Modifier.fillMaxWidth().selectableGroup()) {
                val tabs = listOf(lex.text(LexKeys.NOTEBOOK_PAGES), lex.text(LexKeys.NOTEBOOK_CARDS))
                tabs.forEachIndexed { index, label ->
                    val cards = index == CARDS
                    val selected = showCards == cards
                    BasicText(
                        label,
                        Modifier
                            .weight(UNIT)
                            .heightIn(min = TOUCH.dp)
                            .background(if (selected) colors.surface2 else colors.surface0)
                            .selectable(selected, role = Role.Tab) { showCards = cards }
                            .padding(PAD.dp),
                        Studio.type.label.copy(color = colors.onSurfaceHigh),
                    )
                }
            }
        }
        if (collection.available && showCards) {
            CardShelf(collection, Modifier.fillMaxSize().padding(PAD.dp))
        } else {
            earlierPages(archive, ink)
        }
    }
}

@Composable
private fun earlierPages(
    archive: NotebookArchive,
    ink: PageInk,
) {
    val latest = archive.entries.firstOrNull()?.id
    val initial = latest.takeIf { archive.synced != null || archive.reply != null }
    var reading by remember(initial) { mutableStateOf(initial) }
    val input = remember(archive.playback) { TextFieldState() }
    val open = archive.entries.firstOrNull { it.id == reading }
    when {
        open != null -> {
            val note = archive.synced.takeIf { open.id == latest }
            PageBackHandler { reading = null }
            pageControls(open) { reading = null }
            readPage(open.layout, open.words, ink, note, archive.reply.takeIf { open.id == latest })
        }

        archive.entries.isEmpty() -> {
            val body = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
            BasicText(Studio.lexicon.text(LexKeys.NOTEBOOK_EMPTY), Modifier.padding(PAD.dp), body)
        }

        else -> {
            val query = input.text.toString()
            val items = remember(archive, query) { mutableStateOf(archive.entries.takeIf { query.isBlank() }) }
            LaunchedEffect(archive, query) {
                if (query.isNotBlank()) items.value = archive.find(query)
            }
            pageFilter(input)
            items.value?.let { entries -> paperStack(entries, ink) { reading = it } }
        }
    }
}

@Composable
private fun pageFilter(input: TextFieldState) {
    val label = Studio.lexicon.text(LexKeys.SEARCH_LABEL)
    val body = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
    BasicTextField(
        state = input,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = TOUCH.dp)
                .background(Studio.colors.surface2)
                .semantics { contentDescription = label }
                .padding(PAD.dp),
        textStyle = body,
        lineLimits = TextFieldLineLimits.SingleLine,
        cursorBrush = SolidColor(Studio.colors.accent),
        decorator = { field ->
            Box {
                if (input.text.isEmpty()) BasicText(label, style = body.copy(color = Studio.colors.onSurfaceMedium))
                field()
            }
        },
    )
}

@Composable
private fun pageControls(
    entry: ArchiveEntry,
    back: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val lex = Studio.lexicon
    val body = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
    var full by remember(entry) { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth()) {
        val action = Modifier.weight(UNIT).heightIn(min = TOUCH.dp)
        BasicText(
            lex.text(LexKeys.CHAT_BACK),
            action.clickable(role = Role.Button, onClick = back).padding(PAD.dp),
            body,
        )
        val label = if (entry.saved) LexKeys.EVIDENCE_REMOVE else LexKeys.EVIDENCE_SAVE
        BasicText(
            lex.text(label),
            action
                .clickable(role = Role.Button) {
                    scope.launch { full = !entry.toggle() && !entry.saved }
                }.padding(PAD.dp),
            body,
        )
    }
    if (full) BasicText(lex.text(LexKeys.EVIDENCE_LIMIT), Modifier.padding(PAD.dp), body)
}

@Composable
private fun paperStack(
    entries: PersistentList<ArchiveEntry>,
    ink: PageInk,
    open: (String) -> Unit,
) {
    if (entries.isEmpty()) {
        val body = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
        BasicText(Studio.lexicon.text(LexKeys.SEARCH_EMPTY), Modifier.padding(PAD.dp), body)
        return
    }
    val history =
        remember(entries) {
            Notebook(
                entries.asReversed().map { item ->
                    NotebookPage(item.id, item.layout.date, item.layout.runs, item.words)
                },
            )
        }
    renderNotebook(history, ink, { open(it.id) }, Modifier.fillMaxSize().padding(PAD.dp))
}

private const val CARDS = 1
private const val UNIT = 1f
private const val TOUCH = 48
private const val PAD = 12

/** A history visit leaves the editor's state with its owning playback and never signs the page. */
@Composable
internal fun pageMenu(
    showArchive: @Composable () -> Unit,
    edit: @Composable () -> Unit,
) {
    var browsing by remember { mutableStateOf(false) }
    val label = if (browsing) LexKeys.CHAT_BACK else LexKeys.NOTEBOOK_PAGES
    val colors = Studio.colors
    if (browsing) PageBackHandler { browsing = false }
    Column(Modifier.fillMaxSize().background(colors.surface0)) {
        BasicText(
            Studio.lexicon.text(label),
            Modifier
                .fillMaxWidth()
                .heightIn(min = TOUCH.dp)
                .clickable(role = Role.Button) { browsing = !browsing }
                .padding(PAD.dp),
            Studio.type.label.copy(color = colors.onSurfaceHigh),
        )
        if (browsing) showArchive() else edit()
    }
}
