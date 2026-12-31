package studio.surfaces.hearing

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.LocalTextLayoutAudit
import studio.ui.kit.components.Text
import studio.ui.kit.tokens.MotionTokens

/** What every line of one page shares. */
@Immutable
internal class RecordHand(
    val pen: RecordPen,
    val look: RecordLook,
    /** Null on a page that he only reads. */
    private val take: ((Int) -> Unit)?,
    /** While they speak, a touch lets them go on, as on every page of the story. */
    val goOn: (() -> Unit)? = null,
) {
    val onlyReads: Boolean get() = take == null && goOn == null

    /** The first touch on a line that is being typed lets it be finished. */
    fun touch(number: Int) {
        if (pen.finish(number)) return
        if (goOn == null) take?.invoke(number) else goOn.invoke()
    }
}

/** What was said can be taken up and answered, but not on a page that he only reads. */
@Composable
private fun Modifier.taken(
    row: RecordRow,
    held: Boolean,
    hand: RecordHand,
): Modifier {
    val lexicon = Studio.lexicon
    val spoken = remember(row, lexicon) { row.spoken(lexicon) }
    if (hand.onlyReads) return heldBy(held, hand.look).clearAndSetSemantics { contentDescription = spoken }
    val label =
        if (hand.goOn != null) {
            LexKeys.SCENE_ADVANCE
        } else if (held) {
            RELEASE
        } else {
            TAKE
        }
    return this
        .heldBy(held, hand.look)
        .clickable(onClickLabel = lexicon.text(label)) { hand.touch(row.number) }
        .semantics {
            contentDescription = spoken
            selected = held
        }
}

/** The line that nobody has said yet. A screen reader hears of it after the question. */
@Composable
private fun Modifier.coming(row: RecordRow): Modifier {
    val said = Studio.lexicon.text(COMING, "number" to row.number.toString())
    return clearAndSetSemantics {
        contentDescription = said
        liveRegion = LiveRegionMode.Polite
    }
}

/** [opens] is true when somebody else speaks or the time has moved on: then the line says who and when. */
@Composable
internal fun recordLine(
    row: RecordRow,
    opens: Boolean,
    held: Boolean,
    hand: RecordHand,
    breath: Breath? = null,
) {
    val look = hand.look
    Box(
        Modifier
            .fillMaxWidth()
            .then(if (breath == null) Modifier.taken(row, held, hand) else Modifier.coming(row).warmedBy(breath, look))
            .heightIn(min = Studio.dimens.minTouchTarget)
            .padding(top = if (opens) OPENING.dp else CLOSE.dp, bottom = CLOSE.dp),
    ) {
        Column {
            if (opens) speaker(row, look)
            Row {
                Column(Modifier.alignByBaseline().inMargin(look), horizontalAlignment = Alignment.End) {
                    Text(row.number.toString(), style = look.number, color = look.ink.quiet)
                    if (row.stamp.isNotEmpty()) stamp(row, hand)
                }
                words(row, hand)
            }
        }
    }
}

/** In pencil beside the numbered lines. It waits until the words before it are written. */
@Composable
internal fun recordAside(
    aside: RecordAside,
    hand: RecordHand,
) {
    val seen = remember { Animatable(if (hand.pen.isWritten(aside.after)) END else START) }
    val still = Studio.reduceMotion
    LaunchedEffect(hand.pen) {
        snapshotFlow { hand.pen.isWritten(aside.after) }.first { it }
        if (still) seen.snapTo(END) else seen.animateTo(END, MotionTokens.timed(PENCIL_MS))
    }
    Text(
        aside.words,
        Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = seen.value }
            .padding(start = hand.look.margin, top = GAP.dp, bottom = GAP.dp)
            .besideMargin(),
        hand.look.pencil,
        hand.look.ink.quiet,
    )
}

@Composable
private fun speaker(
    row: RecordRow,
    look: RecordLook,
) {
    Row {
        Text(row.time, Modifier.alignByBaseline().inMargin(look), look.number, look.ink.quiet)
        val style = if (row.ours) look.own else look.who
        Text(row.who, Modifier.alignByBaseline().besideMargin(), style, style.color)
    }
}

/** The whole line has its place from the start; only what is typed so far is drawn. */
@Composable
private fun RowScope.words(
    row: RecordRow,
    hand: RecordHand,
) {
    val look = hand.look
    val written = remember { WrittenText() }
    val audit = LocalTextLayoutAudit.current
    val rule = remember { Animatable(if (row.struck) END else START) }
    val still = Studio.reduceMotion
    LaunchedEffect(row.struck) {
        when {
            !row.struck -> rule.snapTo(START)
            still -> rule.snapTo(END)
            else -> rule.animateTo(END, MotionTokens.timed(RULING_MS))
        }
    }
    BasicText(
        text = row.words,
        modifier =
            Modifier
                .weight(END)
                .alignByBaseline()
                .besideMargin()
                .inkedBy(row, hand.pen, look.ink, written) { rule.value },
        style = remember(look, row) { look.words(row.words, row.struck) },
        onTextLayout = {
            written.layout = it
            audit?.invoke(it)
        },
    )
}

/** A rubber stamp comes down after the words, lies a little askew and does not mind the ruled line of the margin. */
@Composable
private fun stamp(
    row: RecordRow,
    hand: RecordHand,
) {
    val look = hand.look
    val fall = remember { Animatable(if (hand.pen.isWritten(row.number)) END else START) }
    val still = Studio.reduceMotion
    LaunchedEffect(hand.pen) {
        snapshotFlow { hand.pen.isWritten(row.number) }.first { it }
        if (still) fall.snapTo(END) else fall.animateTo(END, MotionTokens.timed(STAMPING_MS, FastOutLinearInEasing))
    }
    Text(
        text = row.stamp,
        modifier =
            Modifier
                .padding(top = CLOSE.dp)
                .wrapContentWidth(Alignment.End, unbounded = true)
                .graphicsLayer {
                    alpha = if (fall.value > START) END else START
                    scaleX = END + (END - fall.value) * ABOVE
                    scaleY = scaleX
                    rotationZ = ASKEW
                    translationX = (GAP + CLOSE).dp.toPx()
                }.border(EDGE.dp, look.ink.stamp, RoundedCornerShape(CORNER.dp))
                .padding(horizontal = CLOSE.dp),
        style = look.stamp,
        color = look.ink.stamp,
    )
}

private fun Modifier.inMargin(look: RecordLook): Modifier = width(look.margin).padding(end = GAP.dp)

private fun Modifier.besideMargin(): Modifier = padding(start = COLUMN.dp, end = EDGE_ROOM.dp)

/** A held line is marked twice, by a wash and by a bar on the ruled line, so it is never only a colour. */
private fun Modifier.heldBy(
    held: Boolean,
    look: RecordLook,
): Modifier =
    if (!held) {
        this
    } else {
        drawBehind {
            val left = look.margin - HALF_BAR.dp
            val right = look.margin + HALF_BAR.dp
            drawRect(look.ink.held)
            drawRect(look.ink.own, Offset(left.toPx(), START), Size((right - left).toPx(), size.height))
        }
    }

internal fun RecordRow.spoken(lexicon: Lexicon): String =
    buildList {
        add(
            lexicon.text(
                if (who.isEmpty()) PLAIN else SAID,
                "number" to number.toString(),
                "who" to who,
                "words" to words,
            ),
        )
        if (struck) add(lexicon.text(STRUCK))
        if (stamp.isNotEmpty()) add(lexicon.text(STAMPED_AS, "mark" to stamp))
    }.joinToString(" ")

private const val SAID = "hearing.record.line"
private const val PLAIN = "hearing.record.plain"
private const val STRUCK = "hearing.record.struck"
private const val STAMPED_AS = "hearing.record.mark"
private const val COMING = "hearing.breath.coming"
private const val TAKE = "hearing.record.take"
private const val RELEASE = "hearing.record.release"
private const val STAMPING_MS = 110
private const val ABOVE = 0.7f
private const val RULING_MS = 320
private const val PENCIL_MS = 240
private const val OPENING = 12
private const val CLOSE = 4
private const val GAP = 8
internal const val COLUMN = 12
internal const val EDGE_ROOM = 16
private const val ASKEW = -5f
private const val EDGE = 1.5f
private const val CORNER = 3
private const val HALF_BAR = 1.5f
