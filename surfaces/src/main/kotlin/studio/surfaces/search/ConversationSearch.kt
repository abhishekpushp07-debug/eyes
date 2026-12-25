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
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.input.ImeAction
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import studio.engine.search.PhoneSearch
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.surfaces.answer.Answerable
import studio.surfaces.resultCount
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.StudioLazyColumn
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.kit.tokens.minimumTouchTarget
import studio.ui.phone.plugin.rememberAnswerPrompt
import kotlin.coroutines.CoroutineContext

internal class FilterChip(
    val label: String,
    val selected: Boolean,
    val open: () -> Unit,
)

internal class SearchAnswer(
    val missed: (SessionState) -> Unit,
    val completed: (Boolean) -> Unit,
)

@Stable
internal class SearchActions(
    val index: PhoneSearch,
    private val background: CoroutineContext,
    val avatar: @Composable (ThreadId) -> Unit,
    val chips: ImmutableList<FilterChip>,
    private val answer: SearchAnswer? = null,
) {
    suspend fun lookup(
        request: SearchRequest<SearchScope>,
        frame: SessionState,
    ): List<SearchAddress> = withContext(background) { index.lookup(request, frame) }

    fun canAnswer(frame: SessionState): Boolean = answer != null && index.acceptsMessages(frame)

    fun confirm(
        frame: SessionState,
        row: FoundRow,
    ) {
        if (answer == null || row.address.earlier != null) return
        val item = row.current(frame) ?: return
        index.confirm(frame, row.address.thread, item.seq, { answer.missed(frame) }, answer.completed)
    }
}

/** A date window only removes ranked hits. Its endpoints cannot change their scores or order. */
@Composable
private fun SearchActions.ObserveWindow(
    page: SearchResults,
    frame: SessionState,
    query: String,
    scope: SearchScope,
) {
    val current by rememberUpdatedState(scope)
    val search = if (query.isBlank()) scope else scope.copy(from = null, to = null)
    LaunchedEffect(page, frame, index, query, search) {
        page.change(query, current, START)
        delay(SearchState.DEBOUNCE_MS)
        if (!page.visible(frame) || page.frames.value !== frame) return@LaunchedEffect
        if (query.isBlank()) {
            page.refresh(SearchState.DEBOUNCE_MS) { lookup(it, frame) }
            return@LaunchedEffect
        }
        val ranked = lookup(SearchRequest(query, search, START), frame)
        snapshotFlow { current }.collectLatest { window ->
            if (page.frames.value !== frame) return@collectLatest
            page.change(query, window, START)
            page.refresh(SearchState.DEBOUNCE_MS) { ranked }
        }
    }
}

@Composable
internal fun ConversationSearch(
    page: SearchResults,
    scope: SearchScope,
    actions: SearchActions,
    input: TextFieldState,
) {
    val frame by page.frames.collectAsState()
    val words = Studio.lexicon
    if (!page.visible(frame)) return
    if (page.reading != null) {
        HistoryContext(page)
        return
    }
    if (page.minimized) {
        QuietButton(words.text(LexKeys.SEARCH_RESTORE), page::restore)
        return
    }
    val query = input.text.toString()
    actions.ObserveWindow(page, frame, query, scope)
    Column(Modifier.semantics { testTagsAsResourceId = true }) {
        SearchInput(input, words, page::minimize)
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            for (chip in actions.chips) {
                QuietButton(chip.label, chip.open, Modifier.semantics { selected = chip.selected })
            }
        }
        val recent = query.isBlank() && scope.from == null && scope.to == null
        key(page) { resultCount(page.visibleCount(recent)) }
        if (recent) {
            Recent(page.recent, input)
        } else if (!page.emptyResponse) {
            Results(page, frame, actions, input, scope)
        }
    }
}

private fun SearchResults.visibleCount(recent: Boolean): Int? =
    if (recent) null else rows.size.takeIf { rows.isNotEmpty() || emptyResponse }

@Composable
private fun SearchInput(
    input: TextFieldState,
    words: Lexicon,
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
                    .semantics { contentDescription = words.text(LexKeys.SEARCH_LABEL) },
            decorator = { field ->
                if (input.text.isEmpty()) Text(words.text(LexKeys.SEARCH_LABEL), color = Studio.colors.onSurfaceMedium)
                field()
            },
        )
        QuietButton(words.text(LexKeys.SEARCH_MINIMIZE), minimize)
    }
}

@Composable
private fun Recent(
    recent: List<String>,
    input: TextFieldState,
) {
    StudioLazyColumn(recent.size, key = { recent[it] }, contentType = { RECENT }) { index ->
        val text = recent[index]
        QuietButton(text, { input.setTextAndPlaceCursorAtEnd(text) })
    }
}

@Composable
private fun Results(
    page: SearchResults,
    frame: SessionState,
    actions: SearchActions,
    input: TextFieldState,
    scope: SearchScope,
) {
    val words = Studio.lexicon
    val rows = page.rows
    val enabled = actions.canAnswer(frame) && page.accepting(frame, input.text, scope)
    val control =
        remember(frame, rows, enabled, input, scope) {
            Answerable<SessionState, SearchKind, FoundRow> { it.address.kind }.apply {
                update(frame, if (enabled) MESSAGE_KINDS else emptySet())
            }
        }
    val prompt = key(control) { rememberAnswerPrompt() }
    prompt.Show()
    ResultRows(page, frame, actions, enabled) { row ->
        val item = row.current(frame) ?: return@ResultRows
        if (row.address.earlier != null || !control.select(row)) return@ResultRows
        val ticket = checkNotNull(control.pending)
        val preview = item.body.previewText(words, row.address.text(item))
        prompt.select(preview) {
            if (page.rows === rows && page.accepting(frame, input.text, scope) && actions.canAnswer(frame)) {
                control.confirm(ticket, actions::confirm)
            }
        }
    }
}

@Composable
private fun ResultRows(
    page: SearchResults,
    frame: SessionState,
    actions: SearchActions,
    enabled: Boolean,
    select: (FoundRow) -> Unit,
) {
    val rows = page.rows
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
                if (enabled && row.address.earlier == null) {
                    QuietButton(Studio.lexicon.text(LexKeys.EVIDENCE_USE), { select(row) })
                }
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
    val words = Studio.lexicon
    val line =
        remember(row, accent, words) {
            val shown = item.body.previewText(words, row.address.text(item))
            matchedLine(shown, row.address.positions, accent)
        }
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

// Every result is a message bubble. A document bubble represents the displayed file name only.
private val MESSAGE_KINDS = SearchKind.entries.toSet()
private const val START = 0L
private const val FILL = 1f
private const val RECENT = "recent"
private const val MATCH = "match"
