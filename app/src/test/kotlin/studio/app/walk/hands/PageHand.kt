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
import studio.app.walk.find
import studio.engine.vm.Input

/** Fills the blanks of the day page from left to right with the words of the road, then signs it with a long press. */
internal object PageHand : Hand {
    override val answers = setOf(Ways.PAGE)

    override fun play(
        glass: Glass,
        asked: Asked,
    ) {
        val input = asked.input as Input.Fill
        val page =
            asked.pack.pages.getOrNull(input.page) ?: throw Lost("No page is open")
        // Whoever is somewhere else sees the number on the notebook.
        if (glass.shown.none { it.selectable }) asked.open(NOTEBOOK)
        input.values.forEachIndexed { blank, word ->
            val gaps = glass.blanks(input.values.size)
            glass.press(gaps[blank])
            glass.press(glass.await("a word of the page") { button(page.bank[word]) })
        }
        glass.hold(glass.find("the place to sign") { Can.HOLD in it.can })
    }

    private fun Glass.blanks(count: Int): List<Seen> {
        await("the blanks") { shown.firstOrNull { it.selectable } }
        return shown.filter { it.selectable }.also {
            if (it.size !=
                count
            ) {
                throw Lost("${it.size} blanks instead of $count")
            }
        }
    }

    private const val NOTEBOOK = "ledger"

    private val Seen.selectable get() = selected != null && Can.PRESS in can
}
