package studio.app.walk.hands

import studio.app.walk.Asked
import studio.app.walk.Glass
import studio.app.walk.Hand
import studio.app.walk.Lost
import studio.app.walk.Ways
import studio.script.model.ir.Target

/** A question that no button answers: the player does something in the phone, and that is the answer. */
internal object ActHand : Hand {
    override val answers = setOf(Ways.ACTION)

    override fun play(
        glass: Glass,
        asked: Asked,
    ) = when (val target = asked.targets.firstOrNull()) {
        is Target.Thread -> asked.goTo(target.id)
        null -> throw Lost("Nothing on the screen answers this: the story names nothing to touch")
        else -> throw Lost("No hand yet for an act on ${target::class.simpleName}")
    }
}
