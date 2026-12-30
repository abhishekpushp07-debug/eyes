package studio.app.walk.hands

import studio.app.walk.Asked
import studio.app.walk.Can
import studio.app.walk.Glass
import studio.app.walk.Hand
import studio.app.walk.Lost
import studio.app.walk.Seen
import studio.app.walk.await
import studio.app.walk.button
import studio.app.walk.find
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.Fold
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.CommentTarget
import studio.script.model.ir.OpContext
import studio.script.model.ir.PostTarget
import studio.script.model.ir.Target
import kotlin.math.abs

/**
 * Types a word: as the answer itself, or to find the row of a message, which it takes and confirms. What stands in a paper
 * or on the sheet of a picture it looks up where it lies.
 */
internal object SearchHand : Hand {
    override val answers = setOf("search")

    override fun play(
        glass: Glass,
        asked: Asked,
    ) {
        when (val target = asked.targets.firstOrNull()) {
            is Target.Message -> glass.message(asked, target)
            is Target.Text -> glass.word(asked, target.folded)
            is PostTarget -> glass.handInPost(asked, target)
            is CommentTarget -> glass.handInComment(asked, target)
            null -> throw Lost("Nothing to search for")
            else -> glass.showWhereItStands(asked, target)
        }
    }

    private fun Glass.words(text: String) =
        type(
            await("the search field") {
                shown.firstOrNull { Can.TYPE in it.can }
            },
            text,
        )

    /** Hands in the word that stands in the field. */
    private fun Glass.word(
        asked: Asked,
        text: String,
    ) {
        openTool(asked)
        words(text)
        press(await("the button beside the word") { button(asked.words.text(LexKeys.EVIDENCE_USE)) })
    }

    private fun Glass.message(
        asked: Asked,
        target: Target.Message,
    ) {
        openTool(asked)
        val phrase = Fold.normalize(target.fragment.ifEmpty { asked.saidAt(target) })
        words(phrase.split(' ').maxBy(String::length))
        pause(OPENING)
        val chat =
            asked.title.cast.threads
                .single { it.id == target.thread }
                .title
        val isFound = { row: Seen -> row.tells(chat) && row.words.any { phrase in Fold.normalize(it) } }
        val use = asked.words.text(LexKeys.EVIDENCE_USE)
        press(
            find("the button of the found message") {
                it.says(use) &&
                    shown.any { row -> isFound(row) && it.isOf(row) }
            },
        )
        pause(OPENING)
        confirm(asked)
    }

    /** An answer that names only the row is looked for by what stands in it. */
    private fun Asked.saidAt(target: Target.Message): String {
        val row = (input as? Input.Submit)?.seq
        val bubble =
            frame.view.items(OpContext.InThread(target.thread)).firstOrNull { it.seq == row } as? Item.Bubble
        return (bubble?.body as? Body.Text)?.text ?: throw Lost("Row $row of the conversation has no words to look for")
    }

    /** Beside its line, or right under it where the letters are large. */
    private fun Seen.isOf(row: Seen) =
        bounds.center.y in row.bounds.top..row.bounds.bottom || abs(bounds.top - row.bounds.bottom) < NEAR

    private const val NEAR = 8f
}
