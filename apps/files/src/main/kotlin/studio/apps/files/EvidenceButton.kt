package studio.apps.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
) {
    if (attach != null) {
        var added by remember(attach) { mutableStateOf(false) }
        QuietButton(Studio.lexicon.text(LexKeys.ARGUMENT_USE), { added = attach() }, enabled = !added)
    } else if (answer != null) {
        key(answer, preview) {
            val prompt = rememberAnswerPrompt()
            if (prompt.visible) {
                prompt.Show()
            } else {
                QuietButton(Studio.lexicon.text(LexKeys.EVIDENCE_USE), {
                    prompt.select(checkNotNull(preview), answer)
                })
            }
        }
    }
}
