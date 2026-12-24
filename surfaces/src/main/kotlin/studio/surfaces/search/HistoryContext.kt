package studio.surfaces.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import studio.engine.session.HistoryItem
import studio.engine.world.Item
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.phone.shell.PageBackHandler

/** The original episode stays read-only. Its local sequence can never navigate into the current episode. */
@Composable
internal fun HistoryContext(page: SearchResults) {
    val frame by page.frames.collectAsState()
    if (!page.visible(frame)) return
    val row = page.reading ?: return
    PageBackHandler(page::leaveHistory)
    val messages by produceState<List<HistoryItem>>(emptyList(), page, row, frame) { value = page.context(row) }
    val selected = row.address.earlier ?: return
    Column {
        QuietButton(Studio.lexicon.text(LexKeys.CHAT_BACK), page::leaveHistory)
        Text(row.conversation, style = Studio.type.title)
        val first = messages.indexOfFirst { it.seq == selected.seq && it.episode == selected.episode }
        if (first in messages.indices) {
            LazyColumn(state = rememberLazyListState(first)) {
                items(messages, key = { it.seq }) {
                    val color = if (it.seq == selected.seq) Studio.colors.surface3 else Studio.colors.surface0
                    Column(Modifier.fillMaxWidth().background(color).padding(Studio.dimens.space12)) {
                        val item = it.item as Item.Bubble
                        Text(item.body.previewText(Studio.lexicon), style = Studio.type.body)
                        item.at?.let { time -> Text(time.clock.format(), style = Studio.type.meta) }
                    }
                }
            }
        }
    }
}
