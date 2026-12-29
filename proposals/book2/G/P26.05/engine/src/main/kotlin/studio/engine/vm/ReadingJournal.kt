package studio.engine.vm

import studio.engine.world.World
import studio.script.model.ir.EpisodePack

/**
 * Called only for a reading submission, before publishing the accepted step.
 * Null holds publication. Never fall back to appending the original, possibly nested, text.
 */
internal fun Journal.appendReading(
    pack: EpisodePack,
    before: World,
    input: Input,
    accepted: Step,
): Journal? {
    if (input !is Input.Submit && input !is Input.Act) return null
    if (before === accepted.world) return takeIf { accepted.emits.isEmpty() && accepted.visited.isEmpty() }
    var chosen: Input.Choose? = null
    for ((index, attempt) in accepted.world.pending.attempts) {
        val previous = before.pending.attempt(index).tried
        for (option in attempt.tried) {
            if (option in previous) continue
            if (chosen != null || index < 0 || option < 0) return null
            if (input is Input.Submit && input.interaction != index) return null
            chosen = Input.Choose(index, option)
        }
    }
    val reference = chosen ?: return null
    if (Vm.apply(pack, before, reference).getOrNull() != accepted) return null
    return append(reference)
}
