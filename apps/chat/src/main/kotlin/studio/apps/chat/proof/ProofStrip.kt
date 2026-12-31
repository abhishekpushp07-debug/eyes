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
            asked: Boolean = false,
        ): ProofStrip {
            val glyph = open && mode == ProofMode.Explicit
            val waited = open && mode == ProofMode.Subtle && idleMs >= IDLE_MS
            // Whoever is asked in so many words has his button. The quiet hint is for a lie that nobody mentions.
            return ProofStrip(glyph, waited && !asked, allowsOptions && (glyph || waited))
        }
    }
}
