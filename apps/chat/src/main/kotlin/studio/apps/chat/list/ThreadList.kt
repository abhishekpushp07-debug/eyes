package studio.apps.chat.list

import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.semantics
import studio.kernel.ThreadId
import studio.ui.kit.components.StudioLazyColumn

private const val TOP = 0
private const val COLUMNS = 1
private const val BACK = 0f
private const val FRONT = 1f

/** Keep the same cell while its position changes. Typing is observed inside the preview, never by the list. */
@Stable
internal class ThreadCell(
    val id: ThreadId,
    val row: State<ThreadRowData>,
    val typing: State<Boolean>,
)

private object ConversationType

@Composable
internal fun threadList(
    order: State<List<ThreadCell>>,
    scroll: LazyListState,
    modifier: Modifier = Modifier,
    movement: LazyItemScope.() -> Modifier = { Modifier.animateItem() },
    row: @Composable (ThreadRowData, State<Boolean>, Modifier) -> Unit,
) {
    val cells = order.value
    val first = cells.firstOrNull()?.id
    val previous = remember(scroll) { mutableStateOf<ThreadId?>(null) }
    SideEffect {
        if (first != previous.value && scroll.firstVisibleItemIndex == TOP &&
            scroll.firstVisibleItemScrollOffset == TOP
        ) {
            scroll.requestScrollToItem(TOP)
        }
        previous.value = first
    }
    val list = modifier.semantics { collectionInfo = CollectionInfo(cells.size, COLUMNS) }
    scroll.StudioLazyColumn(reverseLayout = false, modifier = list) {
        items(cells, key = { it.id.value }, contentType = { ConversationType }) { item ->
            val placement =
                remember(movement, order, item) {
                    val motion = movement()
                    if (motion === Modifier) Modifier else motion.liftFirst(order, item)
                }
            listedThread(item, placement, row)
        }
    }
}

@Composable
private fun listedThread(
    item: ThreadCell,
    placement: Modifier,
    content: @Composable (ThreadRowData, State<Boolean>, Modifier) -> Unit,
) {
    content(item.row.value, item.typing, placement)
}

/** Keep the rising cell opaque and on top. Read the order during placement so neighbours do not recompose. */
private fun Modifier.liftFirst(
    order: State<List<ThreadCell>>,
    cell: ThreadCell,
): Modifier =
    layout { measurable, constraints ->
        val child = measurable.measure(constraints)
        layout(child.width, child.height) {
            // A permanent front layer would move the first button to the end of the semantics tree.
            val rising = cell === order.value.firstOrNull() && (coordinates?.positionInParent()?.y ?: BACK) > BACK
            val depth = if (rising) FRONT else BACK
            child.place(TOP, TOP, zIndex = depth)
        }
    }
