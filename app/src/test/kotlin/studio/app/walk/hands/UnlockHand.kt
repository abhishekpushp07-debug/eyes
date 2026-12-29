package studio.app.walk.hands

import studio.app.walk.Asked
import studio.app.walk.Can
import studio.app.walk.Glass
import studio.app.walk.Hand
import studio.app.walk.Lost
import studio.app.walk.Seen
import studio.app.walk.await
import studio.app.walk.button
import studio.script.model.ir.Target
import studio.script.model.words.P58Words

/** Presses the code of a lock, key by key or dot by dot, and tries it. */
internal object UnlockHand : Hand {
    override val answers = setOf("unlock")

    override fun play(
        glass: Glass,
        asked: Asked,
    ) {
        val code = asked.targets.filterIsInstance<Target.Text>().firstOrNull() ?: throw Lost("No code to type")
        glass.toPad(asked, code.folded.first())
        for (key in code.folded) glass.press(glass.await("a key") { key(asked, key) })
        glass.press(glass.await("the button that tries it") { button(asked.words.text(P58Words.PAD_TRY)) })
    }

    /** From the introduction of the tool, from its bar, or straight from the glass of a phone that is still shut. */
    private fun Glass.toPad(
        asked: Asked,
        first: Char,
    ) {
        repeat(DOORS) {
            val next = await("the way to the lock") { key(asked, first) ?: button(asked.toolName) ?: bar(asked) }
            if (next == key(asked, first)) return
            press(next)
            pause(OPENING)
        }
    }

    /** A key says when a finger has left a mark on it. */
    private fun Glass.key(
        asked: Asked,
        key: Char,
    ): Seen? {
        val said = names.map { asked.words.text(it, "key" to "$key") } + "$key"
        return shown.firstOrNull { thing -> Can.PRESS in thing.can && said.any { thing.says(it) } }
    }

    private const val DOORS = 2

    private val names = listOf(P58Words.KEY_MARKED, P58Words.KEY_WORN, P58Words.DOT, P58Words.DOT_MARKED)
}
