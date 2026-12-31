package studio.sim

import studio.engine.edit.standingSequence
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Target

/**
 * Moves the robot could not know: a tool of a later phase lists what a player can do at this step.
 * A source gets no random numbers and offers nothing where its own data is missing, so every other title keeps its
 * sequence of draws. Offer each move the player can make, and only those: a refused input ends the run as a fault.
 * Without [hand] he has everything that lies in a file.
 */
internal fun interface MoveSource {
    fun moves(
        pack: EpisodePack,
        step: Step,
        hand: Vm.Hand?,
    ): List<Move<Input>>
}

/** His exhibits, and what else he has of the [named] things. The world keeps no list of files, his [hand] does. */
internal fun World.papers(
    pack: EpisodePack,
    named: Collection<Target>,
    hand: Vm.Hand?,
): List<Target> {
    val pins = inventory.pins.keys.sortedBy { it.value }
    val others = named.filter { it !is Target.Pin }
    val held = others.filter { hand?.holds(it) ?: (it !is Target.Message || standingSequence(pack, it) != null) }
    return (pins.map(Target::Pin) + held).distinct()
}
