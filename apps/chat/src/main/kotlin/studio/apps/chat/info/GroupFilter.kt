package studio.apps.chat.info

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import studio.apps.chat.list.RowStyle
import studio.engine.query.displayedGroupRows
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.shell.PageBackHandler
import kotlin.coroutines.CoroutineContext

/** Build from the localized, masked page only. No contact records, raw entries or hidden membership are supplied. */
@Stable
internal class GroupFilter(
    private val background: CoroutineContext,
) {
    fun forPage(page: GroupInfo): suspend (String) -> PersistentList<InfoLine> {
        val rows by lazy { page.lines() }
        val search by lazy {
            val labels = rows.map { (listOf(it.text) + it.details).joinToString(" ") }
            displayedGroupRows(page.group.id, labels.toPersistentList())
        }
        return { query ->
            withContext(background) {
                ensureActive()
                val found = if (query.isBlank()) rows else search(query).map(rows::get).toPersistentList()
                ensureActive()
                found
            }
        }
    }

    private fun GroupInfo.lines(): PersistentList<InfoLine> =
        buildList {
            add(InfoLine(group.title))
            add(InfoLine(creation, target = targets?.creation))
            description?.let { add(InfoLine(it, target = targets?.description)) }
            for (part in sections) {
                if (part.rows.isNotEmpty()) {
                    add(InfoLine(part.heading))
                    addAll(part.rows)
                }
            }
        }.toPersistentList()
}

@Composable
internal fun GroupFilter.searchablePage(
    page: GroupInfo,
    style: RowStyle,
    actions: InfoActions,
) {
    key(page) {
        val scroll = rememberScrollState()
        var searching by remember { mutableStateOf(false) }
        var read by remember { mutableStateOf(false) }
        val once =
            InfoActions({
                if (!read) {
                    read = true
                    actions.read()
                }
            }, actions.answer)
        if (searching) {
            val query = remember(this, page) { forPage(page) }
            groupMatches(query, style, actions) { searching = false }
        } else {
            groupInfoScreen(page, style, scroll, once) {
                Pressable({ searching = true }, description = Studio.lexicon.text(LexKeys.CHAT_SEARCH)) {
                    Icon(Icons.Search, null)
                }
            }
        }
    }
}

@Composable
private fun groupMatches(
    lookup: suspend (String) -> PersistentList<InfoLine>,
    style: RowStyle,
    actions: InfoActions,
    close: () -> Unit,
) {
    PageBackHandler(close)
    val input = remember { TextFieldState() }
    val text = input.text.toString()
    var rows by remember(lookup, text) { mutableStateOf<PersistentList<InfoLine>?>(null) }
    LaunchedEffect(lookup, text) { rows = lookup(text) }
    Column(Modifier.fillMaxWidth().padding(Studio.dimens.space16)) {
        filterField(input, close)
        val matches = rows ?: return@Column
        if (matches.isEmpty()) Text(Studio.lexicon.text(LexKeys.SEARCH_EMPTY))
        key(text) {
            confirmedInfo(actions.answer, { key -> matches.firstOrNull { it.target == key }?.text }) { answer ->
                LazyColumn {
                    items(matches) { row -> infoLine(row, style, answer) }
                }
            }
        }
    }
}

@Composable
private fun filterField(
    field: TextFieldState,
    close: () -> Unit,
) {
    val label = Studio.lexicon.text(LexKeys.CHAT_SEARCH)
    Row(
        Modifier.fillMaxWidth().background(Studio.colors.surface1).padding(Studio.dimens.space8),
        horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        QuietButton(Studio.lexicon.text(LexKeys.CHAT_BACK), close)
        BasicTextField(
            state = field,
            lineLimits = TextFieldLineLimits.SingleLine,
            modifier = Modifier.weight(FILL).semantics { contentDescription = label },
            textStyle = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh),
            decorator = { edit ->
                Box {
                    if (field.text.isEmpty()) Text(label, color = Studio.colors.onSurfaceMedium)
                    edit()
                }
            },
        )
    }
}

private const val FILL = 1f
