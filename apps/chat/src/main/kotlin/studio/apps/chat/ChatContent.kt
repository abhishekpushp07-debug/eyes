package studio.apps.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import studio.ui.phone.plugin.PhoneHost

/** Route-local selectors are built once per host and resolved route. */
@Composable
internal fun <S, T, I, R> ChatPlugin.chatContent(
    host: PhoneHost<S, T, I, ChatRoute, *, *>,
    requested: ChatRoute,
    selectors: (PhoneHost<S, T, I, ChatRoute, *, *>, ChatRoute) -> R,
    screen: @Composable (PhoneHost<S, T, I, ChatRoute, *, *>, ChatRoute, R) -> Unit,
) {
    val resolved = route(requested)
    key(host, appId, resolved) {
        withSkin {
            val state = remember { selectors(host, resolved) }
            screen(host, resolved, state)
        }
    }
}
