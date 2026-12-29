package studio.app.walk.hands

import studio.app.walk.Asked
import studio.app.walk.Can
import studio.app.walk.Glass
import studio.app.walk.Hand
import studio.app.walk.Lost
import studio.app.walk.Seen
import studio.app.walk.await
import studio.app.walk.find
import studio.kernel.Fold
import studio.script.model.LexKeys
import studio.script.model.ir.Target

/** Types the longest word of what is looked for, takes the row that holds it, and confirms. */
internal object SearchHand : Hand {
    override val answers = setOf("search")

    override fun play(
        glass: Glass,
        asked: Asked,
    ) {
        glass.openTool(asked)
        when (val target = asked.targets.firstOrNull()) {
            is Target.Message -> glass.message(asked, target)
            is Target.Text -> glass.words(target.folded)
            else -> throw Lost("Nothing to search for")
        }
        glass.confirm(asked)
    }

    private fun Glass.words(text: String) =
        type(
            await("the search field") {
                shown.firstOrNull { Can.TYPE in it.can }
            },
            text,
        )

    private fun Glass.message(
        asked: Asked,
        target: Target.Message,
    ) {
        val phrase = Fold.normalize(target.fragment)
        words(phrase.split(' ').maxBy(String::length))
        pause(OPENING)
        val chat =
            asked.title.cast.threads
                .single { it.id == target.thread }
                .title
        val row = find("a found message") { row -> row.tells(chat) && row.words.any { phrase in Fold.normalize(it) } }
        val use = asked.words.text(LexKeys.EVIDENCE_USE)
        press(await("the button beside the message") { shown.firstOrNull { it.says(use) && it.isBeside(row) } })
    }

    private fun Seen.isBeside(row: Seen) = bounds.center.y in row.bounds.top..row.bounds.bottom
}
