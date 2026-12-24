package studio.apps.chat.media

import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import studio.apps.chat.rememberControlAction

/** Keep accessibility and touch bound to the same mounted asset. */
@Composable
internal fun Modifier.mediaAction(
    enabled: Boolean = true,
    current: () -> Boolean = { true },
    action: () -> Unit,
): Modifier {
    if (!enabled) return semantics { disabled() }
    val active =
        rememberControlAction {
            if (!current()) return@rememberControlAction false
            action()
            true
        }
    return semantics { onClick(action = active) }.clickable { if (!active()) return@clickable }
}
