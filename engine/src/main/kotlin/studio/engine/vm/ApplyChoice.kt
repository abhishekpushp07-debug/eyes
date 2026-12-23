package studio.engine.vm

import studio.engine.world.outcome
import studio.engine.world.use
import studio.kernel.PinId
import studio.script.model.ir.Anchor
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

internal fun Execution.pick(
    input: Input.Choose,
    presented: PinId? = null,
): String? {
    val index = input.interaction
    val def = open(index) ?: return "Interaction is not open"
    val option = def.options.getOrNull(input.option) ?: return "Option index is out of range"
    val used = world.pending.attempt(index).tried
    if (input.option in used) return "Option has already been used"
    val proof = def.present == Presentation.PROOF
    if (proof && !useProof(index, option, presented)) return "The required proof is not held"
    attempt(index, input.option, presented)
    if (def.resolve == Resolution.COMMIT) {
        answer(index, input.option, retry = false)
        recordInput(
            input,
            option.result,
            proof,
            toolMiss =
                def.present == Presentation.TOOL && option.result == ChoiceResult.WRONG,
        )
        return null
    }
    choose(index, option, input.option)
    val retry = retry(def, option.result)
    val cursor = world.cursor.outcome(pack, index, input.option)
    if (retry) {
        val pending = world.pending
        val record = pending.attempt(index).copy(state = studio.engine.world.AttemptState.OPEN, settled = null)
        world =
            world.copy(
                pending = pending.update(index, record).copy(interaction = index),
                cursor = cursor.copy(pc = world.cursor.pc),
            )
        emits.add(Emit.Opened(index))
    } else {
        world = world.copy(cursor = cursor)
    }
    val miss = def.present == Presentation.TOOL && option.result == ChoiceResult.WRONG
    recordInput(input, option.result, proof, toolMiss = miss)
    return null
}

private fun Execution.useProof(
    index: Int,
    option: OptionDef,
    presented: PinId?,
): Boolean {
    if (option.pins.isEmpty()) return true
    val pin = presented ?: option.pins.firstOrNull { it in world.inventory } ?: return false
    world = world.copy(inventory = world.inventory.use(pin, index, option.result))
    return true
}

private fun Execution.retry(
    def: InteractionDef,
    result: ChoiceResult,
): Boolean =
    result != ChoiceResult.RIGHT &&
        when (def.resolve) {
            Resolution.RETRY -> true
            Resolution.PATIENCE -> spendPatience(def)
            Resolution.COMMIT, Resolution.OPTIONAL -> false
        }

private fun Execution.spendPatience(def: InteractionDef): Boolean {
    val thread =
        when (val anchor = def.anchor) {
            is Anchor.ByText -> anchor.thread
            is Anchor.LastFromContact -> anchor.thread
            null -> (world.context as? OpContext.InThread)?.id
        }
    val members = world.threads[thread ?: return true]?.members ?: return true
    val contact = members.filterNot { it == world.player }.minByOrNull { it.value } ?: return true
    val left = (world.patience[contact] ?: world.proof.patience).dec().coerceAtLeast(NONE)
    world = world.copy(patience = world.patience.putting(contact, left))
    emits.add(Emit.PatienceChanged(contact, left))
    return left > NONE
}

internal fun Execution.present(input: Input.Present): String? {
    val index = input.interaction
    val def = open(index) ?: return "Interaction is not open"
    if (def.present != Presentation.PROOF) return "No proof is requested"
    if (input.pin !in world.inventory) return "Pin is not held"
    val option = def.options.indexOfFirst { input.pin in it.pins }
    if (option in def.options.indices) return pick(Input.Choose(index, option), input.pin)
    world = world.copy(inventory = world.inventory.use(input.pin, index, ChoiceResult.WRONG))
    recordInput(input, ChoiceResult.WRONG, proof = true, unlisted = true)
    if (world.proof.unlistedCostsPatience && !spendPatience(def)) {
        close(index, CloseReason.EXPIRED)
        advance()
    }
    return null
}

internal fun Execution.act(target: Int): String? {
    val pending = world.pending
    val open = listOfNotNull(pending.interaction) + pending.optional
    val index = open.firstOrNull { pack.interactions.getOrNull(it)?.present == Presentation.ACTION }
    return if (index == null) "No action is open" else submit(index, target)
}

internal fun Execution.submit(
    index: Int,
    target: Int,
): String? {
    val def = open(index) ?: return "Interaction is not open"
    if (def.present != Presentation.TOOL && def.present != Presentation.ACTION) return "No target is requested"
    var relative = target
    for ((option, entry) in def.options.withIndex()) {
        if (relative in entry.targets.indices) return pick(Input.Choose(index, option))
        relative -= entry.targets.size
    }
    return "Target index is out of range"
}

private const val NONE = 0
