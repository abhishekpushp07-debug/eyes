package studio.engine.vm

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.MAX_OPS_PER_INPUT
import studio.engine.query.InHand
import studio.engine.world.Status
import studio.engine.world.World
import studio.engine.world.advance
import studio.engine.world.current
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack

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
    /** What the player has in hand when everything up to here has come to him, by the rules of the phone. */
    public interface Hand {
        public fun after(step: Step): Hand

        /** The line he hands in for these words: the first one that says them and can be read now. */
        public fun sequence(message: Target.Message): Int?

        /** The same for several at once, a line of its own for each of them. */
        public fun sequences(messages: List<Target.Message>): PersistentMap<Target, Int>

        /**
         * Whether all of [target] is in his hands, or among the [offered] papers or in the files behind one of them. True as well for what
         * no phone keeps, such as words he types or a time he sets.
         */
        public fun holds(
            target: Target,
            offered: Set<PinId> = emptySet(),
        ): Boolean
    }

    /** At the first moment of an evening. What he had open when [before] ended is open still, as long as the season lasts. */
    public fun hand(
        title: TitlePack,
        pack: EpisodePack,
        start: World,
        before: Hand? = null,
    ): Hand = InHand(title, pack, start, before as? InHand)

    public fun run(
        pack: EpisodePack,
        world: World,
    ): Step {
        val execution = Execution(pack, world)
        execution.runRecorded()
        return execution.snapshot()
    }

    public fun apply(
        pack: EpisodePack,
        world: World,
        input: Input,
    ): Outcome<Step> {
        if (world.status != Status.RUNNING) return invalid("Episode is no longer running")
        return applyNow(pack, world, input)
    }

    /** For the session, which can add a bookmark while the ending is still playing. */
    internal fun applyNow(
        pack: EpisodePack,
        world: World,
        input: Input,
    ): Outcome<Step> {
        Execution(pack, world).refusal(input)?.let { return invalid(it) }
        val execution = Execution(pack, world).apply { recorded = false }
        return execution.runRecorded(input) ?: Outcome.Ok(execution.snapshot())
    }

    /** For a journal. What was accepted once is not judged again. */
    internal fun applyRecorded(
        pack: EpisodePack,
        world: World,
        input: Input,
    ): Outcome<Step> {
        val execution = Execution(pack, world)
        return execution.runRecorded(input) ?: Outcome.Ok(execution.snapshot())
    }
}

private fun invalid(reason: String): Outcome.Err =
    Outcome.Err(listOf(Problem(ProblemCode.ENGINE_INPUT_INVALID, Severity.ERROR, reason)))

internal fun World.endingBookmark(input: Input): Boolean =
    status == Status.ENDED && (input is Input.SavePin || input is Input.DropPin)

/** The opening has no input. A rejected entry never replaces the preceding execution. */
internal fun Execution.runRecorded(input: Input? = null): Outcome.Err? {
    if (input != null && world.status != Status.RUNNING && !world.endingBookmark(input)) {
        return invalid("Episode is no longer running")
    }
    try {
        if (input != null) accept(input)?.let { return invalid(it) }
        drive()
    } catch (_: RuntimeException) {
        contentFault()
    }
    return null
}

internal fun Execution.snapshot(): Step =
    Step(world, emits.toPersistentList(), block ?: Block.Faulted, visited.toPersistentList())

/** Advance to the next input boundary, whether the caller needs a published Step or only the final world. */
internal fun Execution.drive() {
    var remaining = MAX_OPS_PER_INPUT - deliveredAfterSend
    deliveredAfterSend = NO_DELIVERIES
    while (block == null) {
        block = waiting()
        if (block != null) break
        if (remaining <= NONE) {
            fault(ProblemCode.ENGINE_RUNAWAY, "Instruction budget exceeded")
            break
        }
        val lines = if (!groupDeliveries) NONE else historyLines(remaining, sent = null)
        if (lines == NONE) {
            executeNext()
            remaining--
        } else {
            remaining -= lines
        }
    }
}

private fun Execution.waiting(): Block? {
    if (world.status == Status.ENDED) return Block.Ended
    if (world.status == Status.FAULTED) return Block.Faulted
    if (world.cursor.frame != null) return null
    exhaustedProof?.let { index ->
        exhaust(index, checkNotNull(world.pending.attempt(index).anchor))
        exhaustedProof = null
    }
    resumeContext?.let {
        world = world.copy(context = it)
        resumeContext = null
    }
    expire()
    return pendingBlock()
}

private fun Execution.pendingBlock(): Block? {
    val interaction = world.pending.interaction
    val page = world.pending.page
    if ((interaction != null && interaction !in pack.interactions.indices) ||
        (page != null && page !in pack.pages.indices)
    ) {
        fault(ProblemCode.ENGINE_OP_INVALID, "Pending item is outside the compiled table")
        return Block.Faulted
    }
    return interaction?.let { Block.NeedsChoice(it) } ?: page?.let { Block.NeedsPage(it) }
}

private fun Execution.executeNext() {
    val op = world.cursor.current(pack)
    if (op == null) {
        fault(ProblemCode.ENGINE_OP_INVALID, "No instruction at cursor or missing ending lock")
        return
    }
    if (op is Op.Say && !knownSpeaker(op)) {
        fault(ProblemCode.ENGINE_OP_INVALID, "Compiled speaker is absent from the cast")
        return
    }
    if (world.cursor.frame == null) {
        if (waitsForSend(op)) {
            block = Block.NeedsSend
            return
        }
        story?.play(world.cursor.pc)
        if (publish) visited.add(world.cursor.pc)
    } else if (!outcomeAllowed(op)) {
        fault(ProblemCode.ENGINE_OP_INVALID, "Instruction is invalid in an outcome")
        return
    }
    origin = world.cursor.pc.takeIf { world.cursor.frame == null }
    execute(op)
}

private fun outcomeAllowed(op: Op) = op is Op.Say || op is Op.Sys || op is Op.Narrate || op is Op.Hold

internal fun Execution.advance() {
    world = world.copy(cursor = world.cursor.advance(pack))
}

internal fun Execution.fault(
    code: ProblemCode,
    message: String,
) = raiseFault(code, message)

private const val NONE = 0
