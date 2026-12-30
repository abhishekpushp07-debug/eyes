package studio.app.walk.hands

import studio.app.walk.Asked
import studio.app.walk.Glass
import studio.app.walk.Hand
import studio.app.walk.Ways
import studio.app.walk.await
import studio.app.walk.button
import studio.script.model.LexKeys
import studio.script.model.words.P63Words

/** The line is typed already, or the first press finishes typing it. */
internal object SendHand : Hand {
    override val answers = setOf(Ways.SEND)

    override fun play(
        glass: Glass,
        asked: Asked,
    ) {
        val send = asked.words.text(LexKeys.LIVE_SEND)
        val post = asked.words.text(P63Words.DRAFT_POST)
        glass.press(glass.await("the send button") { button(send) ?: button(post) })
    }
}
