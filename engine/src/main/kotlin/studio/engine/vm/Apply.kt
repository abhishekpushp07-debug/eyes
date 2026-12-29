package studio.engine.vm

import studio.engine.field.give
import studio.engine.field.takesOrder
import studio.engine.world.InputResult
import studio.engine.world.recordInput
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef

// Keep all twelve sealed input types visible in one exhaustive dispatch.
@Suppress("CyclomaticComplexMethod")
internal fun Execution.accept(input: Input): String? {
    val issue =
        when (input) {
            is Input.Choose -> return pick(input)
            is Input.Present -> return present(input)
            is Input.Submit -> return if (pack.takesOrder(input)) give(input) else submit(input)
            is Input.Act -> return act(input.target)
            Input.Send -> send()
            is Input.PinIt -> acceptPin(input.pin)
            is Input.Fill -> fill(input)
            is Input.SavePin -> save(input)
            is Input.DropPin -> drop(input)
            is Input.Hint -> return hint(input)
            is Input.Dismiss -> dismiss(input.interaction)
            is Input.Timeout -> return timeout(input.interaction)
        }
    if (issue == null) {
        recordInput(input)
        if (world.endingBookmark(input)) world = world.copy(result = world.finish())
    }
    return issue
}

internal fun Execution.open(index: Int): InteractionDef? {
    val pending = world.pending
    if (index != pending.interaction && index !in pending.optional) return null
    return pack.interactions.getOrNull(index)
}

internal fun Execution.recordInput(
    input: Input,
    outcome: ChoiceResult? = null,
    proof: Boolean = false,
    unlisted: Boolean = false,
    toolMiss: Boolean = false,
) {
    val result = InputResult(outcome, proof, unlisted, toolMiss)
    world = world.copy(stats = world.stats.recordInput(input, world.inventory.pins.size, result))
}
