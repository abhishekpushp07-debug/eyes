package studio.surfaces.unlock

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import studio.script.model.story.LockPad
import studio.script.model.words.P58Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text

/** A lock as the player sees it: what the glass shows, what a mistake costs. The code is nowhere near it. */
internal data class PadFace(
    val pad: LockPad,
    val minutes: Int,
)

/**
 * Nothing here sends itself. The player reads the glass, enters a code, sees the price and decides.
 * [change] applies its step to the newest state at once: a verdict may arrive while a finger is still drawing, and a
 * second tap on Try must find the hand empty, or one mistake would be paid twice.
 */
@Composable
internal fun unlockPad(
    face: PadFace,
    state: PadState,
    change: ((PadState) -> PadState) -> Unit,
    send: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lamp = rememberLamp()
    val feel = LocalHapticPlayer.current
    val tick = Studio.haptics.tick
    val edit = { step: (PadState) -> PadState ->
        change { old -> step(old).also { if (it.keys.size > old.keys.size) feel?.invoke(tick) } }
    }
    Column(
        modifier.padding(horizontal = Studio.dimens.space24, vertical = Studio.dimens.space12),
        verticalArrangement = Arrangement.spacedBy(Studio.dimens.space12, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (!state.pattern) entered(state)
        price(face, state.slip)
        if (state.pattern) {
            patternGrid(face.pad.marks, state, lamp, edit, Modifier.weight(SHARE, fill = false).widthIn(max = grid))
        } else {
            digitRows(face.pad.marks, lamp) { digit -> edit { it.press(digit) } }
        }
        padActions(state, edit) {
            var attempt: PadTry? = null
            change { newest -> newest.decided().also { attempt = newest.attempt() } }
            (attempt as? PadTry.Send)?.let { send(it.code) }
        }
    }
}

@Composable
private fun entered(state: PadState) {
    val words =
        Studio.lexicon.text(
            P58Words.PAD_ENTERED,
            "count" to state.keys.size.toString(),
            "length" to state.length.toString(),
        )
    Row(
        Modifier.liveRegion(polite = true).clearAndSetSemantics { contentDescription = words },
        horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space12),
    ) {
        repeat(state.length) { place ->
            val ink = Studio.colors.onSurfaceHigh
            val shape = Studio.shapes.pill
            val face = if (place < state.keys.size) Modifier.background(ink, shape) else Modifier
            Box(Modifier.size(slot).border(Studio.dimens.outline, ink, shape).then(face))
        }
    }
}

/** One line for the price and for what cost nothing. It keeps its height, so no key moves under a finger. */
@Composable
private fun price(
    face: PadFace,
    slip: PadTry?,
) {
    val words = Studio.lexicon
    val line =
        when (slip) {
            PadTry.KnownWrong -> words.text(P58Words.PAD_KNOWN)
            PadTry.TooShort -> words.text(P58Words.PAD_DOTS, "count" to LockPad.SHORTEST.toString())
            else -> words.text(P58Words.PAD_PRICE, "minutes" to face.minutes.toString())
        }
    val ink = if (slip == null) Studio.colors.onSurfaceMedium else Studio.colors.onSurfaceHigh
    BasicText(
        line,
        Modifier.fillMaxWidth().liveRegion(polite = true),
        style = Studio.type.label.copy(color = ink, textAlign = TextAlign.Center),
        minLines = PRICE_LINES,
        maxLines = PRICE_LINES,
    )
}

/** Keys of 72 dp that shrink together on a short screen, never under a safe target. */
@Composable
private fun ColumnScope.digitRows(
    marks: List<Int>,
    lamp: () -> Float,
    press: (Int) -> Unit,
) {
    digits.forEachIndexed { row, keys ->
        Row(
            Modifier.weight(SHARE, fill = false).heightIn(min = Studio.dimens.minTouchTarget, max = key),
            horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space24),
        ) {
            keys.forEach { digit ->
                val column = if (digit == ZERO) MIDDLE else digit.dec() % PadState.SIDE
                val mark = marks.count { it == digit }
                Pressable(
                    { press(digit) },
                    Modifier
                        .fillMaxHeight()
                        .aspectRatio(SQUARE)
                        .background(Studio.colors.surface1, Studio.shapes.pill)
                        .fingerMark(mark, Studio.colors.onSurfaceHigh, lampPlace(row, column, digits.size), lamp),
                    description = keyName(digit.toString(), mark),
                ) {
                    Text(digit.toString(), style = Studio.type.title, color = Studio.colors.onSurfaceHigh)
                }
            }
        }
    }
}

@Composable
private fun padActions(
    state: PadState,
    edit: ((PadState) -> PadState) -> Unit,
    decide: () -> Unit,
) {
    val words = Studio.lexicon
    Row(
        Modifier.widthIn(max = grid).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space12),
    ) {
        val back = if (state.pattern) P58Words.PAD_CLEAR else P58Words.PAD_DELETE
        QuietButton(
            words.text(back),
            { edit { if (it.pattern) it.cleared() else it.delete() } },
            Modifier.weight(SHARE),
            enabled = state.keys.isNotEmpty(),
        )
        PrimaryButton(words.text(P58Words.PAD_TRY), decide, Modifier.weight(SHARE), enabled = state.attempt() != null)
    }
}

@Composable
private fun keyName(
    key: String,
    marks: Int,
): String =
    when (marks) {
        CLEAN -> key
        TOUCHED -> Studio.lexicon.text(P58Words.KEY_MARKED, "key" to key)
        else -> Studio.lexicon.text(P58Words.KEY_WORN, "key" to key)
    }

private const val ZERO = 0
private const val MIDDLE = 1
private const val CLEAN = 0
private const val TOUCHED = 1
private const val SHARE = 1f
private const val SQUARE = 1f
private const val PRICE_LINES = 2
private const val LAST_DIGIT = 9
private const val KEY_DP = 72
private const val SLOT_DP = 14
private const val GRID_DP = 264
private val digits = (MIDDLE..LAST_DIGIT).chunked(PadState.SIDE) + listOf(listOf(ZERO))
private val key = KEY_DP.dp
private val slot = SLOT_DP.dp
private val grid = GRID_DP.dp
