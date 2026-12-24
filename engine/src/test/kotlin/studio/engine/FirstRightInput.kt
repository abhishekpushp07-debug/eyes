package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.PagePart

internal const val INPUT_LIMIT = 1_000

internal fun firstRightInput(
    pack: EpisodePack,
    block: Block,
): Input? =
    when (block) {
        Block.NeedsSend -> {
            Input.Send
        }

        is Block.NeedsChoice -> {
            val options = pack.interactions[block.interaction].options
            val right = options.indexOfFirst { it.result == ChoiceResult.RIGHT }
            check(right in options.indices) { "Fixture has no right option" }
            Input.Choose(block.interaction, right)
        }

        is Block.NeedsPage -> {
            fill(pack, block.page)
        }

        Block.Ended, Block.Faulted -> {
            null
        }
    }

/** Always settle optional actions and their pin offers before progressing to a bound proof. */
internal fun firstRightInput(
    pack: EpisodePack,
    step: Step,
): Input? {
    val world = step.world
    if (world.status != Status.RUNNING) return null
    val pending = world.pending
    pending.offers.keys
        .firstOrNull()
        ?.let { return Input.PinIt(it) }
    val interaction = pending.optional.firstOrNull() ?: (step.block as? Block.NeedsChoice)?.interaction
    if (interaction == null) return firstRightInput(pack, step.block)
    val options = pack.interactions[interaction].options
    val available = options.indices.filterNot { it in pending.attempt(interaction).tried }
    val option =
        available.firstOrNull { options[it].result == ChoiceResult.RIGHT }
            ?: available.firstOrNull { options[it].result == ChoiceResult.PARTIAL }
            ?: error("No available non-wrong option for interaction $interaction")
    return Input.Choose(interaction, option)
}

internal fun playFirstRight(
    pack: EpisodePack,
    start: World,
): Step {
    var step = CheckedVm.run(pack, start)
    repeat(INPUT_LIMIT) {
        val input = firstRightInput(pack, step) ?: return step
        step = checkNotNull(CheckedVm.apply(pack, step.world, input).getOrNull()) { "First-right input was rejected" }
    }
    error("First-right fixture exceeded the input limit")
}

internal fun validStep(
    pack: EpisodePack,
    world: World,
    input: Input,
): Step = checkNotNull(CheckedVm.apply(pack, world, input).getOrNull()) { "Fixture input was rejected" }

internal fun randomPlay(
    pack: EpisodePack,
    start: World,
    seed: Long,
    observe: (Step) -> Unit = {},
): List<Input> {
    var state = CheckedVm.run(pack, start)
    var rng = Rng(seed).fork("engine-test-inputs")
    val inputs = mutableListOf<Input>()
    observe(state)
    repeat(INPUT_LIMIT) {
        if (state.world.status == Status.ENDED) return inputs
        check(state.world.status == Status.RUNNING) { "The fixture faulted during play" }
        val next = rng.shuffled(candidates(pack, state))
        rng = next.second
        val accepted =
            next.first.firstNotNullOfOrNull { input ->
                CheckedVm.apply(pack, state.world, input).getOrNull()?.let { input to it }
            } ?: error("The fixture has no valid input")
        inputs.add(accepted.first)
        state = accepted.second
        observe(state)
    }
    error("The fixture exceeded the input limit")
}

private fun candidates(
    pack: EpisodePack,
    step: Step,
): List<Input> {
    val pending = step.world.pending
    if (pending.offers.isNotEmpty()) return pending.offers.keys.map { Input.PinIt(it) }
    val question = pending.optional.firstOrNull() ?: (step.block as? Block.NeedsChoice)?.interaction
    if (question == null) return listOfNotNull(firstRightInput(pack, step.block))
    return pack.interactions[question].options.indices.map { Input.Choose(question, it) }
}

private fun fill(
    pack: EpisodePack,
    page: Int,
): Input.Fill {
    val definition = pack.pages[page]
    val answers = definition.lines.flatten().filterIsInstance<PagePart.Blank>()
    val values =
        answers.map { blank ->
            val index = definition.bank.indexOf(blank.answer)
            check(index in definition.bank.indices) { "Fixture answer is missing from the bank" }
            index
        }
    return Input.Fill(page, values)
}
