package studio.app.walk.hands

import studio.app.walk.Asked
import studio.app.walk.Glass
import studio.app.walk.await
import studio.app.walk.button
import studio.script.model.words.P63Words

/** He says nothing, and says so: the button lies open under the question, whatever way it asks. */
internal object SilenceHand {
    fun play(
        glass: Glass,
        asked: Asked,
    ) {
        val say = asked.words.text(P63Words.SAY_NOTHING)
        glass.press(glass.await("the button that says nothing") { button(say) })
        // The phone asks once more, and does not take a double tap for a yes.
        glass.pause(OPENING)
        glass.confirm(asked)
    }
}
