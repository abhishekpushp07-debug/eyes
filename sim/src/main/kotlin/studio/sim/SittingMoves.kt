package studio.sim

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.firstMessageSequence
import studio.engine.world.Status
import studio.engine.world.World
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ClaimId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.ir.parts
import studio.script.model.story.Sitting
import studio.script.model.story.Sittings
import studio.script.model.story.question

/**
 * What a player does in a sitting that the list of answers cannot say: he lays down every paper he holds, the right one and
 * the wrong one, and he lets a clock run out. One of these serves a whole pack. It becomes a `MoveSource` (P51.05).
 */
internal class SittingMoves(
    private val pack: EpisodePack,
) {
    private val moves =
        Sittings.TABLE
            .of(pack)
            .orEmpty()
            .values
            .flatMap { it.moves }
            .associateBy(pack::question)

    fun moves(step: Step): List<Move<Input>> {
        if (step.world.status != Status.RUNNING) return emptyList()
        val open = with(step.world.pending) { optional + setOfNotNull(interaction) }
        return open.sorted().flatMap { ask ->
            moves[ask]?.let { tendered(step.world, ask, it) + listOfNotNull(silence(ask, it)) }.orEmpty()
        }
    }

    private fun tendered(
        world: World,
        ask: Int,
        move: Sitting.Move,
    ): List<Move<Input>> {
        if (move.kind != Sitting.MoveKind.EXHIBIT && move.kind != Sitting.MoveKind.CHAIN) return emptyList()
        val options = pack.interactions[ask].options
        val left = options.indices - world.pending.attempt(ask).tried
        val rows = world.papers(options.flatMap { it.targets }).rows(move.voices)
        return claims(move).flatMap { claim -> rows.map { Target.Against(claim, it) } }.map { target ->
            val option = left.firstOrNull { target in options[it].targets }
            val key = option?.let { OptionKey(ask, it) }
            Move(
                Input.Submit(ask, target),
                MoveKind.TARGET,
                key,
                option?.let { options[it].result } == ChoiceResult.RIGHT,
            )
        }
    }

    /** Every pin, and what the question itself names outside the pins once he can have read it. */
    private fun World.papers(targets: List<Target>): List<Target> {
        val named = targets.flatMap { it.parts() }.flatMap { if (it is SetOf) it.items else setOf(it) }
        val read = named.filter { it !is Target.Pin && (it !is Target.Message || firstMessageSequence(it) != null) }
        return (inventory.pins.keys.map(Target::Pin) + read).distinct()
    }

    private fun claims(move: Sitting.Move): List<ClaimId> =
        (direction(move)["claim"] as? JsonArray).orEmpty().mapNotNull { row ->
            ((row as? JsonObject)?.get("id") as? JsonPrimitive)?.contentOrNull?.let(::ClaimId)
        }

    private fun silence(
        ask: Int,
        move: Sitting.Move,
    ): Move<Input>? {
        val clock = direction(move)
        if ("deadline" !in clock) return null
        val key = (clock["onTimeout"] as? JsonPrimitive)?.intOrNull?.let { OptionKey(ask, it) }
        return Move(Input.Timeout(ask), MoveKind.DISMISS, key)
    }

    private fun direction(move: Sitting.Move): JsonObject =
        pack.direction["choice.${move.at.pc}"] ?: JsonObject(emptyMap())

    /** Every row of [size] different papers. A single one lies there by itself. */
    private fun List<Target>.rows(size: Int): List<Target> =
        fold(listOf(emptySet<Target>())) { rows, paper -> rows + rows.filter { it.size < size }.map { it + paper } }
            .filter { it.size == size }
            .map { it.singleOrNull() ?: SetOf(it) }
}
