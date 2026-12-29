package studio.surfaces.answer

import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import studio.script.model.LexKeys
import studio.surfaces.card.HeavyChoice
import studio.ui.kit.Studio
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text

/**
 * Gives something final in two ways. Held, it is given when the button is full. Touched, it asks once more and the
 * second touch gives it, so a hand that cannot rest is not shut out and no hand gives it by mistake. No time runs.
 */
@Composable
internal fun HeldAnswer(
    label: String,
    modifier: Modifier = Modifier,
    give: () -> Unit,
) {
    val latest by rememberUpdatedState(give)
    val held = remember(label) { Held { latest() } }
    val scope = rememberCoroutineScope()
    val colors = Studio.colors
    val words = if (held.asked) Studio.lexicon.text(LexKeys.DECISION_CONFIRM) else label
    Pressable(
        onClick = held::touch,
        modifier =
            modifier
                .clip(Studio.shapes.pill)
                .border(Studio.dimens.outline, colors.accent, Studio.shapes.pill)
                .drawBehind { drawRect(colors.accent, size = size.copy(size.width * held.full), alpha = VEIL) }
                .filling(held, scope),
        description = words,
    ) {
        Text(
            words,
            Modifier.padding(horizontal = Studio.dimens.space16),
            Studio.type.label,
            colors.accent,
            maxLines = ONE,
        )
    }
}

private fun Modifier.filling(
    held: Held,
    scope: CoroutineScope,
): Modifier =
    pointerInput(held) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            val filling = scope.launch { held.fill() }
            waitForUpOrCancellation()
            filling.cancel()
            held.empty()
        }
    }

/** Counted by the clock and not by an animation: with animations switched off a touch would be a hold. */
@Stable
private class Held(
    private val give: () -> Unit,
) {
    var asked by mutableStateOf(false)
        private set
    var full by mutableFloatStateOf(EMPTY)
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
        if (asked && !given) give()
        asked = !asked && !given
        given = false
    }
}

private const val EMPTY = 0f
private const val FULL = 1f
private const val VEIL = 0.35f
private const val ONE = 1
