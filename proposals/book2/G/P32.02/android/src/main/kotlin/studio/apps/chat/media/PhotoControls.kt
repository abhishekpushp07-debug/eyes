package studio.apps.chat.media

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import studio.kernel.Lexicon

internal typealias PhotoGesture = ((Offset) -> Unit) -> Modifier

private class PictureInput(display: PhotoDisplay, attach: PhotoGesture, current: () -> PhotoGesture) {
    var mounted = false
    val modifier = attach { point -> if (mounted && current() == attach) display.ring(point.x, point.y) }
}

/** Use a stable attach function per transform and a distinct visibility check per Info opening. */
@Composable
internal fun PhotoDisplay.PhotoControls(
    gesture: () -> PhotoGesture,
    words: Lexicon,
    infoVisible: (() -> Boolean)?,
    style: TextStyle,
    image: @Composable (Modifier) -> Unit,
) {
    DisposableEffect(this) { onDispose { dismiss() } }
    val latest by rememberUpdatedState(gesture)
    val attach = gesture()
    val picture = remember(this, attach) { PictureInput(this, attach) { latest() } }
    DisposableEffect(picture) {
        picture.mounted = true
        onDispose { picture.mounted = false }
    }
    image(picture.modifier)
    if (infoVisible == null || !infoVisible()) return

    var footer by remember(this, words, infoVisible) { mutableStateOf<PhotoFooter?>(null) }
    DisposableEffect(this, words, infoVisible) {
        val opening = info(words, infoVisible)
        footer = opening
        onDispose {
            footer = null
            opening.dismiss()
        }
    }
    // A retained accessibility action must never be rebound to a new opening at the same row index.
    val opening = footer ?: return
    key(opening) {
        for (line in opening.lines) {
            val action = line.action
            val row = Modifier.fillMaxWidth()
            // Clickable's default accessibility action reads the detached node to play a sound.
            val target = if (action == null) row else row.clearAndSetSemantics {
                contentDescription = line.text
                role = Role.Button
                onClick {
                    if (footer !== opening || !infoVisible()) return@onClick false
                    action()
                    true
                }
            }.clickable(onClick = action).heightIn(min = 48.dp)
            BasicText(line.text, target, style)
        }
    }
}
