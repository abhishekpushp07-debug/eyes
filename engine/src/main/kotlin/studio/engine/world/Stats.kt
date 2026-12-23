package studio.engine.world

import studio.engine.vm.Input
import studio.script.model.ir.ChoiceResult

internal data class InputResult(
    val choice: ChoiceResult? = null,
    val proof: Boolean = false,
    val unlisted: Boolean = false,
    val toolMiss: Boolean = false,
)

/** Account for each accepted input once, before delivering its outcome. */
internal fun Stats.recordInput(
    input: Input,
    pinCount: Int,
    result: InputResult,
): Stats {
    val choice = interaction(input)
    val updated = choice?.let { attempts.putting(it, attempts[it]?.inc() ?: ONE) } ?: attempts
    return copy(
        inputs = inputs.inc(),
        sends = sends + (input == Input.Send).increment(),
        choices = choices + (choice != null).increment(),
        wrong = wrong + (result.choice == ChoiceResult.WRONG).increment(),
        proofsRight = proofsRight + (result.proof && result.choice == ChoiceResult.RIGHT).increment(),
        proofsPartial = proofsPartial + (result.proof && result.choice == ChoiceResult.PARTIAL).increment(),
        proofsWrong = proofsWrong + (result.proof && result.choice == ChoiceResult.WRONG).increment(),
        unlistedPins = unlistedPins + result.unlisted.increment(),
        toolMisses = toolMisses + result.toolMiss.increment(),
        hints = hints + (input is Input.Hint).increment(),
        pinsHeld = pinCount,
        attempts = updated,
    )
}

private fun interaction(input: Input): Int? =
    when (input) {
        is Input.Choose -> input.interaction
        is Input.Present -> input.interaction
        is Input.Submit -> input.interaction
        else -> null
    }

private fun Boolean.increment(): Int = if (this) ONE else NONE

private const val ONE = 1
private const val NONE = 0
