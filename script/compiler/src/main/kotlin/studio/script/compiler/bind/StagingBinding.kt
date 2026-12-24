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
        private const val MIN = 0.0
        private const val PEAK = 1.0
        private const val MS = 1000.0

        public fun read(
            anchors: Anchors,
            block: BindingBlock,
            pacing: PacingProfile = PacingProfile(),
        ): Outcome<StagingBinding> {
            val item = anchors.at(block["at"].orEmpty(), block.ref)
            val resolved = item.getOrNull() ?: return Outcome.Err(item.problemsOrEmpty())
            if (block["lockKeeps"] != null && resolved !is Item.Message) {
                return Outcome.Err(listOf(invalid(block.ref, "Bind lockKeeps to a message")))
            }
            if (block["forwardedCount"] != null && resolved !is Item.Event) {
                return Outcome.Err(listOf(invalid(block.ref, "Bind forwardedCount to a narration event")))
            }
            val value = StagingBinding(resolved, block)
            if ((value.hold ?: MIN) > MAX_HOLD) {
                val error = invalid(block.ref, "Reduce hold to 12 seconds or less", ProblemCode.BIND_HOLD_TOO_LONG)
                return Outcome.Err(listOf(error))
            }
            val issue = validate(block, pacing)
            return if (issue == null) Outcome.Ok(value) else Outcome.Err(listOf(invalid(block.ref, issue)))
        }

        private fun validate(
            block: BindingBlock,
            pacing: PacingProfile,
        ): String? {
            val limits =
                mapOf(
                    "hold" to MIN..MAX_HOLD,
                    "pause" to MIN..(pacing.silenceMs / MS),
                    "tension" to MIN..PEAK,
                    "typing" to (pacing.minTypingMs / MS)..(pacing.maxTypingMs / MS),
                )
            for ((key, range) in limits) {
                val raw = block[key] ?: continue
                if (key == "typing" && raw == "none") continue
                if ((raw.toDoubleOrNull() ?: Double.NaN) !in range) {
                    return "Check $key against the pacing profile"
                }
            }
            return null
        }
    }
}
