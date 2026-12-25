package studio.ui.kit.components

import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

private const val SCREEN = 1f
private const val BEHIND = 0f
private const val MAX_DP_PER_SECOND = 6_000
private val prefetch = LazyLayoutCacheWindow(aheadFraction = SCREEN, behindFraction = BEHIND)
private val conversation = LazyLayoutCacheWindow(aheadFraction = SCREEN, behindFraction = SCREEN)

/** Limit extreme flings without changing Android's decay or ordinary drags. */
private class ChatFling(
    private val platform: FlingBehavior,
    private val limit: Float,
) : FlingBehavior {
    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float =
        with(platform) { performFling(initialVelocity.coerceIn(-limit, limit)) }
}

/** Indices locate data only. A caller must supply the durable row identity and its reuse category. */
@Composable
public fun StudioLazyColumn(
    count: Int,
    key: (Int) -> String,
    contentType: (Int) -> String,
    modifier: Modifier = Modifier,
    itemContent: @Composable (Int) -> Unit,
) {
    rememberLazyListState().StudioLazyColumn(count, key, contentType, modifier, itemContent)
}

@Composable
public fun LazyListState.StudioLazyColumn(
    count: Int,
    key: (Int) -> String,
    contentType: (Int) -> String,
    modifier: Modifier = Modifier,
    itemContent: @Composable (Int) -> Unit,
) {
    StudioLazyColumn(reverseLayout = false, modifier = modifier) {
        items(count = count, key = key, contentType = contentType) { index -> itemContent(index) }
    }
}

/** Keep typed keys and item placement in the lazy scope. Chat history prefetches in both directions. */
@Composable
public fun LazyListState.StudioLazyColumn(
    reverseLayout: Boolean,
    modifier: Modifier = Modifier,
    content: StudioLazyListScope.() -> Unit,
) {
    val platform = ScrollableDefaults.flingBehavior()
    val limit = with(LocalDensity.current) { MAX_DP_PER_SECOND.dp.toPx() }
    val fling = remember(platform, limit) { ChatFling(platform, limit) }
    LazyColumn(
        modifier = modifier,
        state = this,
        flingBehavior = fling,
        overscrollEffect = null,
        reverseLayout = reverseLayout,
        cacheWindow = if (reverseLayout) conversation else prefetch,
    ) { StudioLazyListScope(this).content() }
}

/** Every entry has a stable key and an explicit reuse category, including standalone rows. */
public class StudioLazyListScope internal constructor(
    private val list: LazyListScope,
) {
    public fun <K : Any, C> item(
        key: K,
        contentType: C,
        content: @Composable LazyItemScope.() -> Unit,
    ) {
        list.item(key, contentType, content)
    }

    public fun <K : Any, C> items(
        count: Int,
        key: (Int) -> K,
        contentType: (Int) -> C,
        itemContent: @Composable LazyItemScope.(Int) -> Unit,
    ) {
        list.items(count, key, contentType, itemContent)
    }

    public fun <T, K : Any, C> items(
        items: List<T>,
        key: (T) -> K,
        contentType: (T) -> C,
        itemContent: @Composable LazyItemScope.(T) -> Unit,
    ) {
        list.items(items, key, contentType, itemContent)
    }
}

/** An item can keep this callback even when its owner's current handler changes. */
@Composable
public fun <T> rememberStableCallback(handler: (T) -> Unit): (T) -> Unit {
    val latest = rememberUpdatedState(handler)
    return remember { { value: T -> latest.value(value) } }
}
