package studio.apps.chat.media

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import studio.apps.chat.rememberControlAction
import studio.script.model.LexKeys
import studio.ui.kit.tokens.minimumTouchTarget

internal const val MEDIA_COLUMNS = 3
private const val SQUARE = 1f

@Composable
internal fun mediaGridView(
    grid: MediaGrid,
    open: (GridItem) -> Unit,
    initialTab: MediaTab = MediaTab.IMAGES,
    modifier: Modifier = Modifier,
    thumbnail: @Composable (GridItem) -> Unit,
) {
    var current by remember(initialTab) { mutableStateOf(initialTab) }
    val entries = grid.entries(current)
    Column(modifier) {
        mediaTabs(current) { current = it }
        when {
            entries.isEmpty() -> {
                mediaText(LocalMediaWords.current.text(LexKeys.MEDIA_EMPTY), Modifier.padding(MediaTokens.inset))
            }

            current == MediaTab.IMAGES -> {
                LazyVerticalGrid(GridCells.Fixed(MEDIA_COLUMNS)) {
                    items(entries, key = GridItem::id, contentType = GridItem::kind) { item ->
                        key(grid, item) {
                            val active = rememberControlAction { grid.open(item, open) }
                            imageCell(item, active, grid.unavailable(item.assetId)) { thumbnail(item) }
                        }
                    }
                }
            }

            else -> {
                LazyColumn(state = key(current) { rememberLazyListState() }) {
                    items(entries, key = GridItem::id, contentType = GridItem::kind) { item ->
                        key(grid, item) {
                            val active = rememberControlAction { grid.open(item, open) }
                            val row =
                                Modifier
                                    .fillMaxWidth()
                                    .minimumTouchTarget()
                                    .galleryAction(
                                        active,
                                    ).padding(MediaTokens.inset)
                            mediaText(item.label, row)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun mediaTabs(
    current: MediaTab,
    select: (MediaTab) -> Unit,
) {
    val palette = LocalMediaPalette.current
    Row(Modifier.fillMaxWidth()) {
        for (tab in MediaTab.entries) {
            val label =
                when (tab) {
                    MediaTab.IMAGES -> "Media"
                    MediaTab.VOICE -> LocalMediaWords.current.text(LexKeys.MEDIA_VOICE_NOTES)
                    MediaTab.DOCUMENTS -> "Documents"
                }
            val item =
                Modifier
                    .weight(SQUARE)
                    .minimumTouchTarget()
                    .semantics { selected = current == tab }
                    .clickable { select(tab) }
                    .padding(MediaTokens.gap)
            mediaText(label, item, MediaTokens.detail, if (tab == current) palette.accent else palette.muted)
        }
    }
}

/** Keep a retained accessibility action independent of a detached clickable node. */
private fun Modifier.galleryAction(active: () -> Boolean): Modifier =
    semantics { onClick(action = active) }.clickable { if (!active()) return@clickable }

@Composable
private fun imageCell(
    item: GridItem,
    open: () -> Boolean,
    failed: Boolean,
    thumbnail: @Composable () -> Unit,
) {
    val label = item.label.takeUnless(String::isBlank) ?: LocalMediaWords.current.text(LexKeys.CHAT_PHOTO)
    val square =
        Modifier
            .aspectRatio(SQUARE)
            .padding(MediaTokens.small)
            .galleryAction(open)
            .clearAndSetSemantics {
                contentDescription = label
                if (failed) stateDescription = UNAVAILABLE
            }
    imageTile(square, content = thumbnail)
}
