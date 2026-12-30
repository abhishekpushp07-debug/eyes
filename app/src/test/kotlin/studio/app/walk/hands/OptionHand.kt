package studio.app.walk.hands

import studio.app.walk.Asked
import studio.app.walk.Can
import studio.app.walk.Glass
import studio.app.walk.Hand
import studio.app.walk.Lost
import studio.app.walk.Seen
import studio.app.walk.Ways
import studio.app.walk.await
import studio.app.walk.button
import studio.engine.vm.Input
import studio.script.model.LexKeys

/** Presses the option with the words of the answer. When the question was put aside, its bar brings the options back. */
internal object OptionHand : Hand {
    override val answers = setOf(Ways.CARD, Ways.REPLY)

    override fun play(
        glass: Glass,
        asked: Asked,
    ) {
        val input =
            asked.input as? Input.Choose
                ?: throw Lost("No hand yet for \"${asked.way}\" with ${asked.input::class.simpleName}")
        choose(glass, asked, asked.label(input.option))
    }

    /** The answers stand in the question itself, or in the list under its bar. */
    fun choose(
        glass: Glass,
        asked: Asked,
        answer: String,
    ) {
        val list = asked.words.text(LexKeys.DECISION_SHOW_OPTIONS)
        repeat(DOORS) {
            val next =
                glass.await("an option, or the way to it") {
                    button(answer) ?: button(list) ?: bar(asked)
                        ?: turn(asked)
                }
            glass.press(next)
            if (next.says(answer)) return
            glass.pause(OPENING)
        }
        throw Lost("The options do not open")
    }

    /** Elsewhere in the phone a small sign says that somebody waits for a word, and leads there. */
    private fun Glass.turn(asked: Asked): Seen? {
        val turn = asked.words.snapshot()["notice.yourTurn"] ?: "Your turn"
        return shown.firstOrNull { Can.PRESS in it.can && it.words.firstOrNull()?.startsWith(turn) == true }
    }

    /** The bar, the list under it, and the option. */
    private const val DOORS = 3
}
