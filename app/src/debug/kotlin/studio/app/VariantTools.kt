package studio.app

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import studio.app.debug.DebugMenu
import studio.apps.chat.timeline.LocalRenderedFallbacks
import studio.apps.chat.timeline.RenderedFallbacks

/** A debug journey keeps its collector on the application across activity recreation. */
internal interface RenderedFallbackOwner {
    val renderedFallbacks: RenderedFallbacks
}

@Composable
internal fun VariantTools(
    host: RootHost,
    content: @Composable () -> Unit,
) {
    val owner = LocalActivity.current?.application as? RenderedFallbackOwner
    val collector = remember(owner) { owner?.renderedFallbacks }
    if (collector == null) {
        DebugMenu(host, content)
    } else {
        CompositionLocalProvider(LocalRenderedFallbacks provides collector) {
            DebugMenu(host, content)
        }
    }
}
