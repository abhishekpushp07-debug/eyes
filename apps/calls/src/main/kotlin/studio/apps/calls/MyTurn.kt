package studio.apps.calls

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import studio.script.model.words.P64Words
import studio.ui.kit.Studio
import studio.ui.kit.components.OptionChip
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.phone.call.CallErrand
import studio.ui.phone.call.LocalCallErrand
import studio.ui.phone.clock.FuseLine
import studio.ui.phone.clock.LetItPass

private const val FULL = 1f
private const val SAID = 0.4f
private const val TOP = 0

/** The place of his turn. It is there while she speaks, so that nothing jumps when he may say something. */
private const val TURN = 96

/** The part of the room above the keys that her last words never give away. */
private const val HERS = 0.25f
private const val EDGE = 16
private const val EDGE_PART = 0.25f
private val goesOn = listOf(Color.Black, Color.Transparent)

/**
 * His line, his choice, or nothing. After a tap it pales until the story has taken it. It is the same node from the first
 * word to the last, so that a screen reader says once and politely when it is his turn.
 */
@Composable
internal fun ColumnScope.myTurn(
    talk: Talk,
    hand: TalkHand,
    face: TalkHand.Face,
) {
    val turn = talk.turn
    val errand = LocalCallErrand.current
    val says = turn?.let { saidOf(it, errand, talk.video) }
    val told =
        Modifier.semantics {
            if (says != null) {
                liveRegion = LiveRegionMode.Polite
                contentDescription = says
            }
        }
    val pales = Modifier.graphicsLayer { alpha = if (face.given) SAID else FULL }
    Column(told.leavesOver(herWords().lineHeight).then(pales).fillMaxWidth()) {
        val above = Modifier.padding(horizontal = Studio.dimens.space16).padding(top = Studio.dimens.space12)
        if (turn != null && turn !is Turn.Say) FuseLine(talk.answerIn.runs, above)
        if (turn == null) footLine { stillness(talk, hand) } else answers(turn, talk, hand, errand)
    }
}

@Composable
private fun ColumnScope.answers(
    turn: Turn,
    talk: Talk,
    hand: TalkHand,
    errand: CallErrand?,
) {
    val last: @Composable (Modifier) -> Unit = { LetItPass(talk.answerIn.waits, hand::letPass, it) }
    when (turn) {
        is Turn.Say -> footLine { Pressable(hand::say) { myLine(turn.text) } }
        is Turn.Choose -> choices(turn, hand, last)
        is Turn.Show -> things(turn, hand.things, talk.video, last)
        is Turn.Look -> if (errand != null) lookAway(turn, errand, hand, last)
    }
}

/** What a screen reader says when it is his turn. It does not change while he thinks. */
@Composable
private fun saidOf(
    turn: Turn,
    errand: CallErrand?,
    camera: Boolean,
): String? {
    val lex = Studio.lexicon
    val text =
        when (turn) {
            is Turn.Look -> {
                return errand?.asks
            }

            is Turn.Say -> {
                turn.text
            }

            is Turn.Show -> {
                lex.text(whatToShow(turn.things, camera))
            }

            is Turn.Choose -> {
                turn.options.run {
                    singleOrNull()?.label
                        ?: lex.text(P64Words.TURN_ANSWERS, "count" to "$size")
                }
            }
        }
    return lex.text(P64Words.TURN, "text" to text)
}

/** However much he is asked, a [line] of what she has just said stays in sight above it, and more where there is room. */
private fun Modifier.leavesOver(line: TextUnit) =
    layout { mine, room ->
        val hers = maxOf(line.toPx(), room.maxHeight * HERS).toInt()
        val placed = mine.measure(room.copy(minHeight = TOP, maxHeight = (room.maxHeight - hers).coerceAtLeast(TOP)))
        layout(placed.width, placed.height) { placed.place(TOP, TOP) }
    }

/** What has no room here is a scroll away. A new [question] is read from its beginning. */
@Composable
internal fun ColumnScope.rolls(
    question: Int,
    edges: PaddingValues,
    content: @Composable ColumnScope.() -> Unit,
) {
    val top = remember(question) { ScrollState(TOP) }
    Column(
        Modifier
            .weight(FULL, fill = false)
            .goesOn(top)
            .verticalScroll(top)
            .fillMaxWidth()
            .padding(edges),
        Arrangement.spacedBy(Studio.dimens.space8),
        Alignment.CenterHorizontally,
        content,
    )
}

/** Where it goes on it grows pale towards the edge, on a film too. */
private fun Modifier.goesOn(scroll: ScrollState) =
    graphicsLayer { if (scroll.maxValue > TOP) compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithCache {
            val edge = minOf(EDGE.dp.toPx(), size.height * EDGE_PART)
            val above = Brush.verticalGradient(goesOn.reversed(), endY = edge)
            val below = Brush.verticalGradient(goesOn, size.height - edge, size.height)
            onDrawWithContent {
                drawContent()
                if (scroll.canScrollBackward) drawRect(above, blendMode = BlendMode.DstIn)
                if (scroll.canScrollForward) drawRect(below, blendMode = BlendMode.DstIn)
            }
        }

@Composable
private fun ColumnScope.footLine(line: @Composable () -> Unit) =
    Box(
        Modifier
            .weight(FULL, fill = false)
            .fillMaxWidth()
            .heightIn(min = TURN.dp)
            .padding(horizontal = Studio.dimens.space24, vertical = Studio.dimens.space12),
        Alignment.Center,
    ) { line() }

/** It is not his turn. */
@Composable
private fun stillness(
    talk: Talk,
    hand: TalkHand,
) {
    val quiet = Studio.colors.onSurfaceMedium
    if (talk.untimed) {
        val goOn = Studio.lexicon.text(P64Words.GO_ON)
        Pressable(hand::goOn) { Text(goOn, Modifier.padding(Studio.dimens.space16), Studio.type.label, quiet) }
    } else if (talk.note != null) {
        Text(talk.note, Modifier.verticalScroll(rememberScrollState()), Studio.type.narration, quiet)
    }
}

/** It stands where it will be when he has said it: on the right, like everything that is his. */
@Composable
private fun myLine(text: String) =
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(Studio.dimens.space4), Alignment.End) {
        Text(Studio.lexicon.text(P64Words.TAP_TO_SAY), style = Studio.type.label, color = Studio.colors.accent)
        val rest = Modifier.weight(FULL, fill = false).verticalScroll(rememberScrollState())
        Text(text, rest, Studio.type.header.copy(textAlign = TextAlign.End))
    }

/** What he could say. */
@Composable
private fun ColumnScope.choices(
    turn: Turn.Choose,
    hand: TalkHand,
    last: @Composable (Modifier) -> Unit,
) = rolls(turn.question, PaddingValues(Studio.dimens.space16)) {
    val edge = Modifier.border(Studio.dimens.outline, Studio.colors.outline, Studio.shapes.card)
    for (option in turn.options) OptionChip(option.label, { hand.choose(option.index) }, edge, option.tried)
    last(edge)
}
