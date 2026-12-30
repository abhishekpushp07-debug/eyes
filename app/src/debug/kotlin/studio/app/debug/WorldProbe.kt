package studio.app.debug

import kotlinx.collections.immutable.toPersistentMap
import studio.app.RootHost
import studio.engine.query.interactionView
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.Carry
import studio.engine.world.EpisodeKey
import studio.engine.world.SeasonState
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.PagePart
import studio.script.model.ir.Presentation
import studio.script.model.pack.TitlePack

internal enum class CarryPreset { DEFAULT, LOW, HIGH }

internal fun CarryPreset.build(title: TitlePack): Carry =
    Carry(
        meters =
            title.manifest.meters
                .associate { meter ->
                    val level =
                        when (this) {
                            CarryPreset.DEFAULT -> meter.start
                            CarryPreset.LOW -> meter.min
                            CarryPreset.HIGH -> meter.max
                        }
                    meter.id to level
                }.toPersistentMap(),
    )

/** Developer jumps are isolated simulations. They never overwrite an automatic slot. */
internal suspend fun RootHost.preview(
    number: Int,
    preset: CarryPreset,
    seed: Long,
): WorldProbe? {
    val installed = title.value ?: return null
    val manifest = installed.manifest
    val season = manifest.seasons.firstOrNull { it.episodes.any { ref -> ref.number == number } } ?: return null
    val key = EpisodeKey(manifest.id, season.id, number)
    val pack = graph.packs.episode(key).getOrNull() ?: return null
    return WorldProbe(pack, Vm.run(pack, World.start(installed, pack, preset.build(installed), seed)))
}

/** The reader receives only intents. A separate VM tracks accepted inputs for diagnostics and answer keys. */
internal class WorldProbe(
    val pack: EpisodePack,
    var step: Step,
    val saveHash: String? = null,
    val season: SeasonState = SeasonState(),
) {
    fun next(
        policy: RobotPolicy,
        seed: Long,
    ): Input? {
        val world = step.world
        val offer =
            world.pending.offers.keys
                .minByOrNull { it.value }
        if (offer != null) return Input.PinIt(offer)
        return when (val block = step.block) {
            Block.NeedsSend -> {
                Input.Send
            }

            is Block.NeedsChoice -> {
                choose(block.interaction, policy, seed)
            }

            is Block.NeedsPage -> {
                val page = pack.pages[block.page]
                val blanks = page.lines.flatten().filterIsInstance<PagePart.Blank>()
                Input.Fill(block.page, blanks.map { page.bank.indexOf(it.answer) })
            }

            Block.Faulted, Block.Ended -> {
                null
            }
        }
    }

    private fun choose(
        index: Int,
        policy: RobotPolicy,
        seed: Long,
    ): Input? {
        val world = step.world
        val view = world.interactionView(pack, index) ?: return null
        val def = pack.interactions[index]
        val option = select(index, policy, seed) ?: return Input.Dismiss(index).takeIf { view.dismissible }
        return when (def.present) {
            Presentation.PROOF -> {
                present(index)
            }

            Presentation.ACTION, Presentation.TOOL -> {
                if (def.options[option].targets.isEmpty()) {
                    Input.Choose(index, option)
                } else {
                    val ordinal = def.options.take(option).sumOf { it.targets.size }
                    Input.Submit(index, ordinal)
                }
            }

            else -> {
                Input.Choose(index, option)
            }
        }
    }

    private fun select(
        index: Int,
        policy: RobotPolicy,
        seed: Long,
    ): Int? {
        val def = pack.interactions[index]
        val attempt = step.world.pending.attempt(index)
        val usable = def.options.indices.filter { it !in attempt.tried }
        val rng = Rng(seed).fork("$index-${attempt.tried.size}")
        return when (policy) {
            RobotPolicy.FIRST -> {
                usable.firstOrNull()
            }

            RobotPolicy.RIGHT -> {
                usable.firstOrNull { def.options[it].result == ChoiceResult.RIGHT }
                    ?: usable.firstOrNull()
            }

            RobotPolicy.RANDOM -> {
                rng.pick(usable).first
            }
        }
    }

    private fun present(index: Int): Input? {
        val world = step.world
        val definition = pack.interactions[index]
        val held =
            world.inventory.pins.keys -
                world.pending
                    .attempt(index)
                    .pins
                    .toSet()
        val answers = definition.options.filter { it.result == ChoiceResult.RIGHT }.flatMap { it.pins }
        val pin = answers.firstOrNull { it in held } ?: held.minByOrNull { it.value }
        return if (pin != null) Input.Present(index, pin) else Input.Dismiss(index)
    }

    fun accept(input: Input): Boolean {
        val after = Vm.apply(pack, step.world, input).getOrNull() ?: return false
        if (step.world === after.world) return false
        step = after
        return true
    }

    fun dump(): String =
        buildString {
            val world = step.world
            appendLine("Episode ${world.episode.episode} · ${world.status} · op ${world.cursor.pc} · seq ${world.seq}")
            appendLine("World hash ${WorldHash.of(world)}")
            appendLine("Pack hash ${pack.header.contentHash}")
            appendLine("Save hash ${saveHash ?: "no stored checkpoint"}")
            appendLine("Flags ${world.flags} · meters ${world.meters}")
            appendLine("Pins ${world.inventory.pins.keys} · threads ${world.threads.size}")
            val open = world.pending.interaction ?: world.pending.optional.firstOrNull()
            if (open != null) {
                val question = pack.interactions[open]
                appendLine(question.prompt)
                for (option in question.options) appendLine("${option.label} · ${option.result}")
            }
        }
}
