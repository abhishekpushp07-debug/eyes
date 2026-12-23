package studio.apps.chat.composer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import studio.ui.phone.shell.GhostKeys
import studio.ui.phone.shell.ghostKeyboard

@Composable
internal fun draftKeyboard(
    keys: GhostKeys,
    frame: State<DraftFrame>,
) {
    ghostKeyboard(keys) { frame.value.lit }
}
