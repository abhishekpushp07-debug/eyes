package studio.apps.chat.proof

import studio.script.model.ProofRules

internal typealias ProofMode = ProofRules.Hint

internal data class ProofStrip(
    val glyph: Boolean,
    val strip: Boolean,
    val options: Boolean,
    val leave: Boolean,
) {
    companion object {
        const val IDLE_MS = 25_000L

        fun project(
            open: Boolean,
            idleMs: Long,
            allowsOptions: Boolean,
            mode: ProofMode = ProofMode.Subtle,
        ): ProofStrip {
            val glyph = open && mode == ProofMode.Explicit
            val waited = open && idleMs >= IDLE_MS
            val strip = waited && mode == ProofMode.Subtle
            // A title may keep quiet about a proof. It may not keep the player before it.
            return ProofStrip(glyph, strip, allowsOptions && (glyph || strip), glyph || waited)
        }
    }
}
