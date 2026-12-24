package studio.apps.chat.composer

import studio.engine.director.Cue
import studio.script.model.ir.OpContext

/** Only released session cues reach this point. An inactive playback or another conversation stays quiet. */
internal fun Cue.proofFeedback(
    thread: OpContext.InThread,
    visible: Boolean,
    emit: (String) -> Unit,
) {
    if (context != thread || !visible) return
    when (id) {
        "proof.confirm" -> {
            emit("ui.right")
            emit("confirm")
        }

        "proof.reject" -> {
            emit("reject")
        }
    }
}
