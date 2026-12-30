package studio.sim.walk

import studio.engine.vm.Input
import studio.engine.world.Carry
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.Rng
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Target
import studio.script.model.ir.parts
import studio.script.model.story.EndingTable
import studio.sim.Move
import studio.sim.MoveKind
import studio.sim.OptionKey
import studio.sim.Policy

/**
 * A player who wants to get to one place. What he has to answer for it stands in the branches around the place, in the
 * answers that set their flags and in the pins that those answers need. Where there are several ways the dice choose one.
 * All else he answers right if he is [careful], because some wrong answers cost a patience that he will need. If not, he
 * answers like a random player, because some places lie behind mistakes.
 */
internal class Steering(
    private val pack: EpisodePack,
    private val before: Carry,
    private val careful: Boolean,
    private var dice: Rng,
) : Policy<Input> {
    private val wanted = mutableSetOf<OptionKey>()
    private val shunned = mutableSetOf<OptionKey>()
    private val asked =
        pack.ops.indices
            .mapNotNull { op -> (pack.ops[op] as? Op.Ask)?.let { it.interaction to op } }
            .toMap()

    /** False when this way asks for something that no answer of this evening can bring. */
    var open: Boolean = true
        private set

    fun toward(
        goal: Place,
        endings: EndingTable?,
    ): Steering {
        when (goal) {
            is Place.Passage -> reach(goal.op)
            is Place.Answer -> (pack.ops[goal.op] as? Op.Ask)?.let { want(OptionKey(it.interaction, goal.option)) }
            is Place.Ending -> endings?.let { draw(it.endings[goal.row].whenAny) }?.let(::fulfil)
        }
        return this
    }

    private fun fulfil(row: EndingTable.Row) {
        row.flags?.let(::hold)
        for (it in row.chose) {
            if (it.episode == pack.header.episode) want(OptionKey(it.interaction, it.option)) else open = false
        }
    }

    private fun reach(op: Int) {
        val around = pack.ops.take(op).filterIsInstance<Op.JumpUnless>()
        around.filter { it.to > op }.forEach { hold(it.expr) }
    }

    private fun hold(expr: FlagExpr) {
        for ((flag, _) in expr.terms.filter { it.negated }) {
            shunned += setters(flag)
            if (flag in before.flags) open = false
        }
        for ((flag, _) in expr.terms.filterNot { it.negated || it.flag in before.flags }) {
            val setters = setters(flag)
            if (setters.none(wanted::contains)) draw(setters.filterNot(shunned::contains))?.let(::want)
        }
    }

    private fun setters(flag: FlagId): List<OptionKey> =
        asked.keys.flatMap { question ->
            val options = pack.interactions[question].options
            options.indices.filter { flag in options[it].flags }.map { OptionKey(question, it) }
        }

    private fun want(key: OptionKey) {
        if (!wanted.add(key)) return
        val op = asked[key.interaction]
        if (op == null) open = false else reach(op)
        val pins = pack.interactions[key.interaction].options[key.option].pinsHandedIn()
        if (pins.isNotEmpty() && pins.none(before.inventory.pins::containsKey)) {
            draw(pack.ops.indices.filter { (pack.ops[it] as? Op.Grant)?.pin in pins })?.let(::reach)
        }
    }

    private fun OptionDef.pinsHandedIn(): Set<PinId> =
        generateSequence(targets) { inside -> inside.flatMap { it.parts() }.takeIf { it.isNotEmpty() } }
            .flatten()
            .filterIsInstance<Target.Pin>()
            .mapTo(pins.toMutableSet()) { it.id }

    private fun <T> draw(ways: List<T>): T? {
        if (ways.isEmpty()) {
            open = false
            return null
        }
        val (index, next) = dice.nextInt(ways.size)
        dice = next
        return ways[index]
    }

    override fun choose(
        moves: List<Move<Input>>,
        history: List<Input>,
        rng: Rng,
    ): Move<Input> {
        val harmless = moves.filterNot { it.key in shunned }.ifEmpty { moves }
        val liked =
            moves
                .filter { it.key in wanted }
                .ifEmpty { moves.filter { it.kind == MoveKind.CLAIM } }
                .ifEmpty { harmless.filter { careful && it.right == true } }
                .ifEmpty { harmless }
        return liked[rng.nextInt(liked.size).first]
    }
}
