package studio.app

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import studio.app.debug.DebugMenu
import studio.apps.chat.timeline.LocalRenderedFallbacks
import studio.apps.chat.timeline.RenderedFallbacks

/** A debug journey keeps its collector on the application across activity recreation. */
internal interface RenderedFallbackOwner {
    val renderedFallbacks: RenderedFallbacks

    fun renderedFallbacksMounted()
}

@Composable
internal fun VariantTools(
    host: RootHost,
    content: @Composable () -> Unit,
) {
    val owner = LocalActivity.current?.application as? RenderedFallbackOwner
    if (owner == null) return DebugMenu(host, content)
    val collector = remember(owner) { owner.renderedFallbacks }
    CompositionLocalProvider(LocalRenderedFallbacks provides collector) {
        val provided = LocalRenderedFallbacks.current
        DebugMenu(host, content)
        SideEffect {
            require(provided === owner.renderedFallbacks)
            owner.renderedFallbacksMounted()
        }
    }
}
