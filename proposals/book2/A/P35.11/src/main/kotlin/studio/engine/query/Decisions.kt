package studio.engine.query

import studio.engine.session.SeasonFlow
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.world.AttemptState
import studio.engine.world.EpisodeKey
import studio.engine.world.InteractionRecord
import studio.kernel.Lexicon
import studio.kernel.StoryInstant
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

public data class Decision(
    val prompt: String,
    val chosen: String,
    val at: StoryInstant,
    val byTimeout: Boolean,
)

/** Engine-only input from a complete replay against the original edition. One pre-input clock per accepted input. */
internal class DecisionReplay(
    val source: SeasonFlow.Stored,
    val key: EpisodeKey,
    val consumedCodes: Int,
    val ended: Boolean,
    val attempts: List<InteractionRecord>,
    val journal: Journal,
    val clocks: List<StoryInstant?>,
    val interactions: List<InteractionDef>,
    val listed: Set<Int>,
    val lexicon: Lexicon,
    val deadlines: Map<Int, Int?>,
)

/** Return no partial history if the selected result, replay and displayed pack disagree. */
internal fun SeasonFlow.Checkpoint.decisions(
    episode: EpisodeKey,
    replay: (SeasonFlow.Stored) -> DecisionReplay?,
): List<Decision> {
    if (episode.episode !in 1..results.size || current?.key == episode) return emptyList()
    val stored = results[episode.episode - 1]
    if (stored.key != episode) return emptyList()
    val route = replay(stored) ?: return emptyList()
    if (route.source !== stored || route.key != episode || !route.ended) return emptyList()
    if (route.consumedCodes != stored.result.replay.codes.size || route.attempts != stored.result.attempts) {
        return emptyList()
    }
    val inputs = route.journal.inputs
    if (inputs.size != route.clocks.size || inputs.size > route.consumedCodes) return emptyList()
    if (inputs.count { it is Input.Timeout } > route.consumedCodes - inputs.size) return emptyList()
    val remaining = route.attempts.associateByTo(mutableMapOf()) { it.index }
    if (remaining.size != route.attempts.size) return emptyList()
    for ((index, attempt) in remaining) {
        if (route.interactions.getOrNull(index)?.present != attempt.presentation) return emptyList()
    }
    remaining.keys.retainAll(route.listed)
    remaining.keys.removeAll { !route.interactions[it].isQuestion() }

    return buildList {
        // Attempts are sorted by interaction index. Only journal order preserves the player's route.
        for ((position, input) in inputs.withIndex()) {
            val index = when (input) {
                is Input.Choose -> input.interaction
                is Input.Timeout -> input.interaction
                else -> continue
            }
            val question = route.interactions.getOrNull(index) ?: return emptyList()
            if (index !in route.listed || !question.isQuestion()) continue
            val attempt = remaining.remove(index) ?: return emptyList()
            val at = route.clocks[position] ?: return emptyList()
            if (isNotEmpty() && at < last().at) return emptyList()
            val chosen = when (input) {
                is Input.Choose -> {
                    if (attempt.state != AttemptState.RESOLVED || attempt.settled != input.option) return emptyList()
                    question.options.getOrNull(input.option)?.label
                }
                else -> {
                    // A deadline with an automatic option closes as RESOLVED. Never read its label.
                    if (index !in route.deadlines || route.deadlines[index] != attempt.settled) return emptyList()
                    val valid = when (attempt.state) {
                        AttemptState.TIMED_OUT -> attempt.settled == null
                        AttemptState.RESOLVED -> attempt.settled in question.options.indices
                        else -> false
                    }
                    if (!valid) return emptyList()
                    route.lexicon.snapshot()["decision.timeout"]
                }
            }
            if (question.prompt.isBlank() || chosen.isNullOrBlank()) return emptyList()
            add(Decision(question.prompt, chosen, at, input is Input.Timeout))
        }
        if (remaining.isNotEmpty()) return emptyList()
    }
}

private fun InteractionDef.isQuestion(): Boolean =
    resolve == Resolution.COMMIT && when (present) {
        Presentation.CARD, Presentation.REPLY, Presentation.DIALOG -> true
        Presentation.PROOF, Presentation.TOOL, Presentation.ACTION -> false
    }
