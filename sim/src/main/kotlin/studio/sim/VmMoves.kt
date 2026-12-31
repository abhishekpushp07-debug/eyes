package studio.sim

import studio.engine.edit.standingSequence
import studio.engine.query.Cases
import studio.engine.query.interactionView
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.firstMessageSequence
import studio.engine.vm.messageSequences
import studio.engine.vm.saysNothing
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.Rng
import studio.kernel.ThreadId
import studio.script.model.Vocab
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Nothing
import studio.script.model.ir.Presentation
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.ir.parts
import studio.script.model.ir.withParts
import studio.script.model.story.FieldTable

/** Enumerate the UI's real submissions. A skipped offer requires no synthetic journal entry. */
internal object VmMoves {
    private const val MISSING_SEQUENCE = 0
    const val COMPARE = "compare"

    @Suppress("LongParameterList") // The last three have a default. Without [hand] he has all that lies in a file.
    fun valid(
        pack: EpisodePack,
        step: Step,
        rng: Rng,
        vocab: Vocab? = null,
        sources: List<MoveSource> = MoveSources.all,
        hand: Vm.Hand? = null,
    ): List<Move<Input>> {
        val world = step.world
        if (world.status != Status.RUNNING) return emptyList()
        val options = Moves<Input>(rng)
        for (pin in world.pending.offers.keys
            .sortedBy { it.value }) {
            options.offer(Input.PinIt(pin), null)
        }
        for (index in world.pending.optional.sorted()) options.interaction(pack, world, index, hand)
        when (val block = step.block) {
            Block.NeedsSend -> {
                options.send(Input.Send)
            }

            is Block.NeedsChoice -> {
                options.interaction(pack, world, block.interaction, hand)
                options.wait(pack.waiting(block.interaction))
            }

            is Block.NeedsPage -> {
                val page = pack.pages[block.page]
                options.page(page, vocab?.unknownToken) { values ->
                    Input.Fill(block.page, values.map(page.bank::indexOf))
                }
            }

            Block.Faulted, Block.Ended -> {
                return emptyList()
            }
        }
        for (source in sources) options.append(source.moves(pack, step, hand))
        val outside = FieldMoves(rng.fork("field")).moves(pack, step)
        return (options.valid() + outside).distinctBy { it.input }
    }

    private fun Moves<Input>.interaction(
        pack: EpisodePack,
        world: World,
        index: Int,
        hand: Vm.Hand?,
    ) {
        val view = world.interactionView(pack, index) ?: return
        val definition = pack.interactions[index]
        if (definition.tool == Cases.KIND) return // A sentence without papers is no move. CaseMoves lays them.
        val permits = RoomTable.permits(pack, world, index)
        val attempt = world.pending.attempt(index)
        val builder = InteractionMoves(index, definition, attempt.tried)
        when (view.present) {
            Presentation.PROOF -> {
                val saved = world.inventory.playerPins.filter { it.episode == world.episode.episode }
                val held = world.inventory.pins.keys + saved.map { Input.Present(index, it).pin }
                val shown = attempt.pins.toSet()
                val evidence = AvailableEvidence(held.sortedBy { it.value }, shown)
                val dismiss = Input.Dismiss(index).takeIf { view.dismissible }
                builder.pins(this, evidence, dismiss) { Input.Present(index, it) }
            }

            Presentation.TOOL, Presentation.ACTION -> {
                val table = definition.options.flatMap { it.targets }
                // Delivered sequences start at one. Zero denotes a deliberate miss, never an invalid ordinal.
                // A scene outside takes orders only. Anything else is refused there and is no miss.
                val outside = definition.tool == FieldTable.TABLE.name
                val miss = Input.Submit(index, ThreadId("unknown"), MISSING_SEQUENCE).takeUnless { outside }
                builder.targets(this, miss) { target ->
                    // A comparison lays its own two pictures on the table.
                    val own = definition.tool == COMPARE && target is Target.Hotspot
                    if (permits(target)) world.submit(pack, index, target, table, hand.takeUnless { own }) else null
                }
                fallback(index, definition, builder) { world.hadOnce(pack, it) }
            }

            else -> {
                builder.options(this) { Input.Choose(index, it) }
            }
        }
    }

    private fun World.submit(
        pack: EpisodePack,
        index: Int,
        target: Target,
        table: List<Target>,
        hand: Vm.Hand?,
    ): Input.Submit? =
        when {
            target is Target.Message -> {
                sequence(pack, target, hand)?.let { Input.Submit(index, target.thread, it) }
            }

            target is Target.Pin -> {
                Input.Submit(index, target).takeIf { target.id in inventory.pins }
            }

            target.holdsOthers() -> {
                sequenceItem(pack, target, hand)?.let { Input.Submit(index, it) }
            }

            // Without a button for it only the clock says it, and that is a move of its own.
            hand?.holds(target) == false || (target == Nothing && !pack.saysNothing(index)) -> {
                null
            }

            else -> {
                Input.Submit(index, table.indexOfFirst { it === target }).takeUnless { hadOnce(pack, target) }
            }
        }

    /** Whether [target] is in words that were changed since. The robot kept none, so they are no answer of his. */
    private fun World.hadOnce(
        pack: EpisodePack,
        target: Target,
    ): Boolean =
        (target as? Target.Message)?.let { firstMessageSequence(it) != null && standingSequence(pack, it) == null }
            ?: target.parts().any { hadOnce(pack, it) }

    /** The line that says these words and stands there still. The hand knows that too, and whether he can read it. */
    private fun World.sequence(
        pack: EpisodePack,
        target: Target.Message,
        hand: Vm.Hand?,
    ): Int? = if (hand == null) standingSequence(pack, target) else hand.sequence(target)

    private fun World.sequenceItem(
        pack: EpisodePack,
        target: Target,
        hand: Vm.Hand?,
    ): Target? =
        when (target) {
            is Target.Message -> {
                target.takeIf { sequence(pack, it, hand) != null }
            }

            is Target.Pin -> {
                target.takeIf { it.id in inventory.pins }
            }

            is SetOf -> {
                heldSet(pack, target, hand)
            }

            else -> {
                val there = target.parts().isNotEmpty() || hand?.holds(target) != false
                target.takeIf { there }?.withParts { sequenceItem(pack, it, hand) }
            }
        }

    private fun World.heldSet(
        pack: EpisodePack,
        target: SetOf,
        hand: Vm.Hand?,
    ): Target? {
        val lines = target.items.filterIsInstance<Target.Message>().filter { sequence(pack, it, hand) != null }
        val rows = hand?.sequences(lines) ?: messageSequences(lines)
        val held =
            target.items
                .mapNotNull {
                    if (it is Target.Message) it.takeIf(rows::containsKey) else sequenceItem(pack, it, hand)
                }.toSet()
        return held.takeIf { it.size >= target.enough }?.let { SetOf(it) }
    }

    private fun Moves<Input>.fallback(
        index: Int,
        definition: InteractionDef,
        builder: InteractionMoves,
        gone: (Target) -> Boolean,
    ) {
        if (definition.options.any { it.targets.isEmpty() }) {
            builder.options(this) { option ->
                val targets = definition.options[option].targets
                Input.Choose(index, option).takeUnless { targets.any { it.holdsOthers() || gone(it) } }
            }
        }
    }

    /**
     * An argument on one thing still goes by its place in the table, as in the first campaigns. A sequence never does: an
     * order that sends nobody is empty.
     */
    private fun Target.holdsOthers(): Boolean =
        when (this) {
            is Target.Against -> target.parts().isNotEmpty()
            is Target.Sequence -> true
            else -> parts().isNotEmpty()
        }
}
