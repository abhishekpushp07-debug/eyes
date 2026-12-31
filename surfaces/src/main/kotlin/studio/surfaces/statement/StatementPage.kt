package studio.surfaces.statement

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.flow.collectLatest
import studio.kernel.Lexicon
import studio.surfaces.hearing.COLUMN
import studio.surfaces.hearing.EDGE_ROOM
import studio.surfaces.hearing.END
import studio.surfaces.hearing.HAIR
import studio.surfaces.hearing.ONE
import studio.surfaces.hearing.PAPER_EDGE
import studio.surfaces.hearing.START
import studio.surfaces.hearing.lineOf
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.kit.tokens.MotionTokens

/** Something he wrote. What he took back is still there, struck. */
@Immutable
internal data class PageLine(
    val words: String,
    val struck: Boolean = false,
)

/** The paper as it lies before him: every ruled place with all that was ever written on it, and the one the pen stands over. */
@Suppress("LongParameterList") // The parts of one sheet of paper.
@Immutable
internal data class StatementSheet(
    val title: String,
    val places: PersistentList<PersistentList<PageLine>>,
    val open: Int? = null,
    val head: PersistentList<String> = persistentListOf(),
    val foot: PersistentList<String> = persistentListOf(),
    /** What the paper asks before it lets him sign, beside the place it means. What means no place stands over the signature. */
    val notes: PersistentMap<Int, String> = persistentMapOf(),
) {
    internal companion object {
        const val NOWHERE = -1
    }
}

/** What all places of one page share. [looking] is false while the page is laid down: what stood there already is not written again. */
@Immutable
internal class PageHand(
    val look: StatementLook,
    val scroll: ScrollState,
    val touch: (place: Int) -> Unit,
) {
    var looking: Boolean = false
}

/** Printed above and below, his in between. Nothing on it says how much is still to come or whether anything is missing. */
@Composable
internal fun statementPage(
    sheet: StatementSheet,
    touch: (place: Int) -> Unit,
    modifier: Modifier = Modifier,
    end: @Composable () -> Unit = {},
) {
    val look = statementLook()
    val touched = rememberUpdatedState(touch)
    val scroll = rememberScrollState()
    val hand = remember(look, scroll) { PageHand(look, scroll) { touched.value(it) } }
    Column(
        modifier
            .background(look.ink.paper, PAPER_EDGE)
            .border(HAIR.dp, look.ink.hair, PAPER_EDGE)
            .verticalScroll(scroll)
            .padding(horizontal = EDGE_ROOM.dp, vertical = COLUMN.dp),
    ) {
        Text(sheet.title, Modifier.semantics { heading() }, look.title, look.ink.words)
        for (line in sheet.head) Text(line, Modifier, look.printed, look.ink.quiet)
        sheet.places.forEachIndexed { at, lines -> place(at, lines, at == sheet.open, hand, sheet.notes[at]) }
        for (line in sheet.foot) Text(line, Modifier.padding(top = COLUMN.dp), look.printed, look.ink.quiet)
        sheet.notes[StatementSheet.NOWHERE]?.let { note(it, look) }
        end()
    }
    SideEffect { hand.looking = true }
}

@Composable
private fun place(
    at: Int,
    lines: PersistentList<PageLine>,
    open: Boolean,
    hand: PageHand,
    asks: String?,
) {
    val lexicon = Studio.lexicon
    val spoken = remember(at, lines, lexicon) { lines.spoken(at + ONE, lexicon) }
    val sight = remember { BringIntoViewRequester() }
    LaunchedEffect(open, lines) {
        // The slip below grows with its sentences, and the open line must not end up behind it.
        // It is also pushed down when the sentence above it takes more than one row.
        if (open) {
            snapshotFlow { hand.scroll.viewportSize to hand.scroll.maxValue }.collectLatest { sight.bringIntoView() }
        }
    }
    // As high before a line is written as after it, whatever its script, so the page stands still under the pen.
    val high = max(Studio.dimens.minTouchTarget, with(LocalDensity.current) { lineOf(hand.look.hand) } + ROOM.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(sight)
            .clickable(onClickLabel = lexicon.text(OPEN)) { hand.touch(at) }
            .semantics {
                contentDescription = spoken
                selected = open
            }.heightIn(min = high)
            .padding(top = LEAST_ROOM.dp)
            .ruled(open, lines.isEmpty(), hand.look),
        Arrangement.Bottom,
    ) {
        lines.forEachIndexed { nth, line ->
            // A sentence can be written, struck and written again. Each of them is a line of its own and stays the one it was.
            val again = lines.take(nth).count { it.words == line.words }
            key(line.words, again) { ink(line, hand, Modifier.clearAndSetSemantics {}) }
        }
    }
    asks?.let { note(it, hand.look) }
}

/** Written into the margin by the paper itself, in the ink of the form and not in his. Whoever does not see it hears it. */
@Composable
private fun note(
    words: String,
    look: StatementLook,
) = Text(
    words,
    Modifier
        .padding(top = LEAST_ROOM.dp)
        .drawBehind {
            val margin = HAIR.dp.toPx()
            drawLine(look.ink.words, Offset(margin, START), Offset(margin, size.height), PEN.dp.toPx())
        }.padding(start = COLUMN.dp)
        .semantics { liveRegion = LiveRegionMode.Polite },
    look.printed,
    look.ink.words,
)

/** The rule under the open place is a pen's stroke instead of a hair, and it draws breath twice. Then the page lies still. */
@Composable
private fun Modifier.ruled(
    open: Boolean,
    empty: Boolean,
    look: StatementLook,
): Modifier {
    val breath = remember { Animatable(END) }
    val still = Studio.reduceMotion
    LaunchedEffect(open, still) {
        breath.snapTo(END)
        if (open && !still) {
            repeat(BREATHS) {
                breath.animateTo(OUT, MotionTokens.timed(BREATH_MS))
                breath.animateTo(END, MotionTokens.timed(BREATH_MS))
            }
        }
    }
    return drawWithContent {
        drawContent()
        val foot = Offset(size.width, size.height)
        if (open) {
            drawLine(look.ink.own, foot.copy(x = START), foot, PEN.dp.toPx(), alpha = breath.value)
        } else if (empty) {
            drawLine(look.ink.hair, foot.copy(x = START), foot, HAIR.dp.toPx())
        }
    }
}

/** The line as it is read out: what stands on it first, then what he struck, the way the eye finds it. */
private fun List<PageLine>.spoken(
    number: Int,
    lexicon: Lexicon,
): String {
    val at = "number" to "$number"
    if (isEmpty()) return lexicon.text(EMPTY, at)
    val (struck, standing) = partition { it.struck }
    val says = standing.map { it.words } + struck.map { lexicon.text(STRUCK, "words" to it.words) }
    return lexicon.text(LINE, at, "words" to says.joinToString(" "))
}

internal const val OPEN = "statement.line.open"
private const val EMPTY = "statement.line.empty"
private const val LINE = "statement.line"
private const val STRUCK = "statement.line.struck"
private const val ROOM = 12
private const val LEAST_ROOM = 8
private const val PEN = 2
private const val BREATHS = 2
private const val BREATH_MS = 700
private const val OUT = 0.35f
