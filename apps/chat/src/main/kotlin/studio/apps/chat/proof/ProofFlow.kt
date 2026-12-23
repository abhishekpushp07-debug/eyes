package studio.apps.chat.proof

/** One flow per conversation. The host supplies current inventory and active interaction on every transition. */
internal data class ProofAnchor(
    val interaction: String,
    val line: String,
)

internal sealed interface ProofStage {
    data object Idle : ProofStage

    data class Preview(
        val line: String,
    ) : ProofStage

    data class Picking(
        val quote: String,
        val proof: ProofAnchor,
    ) : ProofStage

    data class Attached(
        val proof: ProofAnchor,
        val pin: String,
        val since: Long,
    ) : ProofStage
}

internal class ProofFlow {
    var stage: ProofStage = ProofStage.Idle
        private set

    fun swipe(
        line: String,
        proof: ProofAnchor?,
    ) {
        if (stage is ProofStage.Attached) return
        stage = if (proof == null) ProofStage.Preview(line) else ProofStage.Picking(line, proof)
    }

    fun dismiss() {
        if (stage !is ProofStage.Attached) stage = ProofStage.Idle
    }

    fun select(
        pin: String,
        proof: ProofAnchor?,
        allowed: Set<String>,
        nowMs: Long,
        explain: () -> Unit,
    ) {
        val picking = stage as? ProofStage.Picking ?: return
        if (pin !in allowed) return
        stage = ProofStage.Idle
        if (picking.proof != proof) return
        if (picking.quote != picking.proof.line) {
            explain()
            return
        }
        stage = ProofStage.Attached(picking.proof, pin, nowMs)
    }

    fun advance(
        nowMs: Long,
        proof: ProofAnchor?,
        allowed: Set<String>,
        present: (String, String) -> Unit,
    ) {
        val attachment = stage as? ProofStage.Attached ?: return
        if (attachment.proof != proof || attachment.pin !in allowed) {
            stage = ProofStage.Idle
            return
        }
        if (nowMs < attachment.since || nowMs - attachment.since < SEND_MS) return
        stage = ProofStage.Idle
        present(attachment.proof.interaction, attachment.pin)
    }

    companion object {
        const val SEND_MS = 250L
    }
}
