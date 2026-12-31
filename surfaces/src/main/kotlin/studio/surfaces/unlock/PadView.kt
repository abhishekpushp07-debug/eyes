package studio.surfaces.unlock

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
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
    /** Zero: nobody counts them, and nothing is said about a price. */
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
    // A key beats under the finger like every button. A stroke has no button, so each dot that it takes beats here.
    val draw = { step: (PadState) -> PadState ->
        change { old -> step(old).also { if (it.keys.size > old.keys.size) feel?.invoke(tick) } }
    }
    val decide: () -> Unit = {
        var attempt: PadTry? = null
        change { newest -> newest.decided().also { attempt = newest.attempt() } }
        (attempt as? PadTry.Send)?.let { send(it.code) }
    }
    padPage(modifier) {
        if (!state.pattern) entered(state)
        price(face, state.slip)
        if (state.pattern) {
            patternGrid(face.pad.marks, state, lamp, draw, Modifier.keys(PadState.SIDE, DOT_ROOM))
        } else {
            digitRows(face.pad.marks, lamp) { digit -> change { it.press(digit) } }
        }
        padActions(state, change, decide)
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

/** The price and what cost nothing, in one place that is high enough for either, so no key moves under a finger. */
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
            else -> if (face.minutes > FREE) words.text(P58Words.PAD_PRICE, "minutes" to "${face.minutes}") else ""
        }
    val ink = if (slip == null) Studio.colors.onSurfaceMedium else Studio.colors.onSurfaceHigh
    BasicText(
        line,
        Modifier.fillMaxWidth().liveRegion(polite = true),
        style = Studio.type.label.copy(color = ink, textAlign = TextAlign.Center),
        minLines = PRICE_LINES,
    )
}

@Composable
private fun digitRows(
    marks: List<Int>,
    lamp: () -> Float,
    press: (Int) -> Unit,
) {
    digits.forEachIndexed { row, keys ->
        Row(
            Modifier.keys(ONE_ROW, KEY_DP),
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
private const val FREE = 0
private const val PRICE_LINES = 2
private const val LAST_DIGIT = 9
private const val SLOT_DP = 14
private const val ONE_ROW = 1
private const val KEY_DP = 72
private const val DOT_ROOM = 88
private const val GRID_DP = 264
private val digits = (MIDDLE..LAST_DIGIT).chunked(PadState.SIDE) + listOf(listOf(ZERO))
private val slot = SLOT_DP.dp
private val grid = GRID_DP.dp
