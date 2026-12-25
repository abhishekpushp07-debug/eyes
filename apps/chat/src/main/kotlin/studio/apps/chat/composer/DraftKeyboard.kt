package studio.apps.chat.composer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import studio.script.model.PhoneProfile
import studio.ui.phone.shell.GhostKeys
import studio.ui.phone.shell.ghostKeyboard

internal fun ComposerStyle.draftKeys(
    label: String,
    reduced: Boolean,
): GhostKeys = GhostKeys(label, input, GhostKeys.Highlight(accent, onAccent), text.color, reduced)

@Composable
internal fun composerKeyboard(
    profile: PhoneProfile,
    field: State<ComposerState>,
    key: State<Char?>,
    style: ComposerStyle,
    reduced: Boolean,
) {
    if (!profile.ghostKeyboardEnabled) return
    val typing = remember(field) { derivedStateOf { field.value.isTyping() } }
    if (typing.value) {
        val label = profile.ghostKeyboardLabel
        val keys = remember(label, style, reduced) { style.draftKeys(label, reduced) }
        ghostKeyboard(keys) { key.value }
    }
}

private fun ComposerState.isTyping(): Boolean = this is ComposerState.Composing || this is ComposerState.Ghost

@Composable
internal fun draftKeyboard(
    keys: GhostKeys,
    frame: State<DraftFrame>,
) {
    ghostKeyboard(keys) { frame.value.lit }
}
