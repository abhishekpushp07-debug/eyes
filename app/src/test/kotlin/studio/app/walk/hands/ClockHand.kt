package studio.app.walk.hands

import studio.app.walk.Asked
import studio.app.walk.Can
import studio.app.walk.Glass
import studio.app.walk.Hand
import studio.app.walk.find

/** Presses the row with the time. */
internal object ClockHand : Hand {
    override val answers = setOf("clock")
    override val showsOptions = true

    override fun play(
        glass: Glass,
        asked: Asked,
    ) {
        glass.openTool(asked)
        val answer = asked.name
        glass.press(glass.find("a time") { it.says(answer) && Can.PRESS in it.can })
    }
}
