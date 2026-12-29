package studio.script.compiler.sem

import studio.kernel.ContactId
import studio.script.compiler.bind.DeliverBinding.Step
import studio.script.compiler.resolve.Context
import studio.script.model.Cast

/** Sparse decisions keyed by the one-based beat of a single selected outcome. */
internal class HeardSpeech(private val cast: Cast, private val beats: Beats) {
    sealed interface Decision
    data class Heard(val speaker: ContactId, val text: String, val tail: String) : Decision
    data class Delivered(val route: Step.Incoming) : Decision
    object NeedsReview : Decision

    // Keep P05.04 in charge of membership, group policy, observed aliases and continuation state.
    fun review(steps: List<Step>, context: Context): Map<Int, Decision> = buildMap {
        for (step in steps) {
            when (step) {
                is Step.Incoming -> put(step.beat, Delivered(step))
                is Step.Here -> {
                    // P26.12 emits any residual tail at the same index as its incoming message.
                    if (containsKey(step.beat)) continue
                    val segment = beats.split(step.source, context).singleOrNull() ?: continue
                    if (segment.kind != "narration.foreign") continue
                    put(step.beat, classify(segment.text))
                }
            }
        }
    }

    private fun classify(source: String): Decision {
        val start = source.indexOf(": \"")
        if (start <= 0) return NeedsReview
        val speaker = cast.resolve(source.substring(0, start)) ?: return NeedsReview
        val end = source.indexOf('"', start + 3)
        if (end < 0) return NeedsReview
        return Heard(speaker.id, source.substring(start + 3, end), source.substring(end + 1).trimStart())
    }
}
