package studio.engine.world

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.serialization.Serializable
import studio.engine.save.SavedMap
import studio.engine.vm.Input
import studio.script.model.ir.ChoiceResult

@Suppress("LongParameterList")
@Serializable
public data class Stats(
    val inputs: Int = 0,
    val sends: Int = 0,
    val choices: Int = 0,
    val wrong: Int = 0,
    val proofsRight: Int = 0,
    val proofsPartial: Int = 0,
    val proofsWrong: Int = 0,
    val unlistedPins: Int = 0,
    val toolMisses: Int = 0,
    val hints: Int = 0,
    val pinsHeld: Int = 0,
    @Serializable(with = SavedMap::class)
    val attempts: PersistentMap<Int, Int> = persistentMapOf(),
)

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
