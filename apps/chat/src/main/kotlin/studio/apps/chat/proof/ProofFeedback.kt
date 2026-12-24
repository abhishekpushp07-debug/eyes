package studio.apps.chat.proof

/** The director releases a cue on the first visible reply. No option or hidden result enters the UI. */
internal object ProofFeedback {
    fun release(
        cue: String,
        emit: (String) -> Unit,
    ) {
        when (cue) {
            "proof.confirm" -> {
                emit("ui.right")
                emit("confirm")
            }

            "proof.reject" -> {
                emit("reject")
            }
        }
    }
}
