package studio.engine.vm

import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.engine.world.drop
import studio.engine.world.save
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Resolution

// Keep all twelve sealed input types visible in one exhaustive dispatch.
@Suppress("CyclomaticComplexMethod")
internal fun Execution.accept(input: Input): String? {
    val issue =
        when (input) {
            is Input.Choose -> return pick(input)
            is Input.Present -> return present(input)
            is Input.Submit -> return submit(input.interaction, input.target)
            is Input.Act -> return act(input.target)
            Input.Send -> send()
            is Input.PinIt -> acceptPin(input.pin)
            is Input.Fill -> fill(input)
            is Input.SavePin -> save(input)
            is Input.DropPin -> drop(input)
            is Input.Hint -> hint(input.interaction)
            is Input.Dismiss -> dismiss(input.interaction, CloseReason.DISMISSED)
            is Input.Timeout -> dismiss(input.interaction, CloseReason.EXPIRED)
        }
    if (issue == null) recordInput(input)
    return issue
}

internal fun Execution.open(index: Int): InteractionDef? {
    val pending = world.pending
    if (index != pending.interaction && index !in pending.optional) return null
    return pack.interactions.getOrNull(index)
}

private fun Execution.hint(index: Int): String? =
    if (open(index) == null) "Interaction is not open for a hint" else null

private fun Execution.dismiss(
    index: Int,
    reason: CloseReason,
): String? {
    val def = open(index) ?: return "Interaction is not open"
    if (def.resolve != Resolution.OPTIONAL && def.resolve != Resolution.PATIENCE) return "An answer is required"
    val blocking = world.pending.interaction == index
    close(index, reason)
    if (blocking) advance()
    return null
}

private fun Execution.save(input: Input.SavePin): String? {
    val items = world.threads[input.thread]?.items ?: return "Unknown thread"
    if (items.none { it.seq == input.seq && it is Item.Bubble }) return "Message does not exist"
    val inventory = world.inventory
    if (PlayerPin(input.thread, input.seq) in inventory.playerPins) return "Message is already saved"
    world = world.copy(inventory = inventory.save(input.thread, input.seq))
    return null
}

private fun Execution.drop(input: Input.DropPin): String? {
    val inventory = world.inventory
    if (PlayerPin(input.thread, input.seq) !in inventory.playerPins) return "Message is not saved"
    world = world.copy(inventory = inventory.drop(input.thread, input.seq))
    return null
}

internal fun Execution.recordInput(
    input: Input,
    outcome: ChoiceResult? = null,
    proof: Boolean = false,
    unlisted: Boolean = false,
    toolMiss: Boolean = false,
) {
    val stats = world.stats
    val interaction =
        when (input) {
            is Input.Choose -> input.interaction
            is Input.Present -> input.interaction
            else -> null
        }
    val attempts = stats.attempts
    val next =
        stats.copy(
            inputs = stats.inputs.inc(),
            sends = stats.sends + (input == Input.Send).counted(),
            choices = stats.choices + (interaction != null).counted(),
            wrong = stats.wrong + (outcome == ChoiceResult.WRONG).counted(),
            proofsRight = stats.proofsRight + (proof && outcome == ChoiceResult.RIGHT).counted(),
            proofsPartial = stats.proofsPartial + (proof && outcome == ChoiceResult.PARTIAL).counted(),
            proofsWrong = stats.proofsWrong + (proof && outcome == ChoiceResult.WRONG).counted(),
            unlistedPins = stats.unlistedPins + unlisted.counted(),
            toolMisses = stats.toolMisses + toolMiss.counted(),
            hints = stats.hints + (input is Input.Hint).counted(),
            attempts = interaction?.let { attempts.putting(it, attempts[it]?.inc() ?: ONE) } ?: attempts,
        )
    world = world.copy(stats = next)
}

private fun Boolean.counted(): Int = if (this) ONE else NONE

private const val ONE = 1
private const val NONE = 0
