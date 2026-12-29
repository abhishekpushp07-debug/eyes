package studio.engine.sitting

import studio.engine.query.filePage
import studio.engine.query.sourceLabel
import studio.engine.query.visibleFragment
import studio.engine.session.SessionState
import studio.kernel.AssetId
import studio.kernel.Lexicon
import studio.script.model.ir.Details
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Phrase
import studio.script.model.ir.Target

/** What stands on a paper he can hold: its heading and the passage. Never an id, a hidden name or a transcript. */
internal class PaperNames(
    private val frame: SessionState,
    directory: FileDirectory?,
    private val words: Lexicon,
) {
    private val files = directory?.files.orEmpty().associateBy { it.id }

    private fun heading(item: Target): String =
        when (item) {
            is Phrase -> {
                heading(item.of)
            }

            is Details -> {
                heading(item.of)
            }

            is Target.Message -> {
                frame.sourceLabel(item.thread)
            }

            is Target.Thread -> {
                frame.sourceLabel(item.id)
            }

            is Target.Pin -> {
                pinTitle(item)
            }

            else -> {
                item
                    .paperId()
                    ?.let(files::get)
                    ?.details
                    ?.name
            }
        } ?: words.text(RecordWords.PAPER)

    private fun passage(item: Target): String? =
        when (item) {
            is Phrase -> item.words
            is Target.Message -> frame.shownMessage(item)?.shownWords(words)
            is Target.Line -> line(item.file, item)
            is LogRowTarget -> line(item.file, item)
            else -> null
        }

    /** The heading, and the passage where there is one. */
    fun of(item: Target): String {
        val passage = passage(item) ?: return heading(item)
        return words.text(RecordWords.PASSAGE, "paper" to heading(item), "passage" to passage)
    }

    /** The thing that gets a number: a paper has one, whichever of its lines is shown. */
    fun paper(item: Target): Target =
        when (item) {
            is Phrase -> paper(item.of)
            is Details -> paper(item.of)
            is Target.Line -> Target.File(item.file)
            is LogRowTarget -> Target.File(item.file)
            is Target.Message -> whole(item)
            else -> item
        }

    private fun whole(item: Target.Message): Target =
        frame.shownMessage(item)?.let { Target.Message(item.thread, it.visibleFragment()) } ?: item

    private fun pinTitle(item: Target.Pin): String? =
        frame.view.pack
            ?.pins
            ?.firstOrNull { it.id == item.id }
            ?.title

    private fun line(
        file: AssetId,
        item: Target,
    ): String? {
        val page = files[file]?.let { frame.view.pack?.filePage(it) } ?: return null
        return page.passages.firstOrNull { it.first == item }?.second
    }
}
