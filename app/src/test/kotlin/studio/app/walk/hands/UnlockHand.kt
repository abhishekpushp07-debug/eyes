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
        glass.openTool(asked)
        val code = asked.targets.filterIsInstance<Target.Text>().firstOrNull() ?: throw Lost("No code to type")
        for (key in code.folded) {
            val names = names.map { asked.words.text(it, "key" to "$key") } + "$key"
            glass.press(glass.await("a key") { key(names) })
        }
        glass.press(glass.await("the button that tries it") { button(asked.words.text(P58Words.PAD_TRY)) })
    }

    /** A key says when a finger has left a mark on it. */
    private fun Glass.key(names: List<String>): Seen? =
        shown.firstOrNull { key -> Can.PRESS in key.can && names.any { key.says(it) } }

    private val names = listOf(P58Words.KEY_MARKED, P58Words.KEY_WORN, P58Words.DOT, P58Words.DOT_MARKED)
}
