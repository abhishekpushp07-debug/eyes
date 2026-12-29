package studio.surfaces.bench

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.script.model.story.SoundBench
import studio.script.model.words.P62Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.SecondaryButton
import studio.ui.kit.components.Text

/** A pin on the recording. It stands on a column of the picture, so that eye, ear and answer mean the same 20 ms. */
internal data class Mark(
    val pinMs: Long? = null,
    val round: Boolean = false,
    private val tried: Set<Long> = emptySet(),
) {
    /** The place under the line was an answer once and was wrong. The pin is hollow there; it says so and forbids nothing. */
    val hollow: Boolean get() = pinMs in tried

    fun set(
        atMs: Long,
        lengthMs: Long,
    ): Mark = copy(pinMs = atMs.coerceIn(START, lengthMs - NEXT).let { it - it % SoundBench.FRAME_MS })

    fun nudged(
        tenths: Int,
        lengthMs: Long,
    ): Mark = if (pinMs == null) this else set(pinMs + tenths * TENTH_MS, lengthMs)

    /** The key answers while the pin is what the player looks at or hears. Elsewhere it sets the pin anew. */
    fun answersAt(placeMs: Long): Boolean =
        pinMs != null && (round || SoundBench.frameAt(placeMs) == SoundBench.frameAt(pinMs))

    /** One second on each side of the pin. */
    fun span(lengthMs: Long): LongRange? =
        pinMs?.let { (it - SECOND_MS).coerceAtLeast(START)..(it + SECOND_MS).coerceAtMost(lengthMs) }

    fun missed(): Mark = if (pinMs == null) this else copy(tried = tried + pinMs)
}

/**
 * One wide key: first it sets the pin, then it gives the answer and says which. The small keys come with the pin and lie to
 * its left and right as earlier and later lie on the strip, in every language.
 */
@Composable
internal fun markBar(
    desk: BenchDesk,
    answer: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val answers by remember(desk) { derivedStateOf { desk.mark.answersAt(desk.reel.placeMs) } }
    val meant by rememberMeant(answers)
    val pin = desk.mark.pinMs
    val words = Studio.lexicon
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier.fillMaxWidth().heightIn(min = barHeight()),
            Arrangement.spacedBy(Studio.dimens.space8),
            Alignment.CenterVertically,
        ) {
            if (pin == null || !answers) {
                SecondaryButton(words.text(P62Words.MARK), desk::pin, Modifier.weight(WHOLE))
            } else {
                smallKey(P62Words.EARLIER, { desk.nudge(-NEXT) }) { step("−0.1") }
                val spoken = words.text(P62Words.ANSWER, "place" to words.spokenPlace(pin))
                PrimaryButton(
                    words.text(P62Words.ANSWER, "place" to written(pin)),
                    { if (meant) answer(pin) },
                    Modifier.weight(WHOLE).semantics { contentDescription = spoken },
                )
                smallKey(P62Words.LATER, { desk.nudge(NEXT) }) { step("+0.1") }
            }
            if (pin != null && desk.run != BenchRun.BROKEN) roundKey(desk)
        }
    }
}

/** A double tap must not bring a key under the finger and answer with it in one go. */
@Composable
internal fun rememberMeant(shown: Any?): State<Boolean> =
    produceState(false, shown) {
        value = false
        delay(MEANT_MS)
        value = true
    }

/** After a miss the key steps back like the hollow pin, and still answers. */
@Composable
internal fun answerKey(
    label: String,
    wrong: Boolean,
    shown: Any = label,
    press: () -> Unit,
) {
    val meant by rememberMeant(shown)
    val act = { if (meant) press() }
    if (wrong) {
        SecondaryButton(
            label,
            act,
            Modifier.fillMaxWidth(),
        )
    } else {
        PrimaryButton(label, act, Modifier.fillMaxWidth())
    }
}

/** As high without a key as with one: enlarged, the answer takes its [lines], and no fader may move for it. */
@Composable
internal fun barHeight(lines: Int = ANSWER_LINES): Dp =
    with(LocalDensity.current) {
        val line =
            Studio.type.label.lineHeight
                .toDp()
        val key = line * (if (fontScale > WHOLE) lines else NEXT) + Studio.dimens.space12 + Studio.dimens.space12
        maxOf(key, Studio.dimens.minTouchTarget)
    }

@Composable
private fun step(text: String) = Text(text, style = Studio.type.label, color = Studio.colors.accent, maxLines = NEXT)

/** "Round and round": the ear needs the same second again and again. Away from the pin it leads back to it. */
@Composable
private fun roundKey(desk: BenchDesk) {
    val on = desk.mark.round
    val color = Studio.colors.accent
    val face = if (on) Modifier.background(Studio.colors.surface3, Studio.shapes.pill) else Modifier
    smallKey(P62Words.ROUND, desk::goRound, face.semantics { selected = on }) {
        Spacer(Modifier.size(Studio.dimens.space24).drawBehind { circling(color) })
    }
}

@Composable
private fun smallKey(
    name: String,
    press: () -> Unit,
    modifier: Modifier = Modifier,
    face: @Composable () -> Unit,
) {
    Pressable(press, modifier, description = Studio.lexicon.text(name)) { face() }
}

/** A way that goes round a point. */
private fun DrawScope.circling(color: Color) {
    val pen = Stroke(size.width / PEN)
    val edge = size.width / EDGE
    val round = Size(size.width - edge * HALF, size.height - edge * HALF)
    drawArc(color, OPEN_AT, OPEN_FOR, false, Offset(edge, edge), round, style = pen)
    drawCircle(color, pen.width * WIDE_POINT)
    val tip = Offset(size.width - edge, size.height / HALF)
    drawLine(color, tip, tip + Offset(-edge * WIDE_POINT, -edge), pen.width)
    drawLine(color, tip, tip + Offset(edge * FLAT, -edge * WIDE_POINT), pen.width)
}

/** As over the line: 1:23.4 */
internal fun written(ms: Long): String {
    val tenths = ms / TENTH_MS
    val seconds = (tenths / TEN % SIXTY).toString().padStart(CLOCK_DIGITS, '0')
    return "${tenths / TEN / SIXTY}:$seconds.${tenths % TEN}"
}

private const val MEANT_MS = 400L
private const val CLOCK_DIGITS = 2
private const val TEN = 10
private const val SIXTY = 60
private const val PEN = 13f
private const val EDGE = 7f
private const val OPEN_AT = 40f
private const val OPEN_FOR = 320f
private const val WIDE_POINT = 1.3f
private const val FLAT = 0.6f
private const val ANSWER_LINES = 2
