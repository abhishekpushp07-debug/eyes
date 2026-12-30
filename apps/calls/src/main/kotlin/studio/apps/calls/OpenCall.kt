package studio.apps.calls

import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.script.model.words.P64Words
import studio.ui.kit.Studio
import studio.ui.kit.components.OptionChip
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.phone.clock.FuseLine
import studio.ui.phone.clock.LetItPass
import studio.ui.phone.shell.PageBackHandler

private const val DEAF_MS = 400L
private const val FULL = 1f
private const val SAID = 0.4f
private const val SHOWN = 2

/** The place of his turn. It is there while she speaks, so that nothing jumps when he may say something. */
private const val TURN = 96

/** The other end rings, somebody speaks, it is over: one room, and only its foot changes. */
@Composable
internal fun openCall(
    talk: Talk,
    hand: TalkHand,
    time: TalkClock,
    look: CallLook,
    leave: () -> Unit,
) {
    val face by hand.face.collectAsState()
    LaunchedEffect(hand, face.turn) {
        delay(DEAF_MS)
        hand.wake()
    }
    val calling = talk.phase == Talk.Phase.Calling
    val rings = rememberBreath(look.rounds, alive = calling)
    val waits = rememberWaiting(alive = talk.turn != null)
    val reads = talk.words.size > SHOWN
    val pull = rememberPull(hand, face.earlier)
    PageBackHandler { if (face.earlier) hand.read(earlier = false) else leave() }
    lightsDown {
        Box(Modifier.pointerInput(hand) { detectTapGestures { hand.goOn() } }) {
            callRoom(
                heading(talk, time, leave),
                look.film,
                picture = {
                    val place = if (talk.turn is Turn.Show) Modifier.camera(hand.things) else Modifier
                    // On a film she is everywhere, so he can hold it up anywhere.
                    if (look.film != null) Box(Modifier.fillMaxSize().then(place))
                    if (look.film == null) {
                        Box(place) { callerPicture(talk.caller, look.images, if (calling) rings else waits) }
                    }
                    if (reads) earlierWords(talk.words, pull)
                },
                signs = { if (reads) earlierMark(pull) { hand.read(!face.earlier) } },
            ) {
                captions(talk.words, Modifier.weight(FULL, fill = false), hand::goOn)
                myTurn(talk, hand, face)
                callKeys(hand, face, live = talk.phase != Talk.Phase.Closed)
            }
            if (talk.turn is Turn.Show) lifted(hand.things)
        }
    }
}

@Composable
private fun heading(
    talk: Talk,
    time: TalkClock,
    leave: () -> Unit,
): CallHeading {
    val lex = Studio.lexicon
    val name = talk.caller.contact.name
    return when (talk.phase) {
        Talk.Phase.Calling -> {
            CallHeading(name, lex.text(P64Words.CALLING), leave)
        }

        Talk.Phase.Open -> {
            val kind = lex.text(if (talk.video) P64Words.VIDEO else P64Words.VOICE)
            CallHeading(name, kind, leave) { clockLine(time, talk.time) }
        }

        Talk.Phase.Closed -> {
            CallHeading(name, lex.text(P64Words.ENDED, "time" to clock(talk.time.seconds)), leave)
        }
    }
}

/** His line, his choice, or nothing. After a tap it pales until the story has taken it. */
@Composable
private fun ColumnScope.myTurn(
    talk: Talk,
    hand: TalkHand,
    face: TalkHand.Face,
) {
    val space = Studio.dimens
    val pales = Modifier.graphicsLayer { alpha = if (face.given) SAID else FULL }
    val turn = talk.turn
    val edges = Modifier.padding(horizontal = space.space16)
    if (turn != null && turn !is Turn.Say) FuseLine(talk.answerIn.runs, edges.padding(top = space.space12))
    if (turn is Turn.Show) {
        Column(pales) {
            things(turn.things, hand.things, camera = talk.video)
            LetItPass(talk.answerIn.waits, hand::letPass, edges)
        }
        return
    }
    if (turn is Turn.Choose) {
        choices(turn, hand, pales.weight(FULL, fill = false)) { LetItPass(talk.answerIn.waits, hand::letPass, it) }
        return
    }
    Box(
        pales
            .fillMaxWidth()
            .heightIn(min = TURN.dp)
            .padding(horizontal = space.space24, vertical = space.space12),
        Alignment.Center,
    ) {
        when {
            turn is Turn.Say -> {
                Pressable(hand::say) { myLine(turn.text) }
            }

            turn is Turn.Look -> {
                lookAway(hand) { LetItPass(talk.answerIn.waits, hand::letPass) }
            }

            talk.untimed -> {
                Pressable(hand::goOn) {
                    val quiet = Studio.colors.onSurfaceMedium
                    Text(Studio.lexicon.text(P64Words.GO_ON), Modifier.padding(space.space16), Studio.type.label, quiet)
                }
            }

            talk.note != null -> {
                Text(talk.note, style = Studio.type.narration, color = Studio.colors.onSurfaceMedium)
            }
        }
    }
}

/** It stands where it will be when he has said it: on the right, like everything that is his. */
@Composable
private fun myLine(text: String) =
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(Studio.dimens.space4), Alignment.End) {
        Text(Studio.lexicon.text(P64Words.TAP_TO_SAY), style = Studio.type.label, color = Studio.colors.accent)
        Text(text, style = Studio.type.header.copy(textAlign = TextAlign.End))
    }

/** What he could say. It never needs more than half of the foot: the rest is a scroll away. */
@Composable
private fun choices(
    turn: Turn.Choose,
    hand: TalkHand,
    modifier: Modifier,
    last: @Composable (Modifier) -> Unit,
) {
    val space = Studio.dimens
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(space.space16),
        Arrangement.spacedBy(space.space8),
    ) {
        val edge = Modifier.border(space.outline, Studio.colors.outline, Studio.shapes.card)
        for (option in turn.options) OptionChip(option.label, { hand.choose(option.index) }, edge, option.tried)
        last(edge)
    }
}
