package studio.apps.chat.proof

internal enum class ProofMode { None, Subtle, Explicit }

internal data class ProofStrip(
    val glyph: Boolean,
    val strip: Boolean,
    val options: Boolean,
) {
    companion object {
        private const val IDLE_MS = 25_000L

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
