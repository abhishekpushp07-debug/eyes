package studio.engine.vm

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.MAX_OPS_PER_INPUT
import studio.engine.world.EngineFault
import studio.engine.world.Status
import studio.engine.world.World
import studio.engine.world.advance
import studio.engine.world.current
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op

public sealed interface Block {
    public data object NeedsSend : Block

    public data class NeedsChoice(
        val interaction: Int,
    ) : Block

    public data class NeedsPage(
        val page: Int,
    ) : Block

    public data object Ended : Block

    public data object Faulted : Block
}

/** Main op indices appear once on execution. A waiting send is recorded only when accepted. */
public data class Step(
    val world: World,
    val emits: PersistentList<Emit>,
    val block: Block,
    val visited: PersistentList<Int> = persistentListOf(),
) {
    public val lastGood: World? get() = world.lastGood
}

public object Vm {
    public fun run(
        pack: EpisodePack,
        world: World,
    ): Step = Execution(pack, world).finish()

    public fun apply(
        pack: EpisodePack,
        world: World,
        input: Input,
    ): Outcome<Step> {
        if (world.status != Status.RUNNING) return invalid("Episode is no longer running")
        val execution = Execution(pack, world)
        val issue = execution.accept(input)
        if (issue != null) return invalid(issue)
        return Outcome.Ok(execution.finish())
    }

    private fun invalid(reason: String): Outcome.Err =
        Outcome.Err(listOf(Problem(ProblemCode.ENGINE_INPUT_INVALID, Severity.ERROR, reason)))
}

internal fun Execution.finish(): Step {
    var remaining = MAX_OPS_PER_INPUT
    while (block == null) {
        block = waiting()
        if (block != null) break
        if (remaining-- <= NONE) {
            fault(ProblemCode.ENGINE_RUNAWAY, "Instruction budget exceeded")
        } else {
            executeNext()
        }
    }
    return Step(world, emits.toPersistentList(), block ?: Block.Faulted, visited.toPersistentList())
}

private fun Execution.waiting(): Block? {
    if (world.status == Status.ENDED) return Block.Ended
    if (world.status == Status.FAULTED) return Block.Faulted
    if (world.cursor.frame != null) return null
    expireOffers()
    expireOptional()
    world.pending.interaction?.let { return Block.NeedsChoice(it) }
    world.pending.page?.let { return Block.NeedsPage(it) }
    return null
}

private fun Execution.executeNext() {
    val op = world.cursor.current(pack)
    if (op == null) {
        fault(ProblemCode.ENGINE_OP_INVALID, "No instruction at cursor or missing ending lock")
        return
    }
    if (world.cursor.frame == null) {
        if (op is Op.Say && op.from == world.player) {
            block = Block.NeedsSend
            return
        }
        visited.add(world.cursor.pc)
    } else if (!outcomeAllowed(op)) {
        fault(ProblemCode.ENGINE_OP_INVALID, "Instruction is invalid in an outcome")
        return
    }
    execute(op)
}

private fun outcomeAllowed(op: Op) = op is Op.Say || op is Op.Sys || op is Op.Narrate || op is Op.Hold

internal fun Execution.advance() {
    world = world.copy(cursor = world.cursor.advance(pack))
}

internal fun Execution.fault(
    code: ProblemCode,
    message: String,
) {
    val fault = EngineFault(code, world.cursor.pc, message)
    world = world.copy(status = Status.FAULTED, fault = fault, lastGood = start)
    emits.add(Emit.Faulted(fault))
    block = Block.Faulted
}

private const val NONE = 0
