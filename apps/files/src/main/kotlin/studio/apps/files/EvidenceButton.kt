package studio.apps.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.QuietButton

/** An expired board offer must never fall through to an ordinary story answer. */
@Composable
internal fun evidenceButton(
    attach: (() -> Boolean)?,
    answer: (() -> Unit)? = null,
) {
    if (attach != null) {
        var added by remember(attach) { mutableStateOf(false) }
        QuietButton(Studio.lexicon.text(LexKeys.ARGUMENT_USE), { added = attach() }, enabled = !added)
    } else if (answer != null) {
        QuietButton(Studio.lexicon.text(LexKeys.EVIDENCE_USE), answer)
    }
}
