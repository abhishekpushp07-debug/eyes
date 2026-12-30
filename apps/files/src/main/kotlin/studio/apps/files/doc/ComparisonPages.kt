package studio.apps.files.doc

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.JsonPrimitive
import studio.apps.files.documentPages
import studio.engine.query.ArgumentFile
import studio.engine.session.TitleSession
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.story.recordIn
import studio.ui.kit.Studio
import studio.ui.phone.paper.TypedLine
import studio.ui.phone.plugin.ComparisonPaper
import studio.ui.phone.plugin.PaperSource
import kotlin.math.roundToInt

/** Never substitute another episode's template or draw text omitted from the current argument file. */
public fun comparisonPages(
    owner: TitleSession,
    pack: EpisodePack,
): PaperSource {
    val playback = owner.state.value.playback
    return read@{ entry, words ->
        val frame = owner.state.value
        if (frame.playback != playback || frame.episode.title != pack.header.title) return@read null
        if (frame.episode.season != pack.header.season || frame.episode.episode != pack.header.episode) return@read null
        val visible = owner.revealedFiles(frame)?.files?.singleOrNull { it === entry.file } ?: return@read null
        val source = visible.source as? FileContent.Document ?: return@read null
        val template = pack.direction[source.recordIn(pack.header)]?.get("template") as? JsonPrimitive
        if (template?.content != entry.template) return@read null
        val pages = pack.documentPages(visible).toPersistentList()
        if (!pages.match(entry) || owner.state.value !== frame) return@read null
        ComparisonPaper(pages.first().template.fields(words), pages.size) { count -> papers(pages, count) }
    }
}

private fun List<TypedPage>.match(entry: ArgumentFile): Boolean {
    if (isEmpty()) return false
    val visible = entry.passages.iterator()
    for (page in this) {
        for (line in page.lines) {
            if (!visible.hasNext() || visible.next().second != line.text) return false
        }
    }
    return !visible.hasNext()
}

@Composable
private fun papers(
    pages: PersistentList<TypedPage>,
    count: Int,
) {
    Column(Modifier.fillMaxWidth()) {
        for (page in pages) {
            page.drawTypedPage(Studio.colors.paper, Studio.colors.onPaper) { line, style ->
                val serif = page.face == DocumentFace.SERIF
                val ink = if (serif) style.copy(fontStyle = FontStyle.Italic) else style
                TypedLine(line.prefix + line.text, page.machine, ink, Modifier.fillMaxWidth())
            }
        }
        repeat(count - pages.size) {
            Spacer(Modifier.fillMaxWidth().aspectRatio(TypedPage.ASPECT))
        }
    }
}

private fun DocTemplate.fields(words: Lexicon) =
    persistentMapOf(
        words.text(LexKeys.COMPARE_PAPER_SIZE) to "A4",
        words.text(LexKeys.COMPARE_PAPER_FACE) to
            words.text(if (face == DocumentFace.SERIF) LexKeys.COMPARE_PAPER_SERIF else LexKeys.COMPARE_PAPER_MONO),
        words.text(LexKeys.COMPARE_PAPER_NUMBERS) to
            when (numbering) {
                ParagraphNumbering.NONE -> words.text(LexKeys.COMPARE_PAPER_NONE)
                ParagraphNumbering.CLOSING_BRACKET -> "1)"
                ParagraphNumbering.PERIOD -> "1."
            },
        words.text(LexKeys.COMPARE_PAPER_MARGINS) to
            words.text(
                LexKeys.COMPARE_PAPER_EDGES,
                "top" to margins.top.asPercent(),
                "right" to margins.right.asPercent(),
                "bottom" to margins.bottom.asPercent(),
                "left" to margins.left.asPercent(),
            ),
    )

private const val PERCENT = 100

private fun Float.asPercent(): String = "${(this * PERCENT).roundToInt()}%"
