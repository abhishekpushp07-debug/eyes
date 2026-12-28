package studio.apps.chat.media

import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import studio.apps.chat.PressBounds
import studio.apps.chat.rememberControlAction

/** Keep accessibility and touch bound to the same mounted asset. */
@Composable
internal fun Modifier.mediaAction(
    enabled: Boolean = true,
    current: () -> Boolean = { true },
    press: PressBounds? = null,
    action: () -> Unit,
): Modifier {
    if (!enabled) return semantics { disabled() }
    val active =
        rememberControlAction {
            if (press?.visible() == false || !current()) return@rememberControlAction false
            action()
            true
        }
    val button =
        if (press == null) {
            semantics { onClick(action = active) }
        } else {
            semantics {
                val issued = press.token
                onClick { issued != null && issued === press.token && active() }
            }.then(press.modifier)
        }
    return button.clickable { if (press?.accepts() == false || !active()) return@clickable }
}
