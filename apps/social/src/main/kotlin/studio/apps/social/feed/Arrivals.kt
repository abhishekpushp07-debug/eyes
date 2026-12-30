package studio.apps.social.feed

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.collections.immutable.PersistentList

private const val TOP = 0
private const val NONE = 0

/**
 * At rest at the very top a new line comes in by itself: the story is told there in that second. While he reads further
 * down, or has his finger on the list, it waits and nothing under his thumb moves.
 */
@Stable
internal class Arrivals(
    private val scroll: LazyListState,
    top: MutableState<String?>,
) {
    private var top by top
    private var finger by mutableStateOf(false)
    private val resting by derivedStateOf {
        !finger && !scroll.isScrollInProgress && scroll.firstVisibleItemIndex == TOP &&
            scroll.firstVisibleItemScrollOffset == TOP
    }

    fun waiting(entries: List<EntryFace>): Int = if (resting) NONE else waiting(entries, top)

    /** A list keeps what it shows in its place. Here the newest has to be seen instead. */
    fun shown(newest: String?) {
        if (top == newest) return
        if (resting) scroll.requestScrollToItem(TOP)
        top = newest
    }

    suspend fun show(newest: String?) {
        top = newest
        scroll.scrollToItem(TOP)
    }

    /** Watches without taking anything from the list or from its rows. */
    fun watch(): Modifier =
        Modifier.pointerInput(this) {
            awaitPointerEventScope {
                while (true) finger = awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed }
            }
        }
}

@Composable
internal fun rememberArrivals(
    entries: PersistentList<EntryFace>,
    scroll: LazyListState,
): Arrivals {
    val newest = entries.firstOrNull()?.id
    val arrivals = rememberArrivals(newest, scroll)
    if (arrivals.waiting(entries) == NONE) SideEffect { arrivals.shown(newest) }
    return arrivals
}

@Composable
internal fun rememberArrivals(
    newest: String?,
    scroll: LazyListState,
): Arrivals {
    val top = rememberSaveable { mutableStateOf(newest) }
    return remember(scroll, top) { Arrivals(scroll, top) }
}
