package studio.sim

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.kernel.Rng
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.story.FieldBrief
import studio.script.model.story.FieldScene
import studio.script.model.story.FieldTable
import studio.script.model.story.FieldTruth
import studio.script.model.story.Order
import studio.script.model.story.play

/**
 * What a robot does outside after the orders the writer gave as examples: one order of somebody who understood the scene,
 * one of somebody who did not, and letting the time pass. Both are real orders, so the engine has to take them.
 */
internal class FieldMoves(
    rng: Rng,
) {
    private var random = rng

    fun moves(
        pack: EpisodePack,
        step: Step,
    ): List<Move<Input>> {
        val index = (step.block as? Block.NeedsChoice)?.interaction ?: return emptyList()
        val scene =
            FieldTable.TABLE
                .of(pack)
                ?.scenes
                ?.get(index) ?: return emptyList()
        val options = pack.interactions[index].options

        fun end(order: Order) = scene.play(order)?.degree

        fun option(order: Order) =
            options.indexOfFirst { option -> option.targets.any { end(order) == Order.of(it)?.let(::end) } }

        fun move(
            input: Input,
            kind: MoveKind,
            option: Int,
        ) = Move(input, kind, OptionKey(index, option), options.getOrNull(option)?.result == ChoiceResult.RIGHT)
        val orders = listOf(scene.understood(), scene.guessed())
        val silence = pack.silence(index)?.let { it.option ?: option(Order(emptyList())) }
        return orders.map { move(Input.Submit(index, it.target()), MoveKind.TARGET, option(it)) } +
            listOfNotNull(silence?.let { move(Input.Timeout(index), MoveKind.DISMISS, it) })
    }

    /** He knows where to look, which way to go and which doors matter. How well he does it is left to luck. */
    private fun FieldScene.understood(): Order =
        when (val truth = truth) {
            is FieldTruth.Watch -> {
                pictures((brief as FieldBrief.Watch).shots) { any(truth.windows)?.let { it.from..it.to } }
            }

            is FieldTruth.Follow -> {
                val corners = (brief as FieldBrief.Follow).corners
                Order(corners.zip(truth.corners) { corner, turn -> Order.Move(corner.at, step(turn.way)) })
            }

            is FieldTruth.Raid -> {
                val doors = truth.runners.flatMap { it.doors }.toSet()
                raid { unit -> any(unit.walk.keys.filter { it in doors }) }
            }
        }

    /** Any order at all, and none is one too. */
    private fun FieldScene.guessed(): Order =
        when (val brief = brief) {
            is FieldBrief.Watch -> {
                val end = brief.sights.maxOfOrNull { it.frame } ?: START
                pictures(below(brief.shots.inc())) { START..end }
            }

            is FieldBrief.Follow -> {
                Order(brief.corners.map { Order.Move(it.at, step(checkNotNull(any(it.ways.keys)))) })
            }

            is FieldBrief.Raid -> {
                raid { any(brief.doors.keys + null) }
            }
        }

    private fun FieldScene.pictures(
        count: Int,
        range: () -> IntRange?,
    ): Order {
        val clip = (brief as FieldBrief.Watch).clip.value
        val frames = List(count) { range()?.let { it.first + below(it.last.inc() - it.first) } }
        return Order(frames.filterNotNull().map { Order.Move(clip, "$it") })
    }

    private fun FieldScene.raid(door: (FieldBrief.Unit) -> String?): Order =
        Order((brief as FieldBrief.Raid).units.mapNotNull { unit -> door(unit)?.let { Order.Move(it, unit.id) } })

    private fun step(way: String): String = FieldBrief.step(way, near = below(SIDES) == START)

    private fun below(bound: Int): Int = random.nextInt(bound).also { random = it.second }.first

    private fun <T> any(items: Collection<T>): T? = random.pick(items.toList()).also { random = it.second }.first
}

/** What happens when the time runs out. No [option]: the scene itself says how doing nothing ends. */
private class Silence(
    val option: Int?,
)

private fun EpisodePack.silence(index: Int): Silence? {
    val fields = direction["choice.${ops.indexOfFirst { (it as? Op.Ask)?.interaction == index }}"].orEmpty()

    fun number(key: String) = (fields[key] as? JsonPrimitive)?.intOrNull
    return Silence(number("onTimeout")).takeIf { (number("deadline") ?: START) > START }
}

private const val START = 0
private const val SIDES = 2
