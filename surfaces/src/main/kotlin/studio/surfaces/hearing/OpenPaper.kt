package studio.surfaces.hearing

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import studio.ui.kit.Studio
import studio.ui.kit.a11y.heading
import studio.ui.kit.components.LocalTextLayoutAudit
import studio.ui.kit.components.Text
import studio.ui.kit.tokens.MotionTokens

/** What he can do with a paper in his hand. */
@Immutable
internal class PaperActs(
    val mark: (line: Int) -> Unit,
    val lay: () -> Unit,
    val putBack: () -> Unit,
)

/** One paper, to be read in full, under the line of the record that it is put to. */
@Composable
internal fun openPaper(
    paper: TablePaper,
    marked: Int?,
    against: RecordRow?,
    acts: PaperActs,
    modifier: Modifier = Modifier,
) {
    val look = recordLook()
    val lift = rememberLift(acts)
    sheetOfPaper(
        paper,
        marked,
        modifier
            .graphicsLayer { translationY = lift.at(size.height) }
            // Whatever lies under the paper is not touched through it.
            .pointerInput(Unit) {}
            .semantics { paneTitle = paper.title },
        InHand(
            against,
            Modifier.draggable(lift.hand, Orientation.Vertical, onDragStopped = { lift.release(it) }),
            acts.mark,
        ),
    ) {
        Row(Modifier.fillMaxWidth().padding(COLUMN.dp), Arrangement.spacedBy(COLUMN.dp), Alignment.CenterVertically) {
            paperButton(Studio.lexicon.text(BACK), look.ink.words, Color.Transparent, acts.putBack)
            paperButton(Studio.lexicon.text(LAY), look.ink.paper, look.ink.words, acts.lay)
        }
    }
}

/** What a paper is while he holds it: an answer to a line, something that can be moved by its [head], and marked. */
@Immutable
internal class InHand(
    val against: RecordRow? = null,
    val head: Modifier = Modifier,
    val mark: (line: Int) -> Unit = {},
)

/** The paper itself, with its mark. */
@Composable
internal fun sheetOfPaper(
    paper: TablePaper,
    marked: Int?,
    modifier: Modifier,
    hand: InHand = InHand(),
    foot: @Composable () -> Unit = {},
) {
    val look = recordLook()
    Column(modifier.background(look.ink.paper, PAPER_EDGE).border(HAIR.dp, look.ink.hair, PAPER_EDGE)) {
        paperHead(paper.title, look, hand.head)
        hand.against?.let { tornStrip(it, look) }
        val scroll = rememberScrollState()
        val lines = Modifier.weight(END).paperGoesOn(scroll, look.ink).verticalScroll(scroll)
        Column(lines.padding(vertical = LINE_GAP.dp)) {
            if (paper.words.isNotEmpty()) {
                Text(
                    paper.words,
                    Modifier.padding(horizontal = EDGE_ROOM.dp, vertical = LINE_GAP.dp),
                    remember(look, paper) { look.words(paper.words) },
                    look.ink.words,
                )
            }
            for ((at, line) in paper.lines.withIndex()) passage(line, marked == at, look) { hand.mark(at) }
        }
        foot()
    }
}

/** The upper end of the paper, where he holds it. */
@Composable
private fun paperHead(
    title: String,
    look: RecordLook,
    held: Modifier,
) = Column(
    held
        .fillMaxWidth()
        .drawBehind {
            drawLine(
                look.ink.hair,
                Offset(START, size.height),
                Offset(size.width, size.height),
                HAIR.dp.toPx(),
            )
        }.padding(horizontal = EDGE_ROOM.dp, vertical = COLUMN.dp),
) {
    grip(look.ink.hair)
    Text(title, Modifier.heading(), look.title, look.ink.words)
}

/** The short bar that says: this can be moved. */
@Composable
private fun grip(ink: Color) =
    Box(
        Modifier.fillMaxWidth().heightIn(min = GRIP_ROOM.dp).drawBehind {
            val half = GRIP.dp.toPx()
            drawLine(
                ink,
                Offset(center.x - half, START),
                Offset(center.x + half, START),
                LINE_GAP.dp.toPx(),
                StrokeCap.Round,
            )
        },
    )

/** A touch draws the marker over the whole passage, another one takes the stroke off. */
@Composable
private fun passage(
    words: String,
    marked: Boolean,
    look: RecordLook,
    touch: () -> Unit,
) {
    val drawn = remember { Animatable(if (marked) END else START) }
    val still = Studio.reduceMotion
    LaunchedEffect(marked) {
        if (marked &&
            !still
        ) {
            drawn.animateTo(END, MotionTokens.timed(STROKE_MS))
        } else {
            drawn.snapTo(if (marked) END else START)
        }
    }
    val written = remember { WrittenText() }
    val audit = LocalTextLayoutAudit.current
    BasicText(
        words,
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = Studio.lexicon.text(if (marked) UNMARK else MARK), onClick = touch)
            .semantics { selected = marked }
            .heightIn(min = Studio.dimens.minTouchTarget)
            .padding(horizontal = EDGE_ROOM.dp, vertical = COLUMN.dp)
            .strokedBy(look.ink.marker, written) { drawn.value },
        style = remember(look, words) { look.words(words) },
        onTextLayout = {
            written.layout = it
            audit?.invoke(it)
        },
    )
}

/** A marker is held at a slant, so every row of the text gets a stroke that climbs a little. */
private fun Modifier.strokedBy(
    ink: Color,
    written: WrittenText,
    drawn: () -> Float,
): Modifier =
    drawWithCache {
        val layout = written.layout ?: return@drawWithCache onDrawWithContent { drawContent() }
        val rows =
            StrikePlaces(
                layout,
                layout.layoutInput.style.fontSize
                    .toPx() * WAIST,
            )
        val width =
            layout.layoutInput.style.fontSize
                .toPx() * BROAD
        val climb = CLIMB.dp.toPx()
        onDrawWithContent {
            for (row in rows.at.indices) {
                val part = (drawn() * rows.at.size - row).coerceIn(START, END)
                val from = Offset(rows.from[row], rows.at[row] + climb)
                val to = Offset(rows.from[row] + (rows.to[row] - rows.from[row]) * part, rows.at[row] - climb)
                if (part > START) drawLine(ink, from, to, width)
            }
            drawContent()
        }
    }

@Composable
private fun RowScope.paperButton(
    label: String,
    ink: Color,
    ground: Color,
    press: () -> Unit,
) = Box(
    Modifier
        .weight(END)
        .background(ground, PAPER_EDGE)
        .border(HAIR.dp, Studio.colors.onPaper, PAPER_EDGE)
        .clickable(role = Role.Button, onClick = press)
        .heightIn(min = Studio.dimens.minTouchTarget)
        .padding(LINE_GAP.dp),
    Alignment.Center,
) {
    Text(label, style = Studio.type.label.copy(textAlign = TextAlign.Center), color = ink)
}

private const val BACK = "hearing.paper.back"
private const val LAY = "hearing.paper.lay"
private const val MARK = "hearing.paper.mark"
private const val UNMARK = "hearing.paper.unmark"
private const val GRIP_ROOM = 12
private const val GRIP = 18
private const val LINE_GAP = 4
private const val STROKE_MS = 200
private const val BROAD = 1.25f
private const val CLIMB = 0.8f
