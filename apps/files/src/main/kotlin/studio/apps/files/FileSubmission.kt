package studio.apps.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.ir.FileDirectory

/** What he keeps goes in only from the page he sees. An answer goes through [studio.ui.phone.shell.rememberSubmission]. */
internal fun TitleSession.sendFile(
    frame: SessionState,
    input: Input,
) {
    if (revealedFiles(frame) != null) playFrom(frame, input) { _, _ -> }
}

private class ShownFiles(
    var files: FileDirectory? = null,
)

/** An open paper outlives the settings, a short absence and a frame that the story has overtaken before it was drawn. */
@Composable
internal fun TitleSession.openFiles(frame: SessionState): FileDirectory? {
    val shown = remember(this, frame.playback) { ShownFiles() }
    revealedFiles(frame)?.let { shown.files = it }
    val open = frame.status == SessionStatus.PLAYING && !frame.director.locked && frame.director.gate == null
    return shown.files.takeIf { open }
}
