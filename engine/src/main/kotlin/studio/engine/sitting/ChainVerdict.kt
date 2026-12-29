package studio.engine.sitting

/** Whether proofs can carry a claim, and if not, the reason the bench gives. */
public sealed interface ChainVerdict {
    public data object Stands : ChainVerdict

    /** Two proofs, by their places in the row, that are one [voice] speaking twice. Without a name it is only one hand. */
    public data class SameVoice(
        val first: Int,
        val second: Int,
        val voice: String? = null,
    ) : ChainVerdict

    /** Every proof has its own voice, but [missing] more are needed. */
    public data class TooFew(
        val missing: Int,
    ) : ChainVerdict

    public companion object {
        /** A repeated voice is named before a missing proof: that is the mistake the player can see on his own table. */
        public fun of(
            voices: List<String>,
            needed: Int,
        ): ChainVerdict {
            val first = mutableMapOf<String, Int>()
            for ((place, voice) in voices.withIndex()) {
                first.put(voice, place)?.let { return SameVoice(it, place) }
            }
            return if (voices.size < needed) TooFew(needed - voices.size) else Stands
        }
    }
}
