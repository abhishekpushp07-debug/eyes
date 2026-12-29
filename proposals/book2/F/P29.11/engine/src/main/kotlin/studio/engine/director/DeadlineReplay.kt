package studio.engine.director

import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.kernel.StoryInstant
import studio.script.model.ir.EpisodePack

/** The single writer commits the step and journal together with the cleared wait. */
internal data class DeadlineTurn(val step: Step, val journal: Journal)

/** Run the VM on a private candidate. A rejected input, ignored action or fault cannot consume the wait. */
internal fun RevealedWorld.applyDeadline(
    pack: EpisodePack,
    journal: Journal,
    save: DeadlineSave,
    at: StoryInstant?,
    input: Input,
): DeadlineTurn? {
    val before = beforeDeadlineInput(save.wait ?: return null, at, input) ?: return null
    val step = Vm.apply(pack, before, input).getOrNull() ?: return null
    if (step.block == Block.Faulted || step.world === before) return null
    return DeadlineTurn(step, journal.append(input, before, step))
}

/** Resume from a trusted pre-input checkpoint. The journal retains Timeout even for a bound option. */
internal fun RevealedWorld.replayDeadline(
    pack: EpisodePack,
    prefix: Journal,
    recorded: Journal,
    save: DeadlineSave,
    occurrence: Long,
    position: Int,
): DeadlineTurn? {
    if (save.occurrence != occurrence || position != prefix.inputs.size) return null
    val input = recorded.inputs.getOrNull(position) ?: return null
    if (recorded.inputs.subList(0, position) != prefix.inputs) return null
    val at = if (input is Input.Timeout) save.wait?.closesAt else null
    return applyDeadline(pack, prefix, save, at, input)
}
