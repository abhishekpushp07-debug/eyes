package studio.surfaces.grounds

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.PersistentList
import studio.script.model.LexKeys
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Target
import studio.script.model.words.P72Words
import studio.surfaces.cross.EvidenceRow
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.TitlePictures

/** A paper as he sees it. [words] is what stands on it, once it is opened. */
@Immutable
internal data class PaperSight(
    private val row: EvidenceRow,
    val words: String? = null,
    val number: Int? = null,
    val picture: AssetRef? = null,
) {
    val key: String get() = row.key
    val target: Target get() = row.target
    val name: String get() = row.label
}

/**
 * Laid by hand: each paper covers the edge of the one before and lies a little crooked. The free strip at their side is
 * where a paper goes that does not belong here. While the table closes only their layers move, and every paper slips
 * under his words until an edge is left.
 */
@Composable
internal fun PaperStack(
    closing: () -> Float,
    apart: (Int) -> Float,
    papers: @Composable () -> Unit,
) {
    val shape = Studio.shapes.card
    Layout(papers) { children, space ->
        val sheet = space.maxWidth - STRIP.dp.roundToPx()
        val cards = children.map { it.measure(Constraints.fixedWidth(sheet)) }
        val lap = LAP.dp.roundToPx()
        layout(space.maxWidth, cards.sumOf { it.height - lap }) {
            var top = -lap
            cards.forEachIndexed { index, card ->
                val left = PEEK.dp.toPx() + (cards.lastIndex - index) * EDGE.dp.toPx()
                val way = top + card.height - left
                card.placeWithLayer(NONE, top) {
                    translationY = -way * closing()
                    translationX = STRIP.dp.toPx() * apart(index)
                    rotationZ = if (index % PAIR == NONE) LEFT else RIGHT
                    shadowElevation = SHADOW.dp.toPx()
                    this.shape = shape
                }
                top += card.height - lap
            }
        }
    }
}

/**
 * A tap opens it where it lies, and a second control takes it away. Many papers lie [close] together. The [modifier] is
 * the place of the whole paper.
 */
@Composable
internal fun LaidPaper(
    paper: PaperSight,
    close: Boolean,
    modifier: Modifier,
    pictures: TitlePictures,
    take: () -> Unit,
) {
    var opened by remember { mutableStateOf(false) }
    val lex = Studio.lexicon
    Row(modifier.paperFace(), verticalAlignment = Alignment.Top) {
        val label = lex.text(if (opened) P72Words.FOLD else P72Words.OPEN)
        val folded = if (close) PaperLook.CLOSE else PaperLook.CARD
        val look = if (opened) PaperLook.OPEN else folded
        val tap = Modifier.clickable(onClickLabel = label, role = Role.Button) { opened = !opened }
        PaperWords(paper, look, pictures, Modifier.weight(FILL).then(tap))
        Pressable(take, description = lex.text(P72Words.TAKE, "paper" to paper.name)) {
            Icon(Icons.Close, null, Modifier.size(Studio.dimens.space16), Studio.colors.onPaper.copy(alpha = SOFT))
        }
    }
}

private enum class PaperLook { CARD, CLOSE, OPEN }

@Composable
private fun Modifier.paperFace(): Modifier {
    val shape = Studio.shapes.card
    val colors = Studio.colors
    val edge = colors.onPaper.copy(alpha = RIM)
    return fillMaxWidth().clip(shape).background(colors.paper).border(Studio.dimens.outline, edge, shape)
}

@Composable
private fun PaperWords(
    paper: PaperSight,
    look: PaperLook,
    pictures: TitlePictures,
    modifier: Modifier,
) {
    val ink = Studio.colors.onPaper
    val gap = Studio.dimens.space12
    val opened = look == PaperLook.OPEN
    val height = if (look == PaperLook.CLOSE) CLOSE_PAPER else PAPER
    Column(modifier.heightIn(min = height.dp).padding(gap), Arrangement.spacedBy(Studio.dimens.space8)) {
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            val side = if (look == PaperLook.CLOSE) Studio.dimens.space32 else Studio.dimens.minTouchTarget
            val small = Modifier.size(side).clip(RoundedCornerShape(PHOTO.dp))
            paper.picture?.takeUnless { opened }?.let { pictures.Picture(it, DpSize(side, side), small) }
            Column {
                paper.number?.let {
                    val label = Studio.lexicon.text(P72Words.NUMBER, "number" to it.toString())
                    Text(label, style = Studio.type.meta, color = ink)
                }
                val lines = if (opened) Int.MAX_VALUE else NAME_LINES
                Text(paper.name, style = Studio.type.label, color = ink, maxLines = lines)
            }
        }
        if (!opened) return@Column
        paper.picture?.let { pictures.Picture(it, DpSize(WIDE.dp, TALL.dp)) }
        paper.words?.let { Text(it, style = Studio.type.body, color = ink) }
    }
}

/** The papers he holds. Whatever else he saw, he goes and gets it himself. */
@Composable
internal fun PaperChoice(
    papers: PersistentList<PaperSight>,
    pictures: TitlePictures,
    lay: (Target) -> Unit,
    fetch: () -> Unit,
    back: () -> Unit,
) {
    val lex = Studio.lexicon
    val edge = Studio.dimens.space16
    val his = lex.text(P72Words.PAPERS)
    Column(Modifier.fillMaxSize().background(Studio.colors.surface0).semantics { paneTitle = his }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pressable(back, description = lex.text(LexKeys.CHAT_BACK)) { Icon(Icons.Back, null) }
            Text(his, Modifier.semantics { heading() }, style = Studio.type.header)
        }
        LazyColumn(
            Modifier.weight(FILL).padding(horizontal = edge),
            verticalArrangement = Arrangement.spacedBy(Studio.dimens.space8),
        ) {
            items(papers, key = PaperSight::key, contentType = { PaperSight::class }) { paper ->
                PaperWords(
                    paper,
                    PaperLook.CARD,
                    pictures,
                    Modifier.paperFace().clickable(role = Role.Button) { lay(paper.target) },
                )
            }
        }
        QuietButton(lex.text(P72Words.FETCH), fetch, Modifier.fillMaxWidth().padding(edge))
    }
}

private const val PAIR = 2
private const val LEFT = -0.7f
private const val RIGHT = 0.5f
private const val PHOTO = 4
private const val NONE = 0
private const val FILL = 1f
private const val LAP = 8
private const val PEEK = 14
private const val EDGE = 4
private const val SHADOW = 3
internal const val SLIDE_MS = 180
internal const val STRIP = 40
internal const val PAPER = 64
private const val CLOSE_PAPER = 56
private const val NAME_LINES = 2
private const val SOFT = 0.7f
private const val RIM = 0.18f
private const val WIDE = 240
private const val TALL = 160
