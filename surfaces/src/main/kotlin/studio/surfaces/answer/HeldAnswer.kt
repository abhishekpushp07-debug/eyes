package studio.surfaces.answer

import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import studio.script.model.LexKeys
import studio.surfaces.card.HeavyChoice
import studio.ui.kit.Studio
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text

/** The one open "really?" of a page. It is about one answer and is gone with the next touch on anything else. */
@Stable
internal class Asked {
    var about by mutableStateOf<Any?>(null)
        internal set
    internal var button: LayoutCoordinates? = null
    internal var page: LayoutCoordinates? = null

    internal fun touched(at: Offset) {
        val own = button?.takeIf { it.isAttached }?.boundsInRoot()
        val here = page?.takeIf { it.isAttached }?.localToRoot(at)
        if (own == null || here == null || here !in own) about = null
    }
}

/** Stands around everything that can be touched instead of answering. */
internal fun Modifier.forgets(asked: Asked): Modifier =
    onPlaced { asked.page = it }.pointerInput(asked) {
        awaitEachGesture { asked.touched(awaitFirstDown(false, PointerEventPass.Initial).position) }
    }

/**
 * Gives something final in two ways. Held, it is given when the button is full. Touched, it asks once more and the
 * second touch gives it, so a hand that cannot rest is not shut out and no hand gives it by mistake. No time runs. The
 * question is about one [answer]: with another one it has not been asked yet.
 */
@Composable
internal fun <Answer : Any> HeldAnswer(
    label: String,
    answer: Answer,
    asked: Asked,
    modifier: Modifier = Modifier,
    give: (Answer) -> Unit,
) {
    val latest by rememberUpdatedState(give)
    val held = remember(answer, asked) { Held(answer, asked) { latest(answer) } }
    val scope = rememberCoroutineScope()
    val color = Studio.colors.accent
    val words = if (asked.about == answer) Studio.lexicon.text(LexKeys.DECISION_CONFIRM) else label
    Pressable(
        onClick = held::touch,
        modifier =
            modifier
                .onPlaced { asked.button = it }
                .clip(Studio.shapes.pill)
                .border(Studio.dimens.outline, color, Studio.shapes.pill)
                .drawBehind { drawRect(color, size = size.copy(size.width * held.full), alpha = VEIL) }
                .filling(held, scope),
        description = words,
    ) {
        Text(
            words,
            Modifier.padding(Studio.dimens.space12, Studio.dimens.space4),
            Studio.type.label.copy(textAlign = TextAlign.Center),
            color,
            maxLines = LINES,
        )
    }
}

/** Everything that can be done with one answer: side by side, and with large letters below one another. */
@Composable
internal fun AnswerChoices(
    modifier: Modifier = Modifier,
    choices: @Composable () -> Unit,
) {
    FlowRow(
        modifier.fillMaxWidth(),
        Arrangement.SpaceEvenly,
        Arrangement.spacedBy(Studio.dimens.space8, Alignment.CenterVertically),
        Alignment.CenterVertically,
    ) { choices() }
}

/**
 * Fills while a finger rests on it. Whatever takes the finger or the page away ends that, and [early] is told how far it had
 * come.
 */
internal fun Modifier.filling(
    held: Held,
    scope: CoroutineScope,
    early: (Float) -> Unit = {},
): Modifier =
    pointerInput(held) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            val filling = scope.launch { held.fill() }
            try {
                val _ = waitForUpOrCancellation()
            } finally {
                filling.cancel()
                val far = held.full
                held.empty()
                if (far > EMPTY && far < FULL) early(far)
            }
        }
    }

/** Counted by the clock and not by an animation: with animations switched off a touch would be a hold. */
@Stable
internal class Held(
    private val answer: Any,
    private val asked: Asked,
    begun: Float = EMPTY,
    private val give: () -> Unit,
) {
    var full by mutableFloatStateOf(begun)
        private set
    private var given = false

    suspend fun fill() {
        given = false
        val since = withFrameMillis { it }
        while (full < FULL) {
            full = withFrameMillis { (it - since).toFloat() / HeavyChoice.HOLD_MS }.coerceAtMost(FULL)
        }
        given = true
        give()
    }

    fun empty() {
        full = EMPTY
    }

    fun touch() {
        val sure = asked.about == answer
        asked.about = answer.takeIf { !sure && !given }
        if (sure && !given) give()
        given = false
    }
}

private const val LINES = 2
private const val EMPTY = 0f
private const val FULL = 1f
private const val VEIL = 0.35f
