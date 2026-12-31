package studio.surfaces.paper

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import studio.engine.paper.Papers
import studio.kernel.Lexicon
import studio.script.model.ir.FileContent
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.story.PaperTable
import studio.script.model.words.P59Words
import studio.surfaces.answer.answerAction
import studio.surfaces.answer.answerBar
import studio.ui.kit.Studio
import studio.ui.phone.plugin.ComparisonPaper

/** A paper of the question together with the page that the files app draws for it. A scan has no page of its own. */
@Immutable
internal class DrawnPaper(
    val sheet: Papers.Sheet,
    private val page: ComparisonPaper?,
) {
    val title: String = sheet.source.file.details.name

    /** The page for whoever hears it. A typed page has its lines, a picture only the words that its writer put down for it. */
    val says: String = listOfNotNull(title, sheet.words).joinToString(". ")
    val scan: String? = (sheet.source.file.source as? FileContent.Image)?.id?.value

    /** Width by height. A picture has its own, whatever its record says about the size of the sheet. */
    @Composable
    fun ratio(image: @Composable (String) -> ImageBitmap?): Float {
        val picture = scan?.let { image(it) } ?: return sheet.size.run { width.toFloat() / height }
        return picture.run { width.toFloat() / height }
    }

    @Composable
    fun Face(
        image: @Composable (String) -> ImageBitmap?,
        modifier: Modifier = Modifier,
    ) {
        Box(modifier.background(Studio.colors.paper)) {
            val picture = scan?.let { image(it) }
            if (picture != null) {
                Image(
                    picture,
                    contentDescription = null,
                    Modifier.matchParentSize(),
                    contentScale = ContentScale.FillBounds,
                )
            } else {
                // A page is drawn in the shape of a whole sheet. On half a sheet it hangs from the top, or its first lines are cut off.
                page?.let {
                    val hung =
                        Modifier.matchParentSize().clipToBounds().wrapContentHeight(
                            Alignment.Top,
                            unbounded = true,
                        )
                    Box(hung) { it.draw(it.pages) }
                }
            }
        }
    }
}

/** All that a paper form draws with. It knows no session, so its picture needs none. */
@Suppress("LongParameterList") // Its one call names each of them.
@Immutable
internal class PaperDesk(
    val prompt: String,
    /** The question and its frame. What is remembered under another key belongs to another question. */
    val key: String,
    val question: Papers.Question,
    val image: @Composable (String) -> ImageBitmap?,
    private val page: (Papers.Sheet, Lexicon) -> ComparisonPaper?,
    val submit: (Target) -> Unit,
) {
    @Composable
    fun drawn(sheet: Papers.Sheet): DrawnPaper {
        val words = Studio.lexicon
        return remember(sheet, page, words) { DrawnPaper(sheet, page(sheet, words)) }
    }
}

/** Every paper tool stands on the same table: the question above, the papers, and what can be done below. */
@Composable
internal fun PaperDesk.paperTable(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Studio.colors.surface0).padding(EDGE.dp),
        verticalArrangement = Arrangement.spacedBy(EDGE.dp),
    ) {
        BasicText(prompt, style = Studio.type.header.copy(color = Studio.colors.onSurfaceHigh))
        content()
    }
}

/** Room for the answer and for what the hands find out. It is always there, so no paper shrinks when a line appears in it. */
@Composable
internal fun answerPlace(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().heightIn(min = ANSWER.dp), Arrangement.Bottom, content = content)
}

/** The chosen place as the answer, for as long as the light still shows it. Until the lamp moves, [start] says what the hands can do. */
@Composable
internal fun PaperDesk.answerWith(
    id: String?,
    text: String?,
    start: String?,
) = answerPlace {
    val lex = Studio.lexicon
    val body = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
    if (start != null) BasicText(lex.text(start), style = body)
    if (id == null || text == null) return@answerPlace
    answerBar(text, lex.text(P59Words.USE_PLACE), body) { submit(Target.Hotspot(question.held.file, id)) }
}

/** What can be laid on the table, side by side. All of it shares one scale, so many points a millimetre, and nothing looks better. */
@Composable
internal fun paperTray(
    papers: ImmutableList<DrawnPaper>,
    chosen: String?,
    choose: (String) -> Unit,
    thumb: @Composable (DrawnPaper, scale: Dp) -> Unit,
) {
    val longest = papers.maxOfOrNull { maxOf(it.sheet.size.width, it.sheet.size.height) } ?: return
    val scroll = rememberScrollState()
    Row(
        // A short tray has nothing to scroll and leaves a drag to the paper under it.
        Modifier.fillMaxWidth().horizontalScroll(scroll, scroll.canScrollForward || scroll.canScrollBackward),
        Arrangement.spacedBy(TRAY.dp),
        Alignment.CenterVertically,
    ) {
        for (paper in papers) {
            val id = paper.sheet.file.value
            val here = id == chosen
            Box(
                Modifier
                    .background(if (here) Studio.colors.surface3 else Studio.colors.surface2)
                    .semantics { selected = here }
                    .clickable(role = Role.Button) { choose(id) }
                    .sizeIn(minWidth = TOUCH.dp, minHeight = TOUCH.dp)
                    .padding(TRAY.dp),
                Alignment.Center,
            ) { thumb(paper, THUMB.dp / longest) }
        }
    }
}

/**
 * What the player says about the places he found. Too few of them cost nothing: the tool says how many it takes, and nothing is sent.
 * Before he has any, [start] tells what the hands can do. Its line stays when it is empty, so that nothing jumps.
 */
@Composable
internal fun PaperDesk.verdict(
    proof: ImmutableList<Target.Hotspot>,
    same: String,
    apart: String,
    start: String? = null,
) {
    val lex = Studio.lexicon
    val body = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
    var owed by remember(proof) { mutableStateOf<Int?>(null) }
    val few = owed?.let { lex.text(P59Words.FEW, "count" to "$it") }
    val told = few ?: start?.takeIf { proof.isEmpty() }?.let { lex.text(it) }
    BasicText(told.orEmpty(), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, body)
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(TRAY.dp)) {
        for ((said, word) in listOf(PaperTable.SAME to same, PaperTable.APART to apart)) {
            answerAction(lex.text(word), body) {
                owed = question.owed(said).takeIf { proof.size < it }
                if (owed == null) submit(Target.Against(said, SetOf(proof.toSet())))
            }
        }
    }
}

private const val TRAY = 8
private const val THUMB = 84
private const val TOUCH = 48
private const val ANSWER = 96
private const val EDGE = 12
