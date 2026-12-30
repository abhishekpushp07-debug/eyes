package studio.apps.calls

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.delay
import studio.script.model.words.P64Words
import studio.ui.kit.Studio
import studio.ui.phone.shell.PageBackHandler

private const val DEAF_MS = 400L
private const val FULL = 1f
private const val SHOWN = 2
private const val NOBODY = 0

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
                Column(Modifier.weight(FULL, fill = false)) {
                    captions(talk.words, Modifier.weight(FULL, fill = false), hand::goOn)
                    myTurn(talk, hand, face)
                }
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
            CallHeading(name, kind, leave) {
                if (time.waited == NOBODY) clockLine(time, talk.time) else waitsLine(name, time)
            }
        }

        Talk.Phase.Closed -> {
            CallHeading(name, lex.text(P64Words.ENDED, "time" to clock(talk.time.seconds)), leave)
        }
    }
}
