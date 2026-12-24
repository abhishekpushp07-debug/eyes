package studio.sim

import studio.engine.query.interactionView
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.Rng
import studio.kernel.ThreadId
import studio.script.model.Vocab
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Presentation

/** Enumerate the UI's real submissions. A skipped offer requires no synthetic journal entry. */
internal object VmMoves {
    private const val MISSING_SEQUENCE = 0

    fun valid(
        pack: EpisodePack,
        step: Step,
        rng: Rng,
        vocab: Vocab? = null,
    ): List<Move<Input>> {
        val world = step.world
        if (world.status != Status.RUNNING) return emptyList()
        val options = Moves<Input>(rng)
        for (pin in world.pending.offers.keys
            .sortedBy { it.value }) {
            options.offer(Input.PinIt(pin), null)
        }
        for (index in world.pending.optional.sorted()) options.interaction(pack, world, index)
        when (val block = step.block) {
            Block.NeedsSend -> {
                options.send(Input.Send)
            }

            is Block.NeedsChoice -> {
                options.interaction(pack, world, block.interaction)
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
        return options.valid()
    }

    private fun Moves<Input>.interaction(
        pack: EpisodePack,
        world: World,
        index: Int,
    ) {
        val view = world.interactionView(pack, index) ?: return
        val definition = pack.interactions[index]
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
                // The ordinal form is a validated reference into the declared target table.
                val table = definition.options.flatMap { it.targets }
                // Delivered sequences start at one. Zero denotes a deliberate miss, never an invalid ordinal.
                val miss = Input.Submit(index, ThreadId("unknown"), MISSING_SEQUENCE)
                builder.targets(this, miss) { target ->
                    Input.Submit(index, table.indexOfFirst { it === target })
                }
                fallback(index, definition, builder)
            }

            else -> {
                builder.options(this) { Input.Choose(index, it) }
            }
        }
    }

    private fun Moves<Input>.fallback(
        index: Int,
        definition: InteractionDef,
        builder: InteractionMoves,
    ) {
        if (definition.options.any { it.targets.isEmpty() }) {
            builder.options(this) { Input.Choose(index, it) }
        }
    }
}
