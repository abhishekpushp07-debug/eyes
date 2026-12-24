package studio.apps.chat.composer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import studio.ui.phone.shell.GhostKeys
import studio.ui.phone.shell.ghostKeyboard

private const val SPACE = "Space"

internal fun ComposerStyle.draftKeys(reduced: Boolean): GhostKeys =
    GhostKeys(SPACE, input, GhostKeys.Highlight(accent, onAccent), text.color, reduced)

@Composable
internal fun draftKeyboard(
    keys: GhostKeys,
    frame: State<DraftFrame>,
) {
    ghostKeyboard(keys) { frame.value.lit }
}
