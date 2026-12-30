package studio.surfaces.statement

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import studio.kernel.Lexicon
import studio.surfaces.answer.Asked
import studio.surfaces.answer.Held
import studio.surfaces.answer.filling
import studio.surfaces.hearing.COLUMN
import studio.surfaces.hearing.END
import studio.surfaces.hearing.HAIR
import studio.surfaces.hearing.START
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.kit.tokens.MotionTokens
import studio.ui.phone.glass.LocalGlass

/** Who signs under the page. The pen lies [ready] over the line when no other line is open; [time] is the hour at which he signed. */
@Immutable
internal data class Signature(
    val name: String,
    val ready: Boolean = false,
    val time: String? = null,
) {
    val signed: Boolean get() = time != null

    /** It is asked of him now. */
    val waits: Boolean get() = ready && !signed
}

/**
 * Where his name goes. Held, it is written for as long as he holds, and it stands when the last letter does. Whoever lets go too
 * early leaves a stroke that fades. Touched, it asks once more, so a hand that cannot rest signs too, and no hand by mistake.
 * While another line is open a touch only brings the pen here. [begun] is how much of his name stands there already.
 */
@Composable
internal fun signatureLine(
    signature: Signature,
    look: StatementLook,
    reach: () -> Unit,
    sign: () -> Unit,
    begun: Float = START,
) {
    val asked = remember(signature.ready) { Asked() }
    val latest by rememberUpdatedState(sign)
    val finger = remember { Finger() }
    val held =
        remember(asked) {
            Held(asked, asked, begun) {
                finger.gives()
                latest()
            }
        }
    val left = remember { Left() }
    val sight = remember { BringIntoViewRequester() }
    LaunchedEffect(signature.ready) { if (signature.ready) sight.bringIntoView() }
    val sure = asked.about != null
    val spoken = signature.spoken(sure, Studio.lexicon)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = COLUMN.dp)
            .bringIntoViewRequester(sight)
            .followed(finger)
            .then(signature.hands(held, left) { if (!finger.gave) reach() })
            .semantics(mergeDescendants = true) {
                contentDescription = spoken
                if (sure || signature.signed) liveRegion = LiveRegionMode.Polite
            },
    ) {
        name(signature, look, held, left, sure)
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
            Text(signature.name, Modifier.weight(END), look.printed, look.ink.quiet)
            signature.time?.let { Text(it, Modifier, look.title, look.ink.words) }
        }
    }
}

/** The line itself. In pencil what it waits for, and over that his name, as far as he has come with it. */
@Composable
private fun name(
    signature: Signature,
    look: StatementLook,
    held: Held,
    left: Left,
    sure: Boolean,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Studio.dimens.minTouchTarget + COLUMN.dp)
            .ruled(signature, look)
            .clearAndSetSemantics {},
        Alignment.BottomStart,
    ) {
        if (signature.waits) {
            val hint = Studio.lexicon.text(if (sure) SURE else HOLD)
            Text(hint, Modifier.givesWay(held, left), look.pencil, look.ink.quiet)
        }
        Text(signature.name, Modifier.byHand(signature.signed, held, left), look.hand, look.ink.own)
    }
}

private fun Signature.spoken(
    sure: Boolean,
    lexicon: Lexicon,
): String =
    when {
        time != null -> lexicon.text(SIGNED, "name" to name, "time" to time)
        sure -> lexicon.text(SURE)
        else -> lexicon.text(SIGN)
    }

@Composable
private fun Signature.hands(
    held: Held,
    left: Left,
    reach: () -> Unit,
): Modifier {
    val scope = rememberCoroutineScope()
    val still = Studio.reduceMotion
    // Somebody calls. The page steps aside, and what he has begun does not go on behind the call.
    val aside = LocalGlass.current?.called == true
    return when {
        signed || aside -> {
            Modifier
        }

        !ready -> {
            Modifier.clickable(onClickLabel = Studio.lexicon.text(OPEN), role = Role.Button, onClick = reach)
        }

        else -> {
            Modifier
                .clickable(
                    role = Role.Button,
                    onClick = held::touch,
                ).filling(held, scope) { far -> if (!still) scope.launch { left.fade(far) } }
        }
    }
}

private fun Modifier.ruled(
    signature: Signature,
    look: StatementLook,
): Modifier =
    drawWithContent {
        drawContent()
        val foot = Offset(size.width, size.height)
        val ink = if (signature.waits) look.ink.own else look.ink.hair
        drawLine(ink, foot.copy(x = START), foot, (if (signature.waits) PEN else HAIR.toFloat()).dp.toPx())
    }

/** Two things cannot be read on one line. */
private fun Modifier.givesWay(
    held: Held,
    left: Left,
): Modifier = graphicsLayer { alpha = if (held.full > START) START else END - left.alpha }

/** As much of the name as he has written. */
private fun Modifier.byHand(
    signed: Boolean,
    held: Held,
    left: Left,
): Modifier =
    graphicsLayer { alpha = if (signed || held.full > START) END else left.alpha }.drawWithContent {
        val far = if (signed) END else maxOf(held.full, left.far)
        clipRect(right = size.width * far) { this@drawWithContent.drawContent() }
    }

/** The finger that has just signed still lies there. When it goes up that is no touch of its own, whatever the line has become. */
private class Finger {
    private var down = false
    var gave = false
        private set

    fun lands() {
        down = true
        gave = false
    }

    fun gives() {
        gave = down
    }

    fun leaves() {
        down = false
        gave = false
    }
}

/** Sees every finger before and after the line does, and takes none from it. */
private fun Modifier.followed(finger: Finger): Modifier =
    pointerInput(finger) {
        awaitEachGesture {
            val _ = awaitFirstDown(requireUnconsumed = false, PointerEventPass.Initial)
            finger.lands()
            try {
                do {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                } while (event.changes.any { it.pressed })
            } finally {
                finger.leaves()
            }
        }
    }

/** The beginning of a name that nobody finished. It is seen for a moment, and then the line is empty again. */
@Stable
private class Left {
    var far by mutableFloatStateOf(START)
        private set
    private val fading = Animatable(START)
    val alpha: Float get() = fading.value

    suspend fun fade(from: Float) {
        far = from
        fading.snapTo(END)
        fading.animateTo(START, MotionTokens.timed(WRITING_MS))
        far = START
    }
}

private const val SIGN = "statement.sign"
private const val HOLD = "statement.sign.hold"
private const val SURE = "statement.sign.sure"
private const val SIGNED = "statement.signed"
private const val PEN = 1.5f
