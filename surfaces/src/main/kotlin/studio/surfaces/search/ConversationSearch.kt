package studio.surfaces.search

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.input.ImeAction
import kotlinx.coroutines.delay
import studio.engine.search.PhoneSearch
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.surfaces.answer.Answerable
import studio.surfaces.answer.Confirmation
import studio.surfaces.answer.answerBar
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.StudioLazyColumn
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.kit.tokens.minimumTouchTarget

internal data class SearchWords(
    val field: String,
    val minimize: String,
    val restore: String,
    val noResults: String,
    val count: (Int) -> String,
    val select: String,
    val confirm: String,
)

internal class FilterChip(
    val label: String,
    val selected: Boolean,
    val open: () -> Unit,
)

internal class SearchActions(
    val index: PhoneSearch,
    val avatar: @Composable (ThreadId) -> Unit,
    val time: FilterChip,
    val conversation: FilterChip,
    val category: FilterChip,
    val missed: () -> Unit,
    val completed: (Boolean) -> Unit,
    val canAnswer: Boolean = true,
)

@Composable
internal fun ConversationSearch(
    page: SearchResults,
    scope: SearchScope,
    actions: SearchActions,
    words: SearchWords,
    initialText: String = "",
    retainedInput: TextFieldState? = null,
) {
    val frame by page.session.state.collectAsState()
    val input = remember(page) { retainedInput ?: TextFieldState(initialText) }
    if (!page.visible(frame)) return
    if (page.minimized) {
        QuietButton(words.restore, page::restore)
        return
    }
    val query = input.text.toString()
    val latest by rememberUpdatedState(actions.index)
    LaunchedEffect(page, frame, query, scope) {
        page.change(query, scope, START)
        delay(SearchState.DEBOUNCE_MS)
        page.refresh(SearchState.DEBOUNCE_MS) { latest.lookup(it, frame) }
    }
    Column(Modifier.semantics { testTagsAsResourceId = true }) {
        SearchInput(input, words, page::minimize)
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            for (chip in listOf(actions.time, actions.conversation, actions.category)) {
                QuietButton(chip.label, chip.open, Modifier.semantics { selected = chip.selected })
            }
        }
        when {
            query.isBlank() && scope.from == null && scope.to == null -> Recent(page.recent, input)
            page.emptyResponse -> Text(words.noResults, Modifier.padding(Studio.dimens.space16))
            else -> Results(page, frame, actions, words)
        }
    }
}

@Composable
private fun SearchInput(
    input: TextFieldState,
    words: SearchWords,
    minimize: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    val manager = LocalFocusManager.current
    LaunchedEffect(input) { focus.requestFocus() }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Search, null, Modifier.padding(Studio.dimens.space12))
        BasicTextField(
            state = input,
            textStyle = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh),
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
            onKeyboardAction = { manager.clearFocus() },
            modifier =
                Modifier
                    .weight(FILL)
                    .minimumTouchTarget()
                    .testTag("search.field")
                    .focusRequester(focus)
                    .semantics { contentDescription = words.field },
            decorator = { field ->
                if (input.text.isEmpty()) Text(words.field, color = Studio.colors.onSurfaceMedium)
                field()
            },
        )
        QuietButton(words.minimize, minimize)
    }
}

@Composable
private fun Recent(
    recent: List<String>,
    input: TextFieldState,
) {
    StudioLazyColumn(recent.size, key = { it.toString() }, contentType = { RECENT }) { index ->
        val text = recent[index]
        QuietButton(text, { input.setTextAndPlaceCursorAtEnd(text) })
    }
}

@Composable
private fun Results(
    page: SearchResults,
    frame: SessionState,
    actions: SearchActions,
    words: SearchWords,
) {
    val rows = page.rows
    var announcement by remember(page) { mutableStateOf("") }
    LaunchedEffect(page) {
        androidx.compose.runtime.snapshotFlow { page.rows.size }.collect { count ->
            announcement = words.count(count)
            delay(ANNOUNCE_MS)
        }
    }
    Text(announcement, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = Studio.type.meta)
    val control = remember(frame, rows) { Answerable<SessionState, SearchKind, FoundRow> { it.address.kind } }
    var pending by remember(control) { mutableStateOf<Confirmation<SessionState, FoundRow>?>(null) }
    val enabled = actions.canAnswer && actions.index.acceptsMessages(frame)
    control.update(frame, if (enabled) setOf(SearchKind.MESSAGE, SearchKind.MEDIA) else emptySet())
    pending?.let { ticket ->
        val item = ticket.target.current(frame) ?: return@let
        answerBar(item.body.displayText(), words.confirm, Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)) {
            pending = null
            control.confirm(ticket) { state, result ->
                actions.index.confirm(state, result.address.thread, item.seq, actions.missed, actions.completed)
            }
        }
    }
    StudioLazyColumn(
        rows.size,
        key = { rows[it].address.key },
        contentType = { MATCH },
        modifier = Modifier.testTag("search.results"),
    ) { index ->
        val row = rows[index]
        val item = row.current(frame)
        if (item != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Pressable({ page.open(row) }, Modifier.weight(FILL).testTag("search.result.${index.inc()}")) {
                    ResultLine(row, item, actions)
                }
                if (control.offers(row)) QuietButton(words.select, { if (control.select(row)) pending = control.pending })
            }
        }
    }
}

@Composable
private fun ResultLine(
    row: FoundRow,
    item: Item.Bubble,
    actions: SearchActions,
) {
    val accent = Studio.colors.accent
    val line = remember(row, accent) { matchedLine(item.body.displayText(), row.address.positions, accent) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(Studio.dimens.space12),
        horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        actions.avatar(row.address.thread)
        Column(Modifier.weight(FILL)) {
            Text(row.conversation, style = Studio.type.label)
            BasicText(line, style = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh))
        }
        item.at?.let { Text(it.clock.format(), style = Studio.type.meta, color = Studio.colors.onSurfaceMedium) }
    }
}

private const val START = 0L
private const val FILL = 1f
private const val RECENT = "recent"
private const val MATCH = "match"
private const val ANNOUNCE_MS = 1_000L
