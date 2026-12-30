package studio.apps.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import studio.engine.query.fileAnswers
import studio.engine.query.submitAnswer
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target
import studio.ui.phone.shell.LocalAnswerMiss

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

/** Takes the number of the question, and gives what he hands in. */
internal typealias Submission = (answer: (question: Int) -> Input.Submit?) -> Unit

/**
 * The way to answer the open question. The story may publish while the phone still asks whether this is the answer, and that
 * takes nothing back: what he confirms goes to the story as it stands then. Only another question makes it another way.
 */
@Composable
internal fun TitleSession.rememberSubmission(frame: SessionState): Submission? {
    val question = frame.interaction?.index ?: return null
    val playback = frame.playback
    val miss = LocalAnswerMiss.current
    return remember(this, question, playback, miss) {
        { answer ->
            val now = state.value
            if (now.playback == playback) answer(question)?.let { sendFile(now, it, miss) }
        }
    }
}
