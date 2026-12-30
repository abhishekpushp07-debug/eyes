package studio.surfaces.hearing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.ui.kit.Studio
import studio.ui.kit.components.Text

/** A paper of his. Its [lines] can be marked, one at a time; a paper without lines is shown as a whole. */
@Immutable
internal data class TablePaper(
    val id: String,
    val title: String,
    val words: String = "",
    val lines: PersistentList<String> = persistentListOf(),
)

/** His side of the room. It knows papers and marks, and nothing about what the room is waiting for. */
@Stable
internal class Table {
    private var held by mutableStateOf(persistentListOf<TablePaper>())
    private var used by mutableStateOf(persistentListOf<String>())
    private val marks = mutableStateMapOf<String, Int>()

    /** The paper he is reading. */
    var open: String? by mutableStateOf(null)
        private set

    /** The paper that lies before the bench. */
    private var given by mutableStateOf<String?>(null)

    /** The last used on top, then as he received them. */
    val pile: List<TablePaper>
        get() = held.sortedBy { paper -> used.indexOf(paper.id).takeIf { it >= NONE } ?: used.size }

    /** The same without the paper that lies before the bench. */
    val papers: PersistentList<TablePaper> get() = pile.filter { it.id != given }.toPersistentList()

    val reading: TablePaper? get() = held.firstOrNull { it.id == open }

    fun has(papers: List<TablePaper>) {
        if (papers != held) held = papers.toPersistentList()
    }

    fun markOn(id: String): Int? = marks[id]

    /** A flag that was there before: nothing he does now. */
    fun markAgain(
        id: String,
        line: Int,
    ) {
        marks[id] = line
    }

    /** These lay on top when he left, in this order. Whatever he has touched since then lies over them. */
    fun layOver(ids: List<String>) {
        used = (used + ids).distinct().toPersistentList()
    }

    fun pull(id: String) {
        open = id
        used = (listOf(id) + used.filter { it != id }).toPersistentList()
    }

    /** A second stroke on the same line takes the first one off. */
    fun mark(line: Int) {
        val id = open ?: return
        if (marks[id] == line) marks.remove(id) else marks[id] = line
    }

    fun give() {
        given = open
        open = null
    }

    /** Back among the others, with its mark. */
    fun putBack() {
        given = null
        open = null
    }
}

/** His papers along the lower edge, one over the other, and beside them the way to everything he has not brought. What lies in the [chain] is not here. */
@Composable
internal fun tableEdge(
    table: Table,
    chain: Chain?,
    fetch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val look = recordLook()
    val height = with(LocalDensity.current) { look.sheet.lineHeight.toDp() } * TITLE_LINES + SHEET_ROOM.dp
    val width = with(LocalDensity.current) { look.sheet.fontSize.toDp() } * TITLE_WIDTH
    val here = table.papers.filter { chain == null || chain.whole(it.id) < NONE }
    val row = rememberLazyListState()
    // The last used comes to lie on top. The row goes there too, and stays under his thumb.
    LaunchedEffect(here.firstOrNull()?.id) { row.scrollToItem(NONE) }
    Row(modifier.fillMaxWidth().background(Studio.colors.onPaper).height(height + LIP.dp)) {
        LazyRow(
            Modifier.weight(END).clipToBounds(),
            row,
            contentPadding = PaddingValues(start = EDGE_ROOM.dp, top = LIP.dp),
            horizontalArrangement = Arrangement.spacedBy(-UNDER.dp),
        ) {
            itemsIndexed(here, { _, paper -> paper.id }, { _, _ -> SHEET }) { at, paper ->
                val place = SheetPlace(at, DpSize(width, height), torn = chain?.torn(paper.id) == true)
                sheet(paper, place, look, table.markOn(paper.id) != null) { table.pull(paper.id) }
            }
        }
        Box(
            // Never narrower than the longest word on it, however large the letters are.
            Modifier
                .fillMaxHeight()
                .widthIn(min = FOLDER.dp)
                .width(IntrinsicSize.Min)
                .clickable(role = Role.Button, onClick = fetch),
            Alignment.Center,
        ) {
            Text(
                Studio.lexicon.text(ALL),
                Modifier.padding(horizontal = LIP.dp),
                Studio.type.label.copy(textAlign = TextAlign.Center),
                look.ink.paper,
            )
        }
    }
}

private class SheetPlace(
    val at: Int,
    size: DpSize,
    /** A piece of it lies in the row above. */
    val torn: Boolean,
) {
    val edge: Shape = if (torn) TornCorner else PAPER_EDGE

    /** What the sheet above covers. */
    val covered: Int = if (at == NONE) NONE else UNDER
    val whole: DpSize = DpSize(size.width + covered.dp, size.height)
}

/** The upper end of a sheet with its heading. A flag at the edge shows that something in it is marked, a missing corner that a piece of it is laid. */
@Composable
private fun sheet(
    paper: TablePaper,
    place: SheetPlace,
    look: RecordLook,
    marked: Boolean,
    pull: () -> Unit,
) {
    val said = if (place.torn) LAID else MARKED.takeIf { marked }
    val state = said?.let { Studio.lexicon.text(it) }
    val aside = FLAG_EDGE + if (place.torn) FLAG_EDGE else NONE
    Box(
        Modifier
            .zIndex(-place.at.toFloat())
            .lying(place, look, pull)
            .semantics { if (state != null) stateDescription = state }
            .drawBehind {
                val flag = Size(FLAG.dp.toPx(), FLAG_HEIGHT.dp.toPx())
                if (marked) drawRect(look.ink.flag, Offset(size.width - flag.width - aside.dp.toPx(), START), flag)
            },
    ) {
        Text(
            paper.title,
            Modifier.padding(start = (place.covered + COLUMN).dp, top = COLUMN.dp, end = COLUMN.dp),
            look.sheet,
            look.ink.words,
            maxLines = TITLE_LINES,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Nobody lays papers down straight. A sheet is pulled up or touched. */
@Composable
private fun Modifier.lying(
    place: SheetPlace,
    look: RecordLook,
    pull: () -> Unit,
): Modifier {
    val far = with(LocalDensity.current) { PULL.dp.toPx() }
    val moved = remember { floatArrayOf(START) }
    val hand =
        rememberDraggableState {
            val before = moved.first()
            moved[NONE] = before + it
            if (before > -far && before + it <= -far) pull()
        }
    return this
        .size(place.whole)
        .graphicsLayer {
            val odd = place.at % PAIR
            rotationZ = if (odd == NONE) -TILT else TILT
            translationY = odd * LOWER.dp.toPx()
            transformOrigin = TransformOrigin(HALF, END)
        }.background(look.ink.paper, place.edge)
        .border(HAIR.dp, look.ink.hair, place.edge)
        .draggable(hand, Orientation.Vertical, onDragStarted = { moved[NONE] = START })
        .clickable(onClickLabel = Studio.lexicon.text(READ), onClick = pull)
}

/** Paper has hardly any corner. */
internal val PAPER_EDGE = RoundedCornerShape(topStart = HAIR.dp, topEnd = HAIR.dp)
private const val READ = "hearing.table.read"
private const val MARKED = "hearing.table.marked"
private const val LAID = "hearing.table.laid"
private const val ALL = "hearing.table.all"
private const val SHEET = "sheet"
private const val TITLE_LINES = 2
private const val SHEET_ROOM = 24
private const val TITLE_WIDTH = 9.4f
private const val FOLDER = 84
private const val UNDER = 24
private const val LIP = 8
private const val TILT = 1.4f
private const val LOWER = 5
private const val PAIR = 2
private const val HALF = 0.5f
private const val PULL = 24
private const val FLAG = 24
private const val FLAG_HEIGHT = 9
private const val FLAG_EDGE = 14
