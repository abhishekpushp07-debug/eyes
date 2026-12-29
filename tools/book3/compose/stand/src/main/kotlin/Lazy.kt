@file:Suppress("PackageDirectoryMismatch", "unused", "UNUSED_PARAMETER", "LongParameterList")

package androidx.compose.foundation.lazy

import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun LazyColumn(
    modifier: Modifier,
    state: LazyListState,
    flingBehavior: FlingBehavior,
    overscrollEffect: OverscrollEffect?,
    reverseLayout: Boolean,
    cacheWindow: LazyLayoutCacheWindow,
    content: LazyListScope.() -> Unit,
) = LazyColumn(
    modifier = modifier,
    state = state,
    flingBehavior = flingBehavior,
    overscrollEffect = overscrollEffect,
    reverseLayout = reverseLayout,
    content = content,
)
