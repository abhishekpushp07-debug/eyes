package studio.apps.chat.proof

import studio.script.model.ProofRules

internal typealias ProofMode = ProofRules.Hint

internal data class ProofStrip(
    val glyph: Boolean,
    val strip: Boolean,
    val options: Boolean,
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
            val strip = open && mode == ProofMode.Subtle && idleMs >= IDLE_MS
            return ProofStrip(glyph, strip, allowsOptions && (glyph || strip))
        }
    }
}
