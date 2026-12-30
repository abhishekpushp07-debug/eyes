package studio.sim

import studio.engine.query.Cases
import studio.engine.query.InHand
import studio.engine.query.interactionView
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.firstMessageSequence
import studio.engine.vm.messageSequences
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.Rng
import studio.kernel.ThreadId
import studio.script.model.Vocab
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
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
        hand: InHand? = null,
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
        hand: InHand?,
    ) {
        val view = world.interactionView(pack, index) ?: return
        val definition = pack.interactions[index]
        if (definition.tool == Cases.KIND) return // A sentence without papers is no move. CaseMoves lays them.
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
                    world.submit(index, target, table, hand.takeUnless { own })
                }
                fallback(index, definition, builder)
            }

            else -> {
                builder.options(this) { Input.Choose(index, it) }
            }
        }
    }

    private fun World.submit(
        index: Int,
        target: Target,
        table: List<Target>,
        hand: InHand?,
    ): Input.Submit? =
        when {
            target is Target.Message -> {
                sequence(target, hand)?.let { Input.Submit(index, target.thread, it) }
            }

            target is Target.Pin -> {
                Input.Submit(index, target).takeIf { target.id in inventory.pins }
            }

            target.holdsOthers() -> {
                sequenceItem(target, hand)?.let { Input.Submit(index, it) }
            }

            hand?.holds(target) == false -> {
                null
            }

            else -> {
                Input.Submit(index, table.indexOfFirst { it === target })
            }
        }

    /** The line that says these words. On a phone it has to stand there still. */
    private fun World.sequence(
        target: Target.Message,
        hand: InHand?,
    ): Int? = if (hand == null) firstMessageSequence(target) else hand.sequence(target)

    private fun World.sequenceItem(
        target: Target,
        hand: InHand?,
    ): Target? =
        when (target) {
            is Target.Message -> {
                target.takeIf { sequence(it, hand) != null }
            }

            is Target.Pin -> {
                target.takeIf { it.id in inventory.pins }
            }

            is SetOf -> {
                heldSet(target, hand)
            }

            else -> {
                target
                    .takeIf {
                        it.parts().isNotEmpty() || hand?.holds(
                            it,
                        ) != false
                    }?.withParts { sequenceItem(it, hand) }
            }
        }

    private fun World.heldSet(
        target: SetOf,
        hand: InHand?,
    ): Target? {
        val lines = target.items.filterIsInstance<Target.Message>()
        val rows = hand?.sequences(lines) ?: messageSequences(lines)
        val held =
            target.items
                .mapNotNull {
                    if (it is Target.Message) it.takeIf(rows::containsKey) else sequenceItem(it, hand)
                }.toSet()
        return held.takeIf { it.size >= target.enough }?.let { SetOf(it) }
    }

    private fun Moves<Input>.fallback(
        index: Int,
        definition: InteractionDef,
        builder: InteractionMoves,
    ) {
        if (definition.options.any { it.targets.isEmpty() }) {
            builder.options(this) { option ->
                Input.Choose(index, option).takeUnless { definition.options[option].targets.any { it.holdsOthers() } }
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
