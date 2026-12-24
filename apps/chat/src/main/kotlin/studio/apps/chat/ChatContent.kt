package studio.apps.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import studio.ui.phone.plugin.PhoneHost

/** Route-local selectors are built once per host and resolved route. */
@Composable
internal fun <H : PhoneHost<*, *, *, *, *, *>, S> ChatPlugin.chatContent(
    host: H,
    requested: ChatRoute,
    selectors: (H, ChatRoute) -> S,
    screen: @Composable (H, ChatRoute, S) -> Unit,
) {
    val resolved = route(requested)
    key(host, appId, resolved) {
        withSkin {
            val state = remember { selectors(host, resolved) }
            screen(host, resolved, state)
        }
    }
}
