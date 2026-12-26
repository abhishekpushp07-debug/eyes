package studio.apps.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.QuietButton
import studio.ui.phone.plugin.rememberAnswerPrompt

/** An expired board offer must never fall through to a regular story submission. */
@Composable
internal fun evidenceButton(
    attach: (() -> Boolean)?,
    answer: (() -> Unit)? = null,
    preview: String? = null,
    current: (() -> Boolean)? = null,
) {
    if (attach != null) {
        var added by remember(attach) { mutableStateOf(false) }
        fileActionButton(Studio.lexicon.text(LexKeys.ARGUMENT_USE), current, enabled = !added) {
            if (!added) added = attach()
        }
    } else if (answer != null) {
        key(answer, preview) {
            val prompt = rememberAnswerPrompt()
            if (prompt.visible) {
                prompt.Show(current)
            } else {
                fileActionButton(Studio.lexicon.text(LexKeys.EVIDENCE_USE), current) {
                    if (!prompt.visible) prompt.select(checkNotNull(preview), answer)
                }
            }
        }
    }
}

// A retained accessibility action can outlive its clickable node and the selection it belonged to.
@Composable
internal fun fileActionButton(
    label: String,
    current: (() -> Boolean)?,
    enabled: Boolean = true,
    click: () -> Unit,
) {
    if (current == null) {
        QuietButton(label, click, enabled = enabled)
        return
    }
    // A new offer may reuse the focused button on the same line. Retire only its old action.
    val scope = key(click) { rememberCoroutineScope() }
    val allowed by rememberUpdatedState(enabled)
    // A second click can arrive before the state change has removed or disabled the button.
    val press: () -> Boolean =
        remember(scope, current) {
            var pending = false
            {
                val active = scope.isActive && !pending && allowed && current()
                if (active) {
                    pending = true
                    scope.launch { withFrameNanos { pending = false } }
                    click()
                }
                active
            }
        }
    QuietButton(
        label,
        { if (!press()) return@QuietButton },
        Modifier.semantics { onClick(action = press) },
        enabled = enabled,
    )
}
