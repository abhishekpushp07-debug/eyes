package studio.app.debug

import studio.engine.query.interactionView
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.SeasonState
import studio.kernel.EndingId
import studio.kernel.Rng
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.PagePart
import studio.script.model.ir.Presentation
import studio.script.model.story.EndingTable

internal enum class RobotPolicy { FIRST, RIGHT, RANDOM }

/**
 * The reader receives only intents. A separate VM tracks accepted inputs for diagnostics and answer keys.
 * This file knows nothing of Android: `:sim` compiles it too, so that a computer plays the season of season_run.py with
 * the very same robot.
 */
internal class WorldProbe(
    val pack: EpisodePack,
    var step: Step,
    val saveHash: String? = null,
    val season: SeasonState = SeasonState(),
    answers: Int = 0,
) {
    /** How many inputs this episode has taken, those of the save included. */
    var answers = answers
        private set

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
        answers++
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

/** What `tools/device` reads in the log. season_run.py needs the line of the episode before the one of the robot. */
internal fun WorldProbe.report(state: SessionState): List<String> {
    val episode = "episode ${step.world.episode.episode} ended" + ending()?.let { ", $it" }.orEmpty()
    val robot = "world hash ${WorldHash.of(step.world)} revealed seq ${state.view.revealed} ${state.status}"
    return if (state.status == SessionStatus.EPISODE_ENDED) listOf(episode, robot) else listOf(robot)
}

/** The ending of the road that was played, from the table in the pack. No earlier episode carries that table. */
internal fun WorldProbe.ending(): EndingId? {
    val table = EndingTable.TABLE.of(pack) ?: return null
    val results = season.record(step.world.result ?: return null).results.take(table.after)
    val settled =
        results.flatMapIndexed { index, result ->
            result.attempts.mapNotNull { at -> at.settled?.let { EndingTable.Settled(index.inc(), at.index, it) } }
        }
    return results.getOrNull(table.after.dec())?.let { table.of(it.flags, settled.toSet()) }?.id
}
