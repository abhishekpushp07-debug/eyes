package studio.apps.files

import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input

/** What he keeps goes in only from the page he sees. An answer goes through [studio.ui.phone.shell.rememberSubmission]. */
internal fun TitleSession.sendFile(
    frame: SessionState,
    input: Input,
) {
    if (revealedFiles(frame) != null) playFrom(frame, input) { _, _ -> }
}
