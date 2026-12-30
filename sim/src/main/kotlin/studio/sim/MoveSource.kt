package studio.sim

import studio.engine.query.InHand
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.script.model.ir.EpisodePack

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
        hand: InHand?,
    ): List<Move<Input>>
}
