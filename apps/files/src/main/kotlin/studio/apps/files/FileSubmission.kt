package studio.apps.files

import studio.engine.query.fileAnswers
import studio.engine.query.submitAnswer
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target

/** The frame owns both the exact directory and the current set of acceptable file targets. */
private fun TitleSession.canSubmitFile(
    frame: SessionState,
    input: Input.Submit,
): Boolean {
    val kinds = fileAnswers(frame) ?: return false
    if (frame.interaction?.index != input.interaction) return false
    return when (input.target) {
        is Target.Message -> kinds.message
        is Target.Line -> kinds.line
        is Target.Text -> kinds.text
        is Target.Time -> kinds.gap
        is LogRowTarget -> kinds.row
        else -> false
    }
}

internal fun TitleSession.sendFile(
    frame: SessionState,
    input: Input,
    miss: ((SessionState) -> Unit)? = null,
) {
    if (revealedFiles(frame) == null) return
    if (input is Input.Submit) {
        if (miss != null && canSubmitFile(frame, input)) submitAnswer(frame, input, miss)
    } else {
        playFrom(frame, input) { _, _ -> }
    }
}
