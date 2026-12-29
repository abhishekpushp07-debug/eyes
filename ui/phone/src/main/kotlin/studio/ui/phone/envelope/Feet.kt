package studio.ui.phone.envelope

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.engine.query.CaseFile
import studio.engine.query.Cases
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.script.model.words.P72Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.kit.tokens.MotionTokens

/** The story asks him to open an answer that he put away. It stands at the foot of the conversation until his finger comes. */
@Composable
public fun WaitingEnvelope(
    session: TitleSession,
    frame: SessionState,
    open: () -> Unit,
) {
    // Two of them may follow each other in one conversation, and nothing of the first one stays for the second.
    key(session, frame.interaction?.index) {
        val envelope by produceState<CaseFile.Envelope?>(null, frame) {
            if (value == null) value = Cases.envelope(session, frame)
        }
        val hint = rememberSaveable(saver = Hint.saver) { Hint() }
        LaunchedEffect(hint) { hint.wait() }
        ClosedEnvelope(envelope?.day(), hint.shown) {
            hint.touch()
            open()
        }
    }
}

/** One thing to do, and one thing to hear: its day, and that it can be opened. The place of the [hint] is always kept. */
@Composable
internal fun ClosedEnvelope(
    day: String?,
    hint: Boolean,
    open: () -> Unit,
) {
    val finger = Studio.lexicon.text(P72Words.FINGER)
    val label = listOfNotNull(day, finger).joinToString(". ")
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = open)
            .padding(Studio.dimens.space16)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
                onClick {
                    open()
                    true
                }
            },
        Arrangement.spacedBy(Studio.dimens.space8),
        Alignment.CenterHorizontally,
    ) {
        Envelope(day, { Seal.CLOSED })
        Text(finger, Modifier.alpha(if (hint) SEEN else HIDDEN), style = Studio.type.body)
    }
}

/**
 * What he has just said is put away over the foot of the conversation. The seal stands in the story before this begins, so
 * the picture may be missed, ended by a tap or lost with the app, and the story goes on beneath it.
 */
@Composable
public fun BoxScope.SealingEnvelope(session: TitleSession) {
    val drawer = rememberSaveable(saver = PutAway.saver) { PutAway() }
    LaunchedEffect(session, drawer) {
        session.state.collect { frame ->
            val waits = frame.interaction?.tool == Cases.ENVELOPE
            if (!waits) drawer.see(Cases.envelope(session, frame))
        }
    }
    val envelope = drawer.shown ?: return
    Folding(envelope.day(), envelope.said, Modifier.align(Alignment.BottomCenter), drawer::done)
}

@Composable
internal fun Folding(
    day: String?,
    words: String?,
    modifier: Modifier = Modifier,
    done: () -> Unit,
) {
    val fold = remember(day, words) { Animatable(Seal.OPEN) }
    val gone = remember(day, words) { Animatable(Seal.OPEN) }
    val stills = Studio.reduceMotion
    LaunchedEffect(fold) {
        fold.animateTo(Seal.CLOSED, MotionTokens.timed(Seal.MS, LinearEasing))
        delay(STANDS_MS)
        gone.animateTo(Seal.CLOSED, MotionTokens.timed(LEAVES_MS))
        done()
    }
    Envelope(
        day,
        { if (stills) Seal.still(fold.value) else fold.value },
        modifier
            .padding(bottom = ABOVE.dp)
            .graphicsLayer { alpha = Seal.CLOSED - gone.value }
            .pointerInput(done) { detectTapGestures { done() } },
        words,
    )
}

/** The words of its day, if that day has a number. */
@Composable
public fun CaseFile.Envelope.day(): String? = day?.let { Studio.lexicon.text(P72Words.DAY, "number" to it.toString()) }

private const val SEEN = 1f
private const val HIDDEN = 0f
private const val STANDS_MS = 700L
private const val LEAVES_MS = 150
private const val ABOVE = 72
