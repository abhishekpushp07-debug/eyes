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
        val answer = asked.label(input.option)
        if (glass.button(answer) == null) glass.unfold(asked)
        glass.press(glass.await("an option") { button(answer) })
    }

    private fun Glass.unfold(asked: Asked) {
        val list = asked.words.text(LexKeys.DECISION_SHOW_OPTIONS)
        if (button(list) == null) {
            press(await("the bar of the question") { button(asked.question.prompt) ?: named(asked.question.prompt) })
        }
        button(list)?.let(::press)
    }

    /** A bar may say more than the question alone. */
    private fun Glass.named(prompt: String): Seen? = shown.firstOrNull { it.tells(prompt) && Can.PRESS in it.can }
}
