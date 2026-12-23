package studio.script.compiler.bind

import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.script.compiler.ast.Item
import studio.script.model.PacingProfile

public data class StagingBinding(
    val item: Item,
    val block: BindingBlock,
) {
    public val cue: String? get() = block["cue"]
    public val ambient: String? get() = block["ambient"]
    public val hold: Double? get() = block["hold"]?.toDoubleOrNull()
    public val pause: Double? get() = block["pause"]?.toDoubleOrNull()
    public val tension: Double? get() = block["tension"]?.toDoubleOrNull()
    public val typing: String? get() = block["typing"]

    public companion object {
        private const val MAX_HOLD = 12.0
        private const val MS = 1000.0

        public fun read(
            anchors: Anchors,
            block: BindingBlock,
            pacing: PacingProfile = PacingProfile(),
        ): Outcome<StagingBinding> {
            val item = anchors.at(block["at"].orEmpty(), block.ref)
            val resolved = item.getOrNull() ?: return Outcome.Err(item.problemsOrEmpty())
            val value = StagingBinding(resolved, block)
            if ((value.hold ?: 0.0) > MAX_HOLD) {
                val error = invalid(block.ref, "Reduce hold to 12 seconds or less", ProblemCode.BIND_HOLD_TOO_LONG)
                return Outcome.Err(listOf(error))
            }
            val limits =
                mapOf(
                    "hold" to 0.0..MAX_HOLD,
                    "pause" to 0.0..(pacing.silenceMs / MS),
                    "tension" to 0.0..1.0,
                    "typing" to (pacing.minTypingMs / MS)..(pacing.maxTypingMs / MS),
                )
            for ((key, range) in limits) {
                val raw = block[key] ?: continue
                if (key == "typing" && raw == "none") continue
                if ((raw.toDoubleOrNull() ?: Double.NaN) !in range) {
                    return Outcome.Err(listOf(invalid(block.ref, "Check $key against the pacing profile")))
                }
            }
            return Outcome.Ok(value)
        }
    }
}
