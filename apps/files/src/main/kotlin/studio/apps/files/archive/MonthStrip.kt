package studio.apps.files.archive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import kotlinx.coroutines.launch
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.kit.tokens.minimumTouchTarget

/** A short last month cannot rise to the top of the page, so a tapped month counts for as long as [top] stays there. */
private class TappedMonth(
    val index: Int,
    val top: Int,
)

@Composable
internal fun monthStrip(
    book: ArchiveBook,
    list: LazyListState,
) {
    if (book.months.size <= ONE) return
    var tapped by remember(book, list) { mutableStateOf<TappedMonth?>(null) }
    val current by remember(book, list) {
        derivedStateOf {
            val top = list.firstVisibleItemIndex
            tapped?.takeIf { it.top == top }?.index ?: book.month(top)
        }
    }
    val strip = rememberLazyListState(current)
    val scope = rememberCoroutineScope()
    LaunchedEffect(strip, current) { strip.scrollToItem(current) }
    val jump: (Int) -> Unit = { index ->
        scope.launch {
            list.scrollToItem(book.months[index].row)
            tapped = TappedMonth(index, list.firstVisibleItemIndex)
        }
    }
    LazyRow(Modifier.fillMaxWidth().background(Studio.colors.surface1).selectableGroup(), strip) {
        items(book.months.size, key = { book.months[it].row }, contentType = { "month" }) { index ->
            val chosen = index == current
            Text(
                book.months[index].label,
                Modifier
                    .background(if (chosen) Studio.colors.surface3 else Studio.colors.surface1, Studio.shapes.pill)
                    .minimumTouchTarget()
                    .selectable(chosen, role = Role.Tab) { jump(index) }
                    .padding(Studio.dimens.space12),
                Studio.type.label,
                if (chosen) Studio.colors.accent else Studio.colors.onSurfaceMedium,
            )
        }
    }
}

private const val ONE = 1
