package studio.surfaces.timeline

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import studio.script.model.story.LaneId
import studio.script.model.words.P67Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Text

/** A bare stretch of a thread between two minutes, [height] dp high where the player can see all of it. */
internal class BareStretch(
    val lane: LaneId,
    val from: Double,
    val to: Double,
    val height: Double,
)

/** What the first night shows him. */
internal sealed interface NightHint {
    /** Said instead of shown: motion is reduced, or a hand could only point at the one silence there is to find. */
    data object Words : NightHint

    /** A finger comes, touches the thread where it is bare, feels it give, and lets go. No number appears. */
    class Hand(
        val bare: BareStretch,
    ) : NightHint {
        private val middle = (bare.from + bare.to) / HALF

        /** How dark the fingertip is. */
        fun ink(elapsed: Double): Double =
            minOf(elapsed / COMES, (GONE - elapsed) / (GONE - LEAVES)).coerceIn(NOTHING, WHOLE) * PALE

        /** How firmly it lies on the glass. */
        fun press(elapsed: Double): Double = ((elapsed - COMES) / (TOUCHES - COMES)).coerceIn(NOTHING, WHOLE)

        /** The minutes the bracket has reached. It never gets to an end: that is his to find. */
        fun span(elapsed: Double): ClosedFloatingPointRange<Double> {
            val part = ((elapsed - TOUCHES) / (LEAVES - TOUCHES)).coerceIn(NOTHING, WHOLE)
            val half = (bare.to - bare.from) / HALF * part * SHORT
            return middle - half..middle + half
        }

        companion object {
            const val GONE = 1_400.0
            private const val COMES = 250.0
            private const val TOUCHES = 400.0
            private const val LEAVES = 1_000.0
            private const val NOTHING = 0.0
            private const val WHOLE = 1.0
            private const val PALE = 0.6
            private const val SHORT = 0.6
            private const val HALF = 2.0
        }
    }
}

/** Shows the touch once in a title, on the first night with a bare stretch in sight. [tell] writes down that it was seen. */
internal class NightCoach(
    private var seen: Boolean,
    private val tell: () -> Unit,
) {
    fun open(
        bare: List<BareStretch>,
        still: Boolean,
    ): NightHint? {
        if (seen || bare.isEmpty()) return null
        seen = true
        tell()
        val fit = bare.filter { it.height >= FINGER }
        // The shortest is the least likely to be the one a question is about.
        return if (still || fit.size < CHOICE) NightHint.Words else NightHint.Hand(fit.minBy { it.to - it.from })
    }

    private companion object {
        const val CHOICE = 2
    }
}

/**
 * Lies over the board and takes no touch, so his own finger always reaches the thread; whoever holds the [hint] drops it
 * then. [spot] is where a minute of a thread lies on this layer. [gone] is called when the hand has left.
 */
@Composable
internal fun nightHint(
    hint: NightHint?,
    spot: (LaneId, Double) -> Offset,
    gone: () -> Unit,
) {
    when (hint) {
        null -> {
            return
        }

        NightHint.Words -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                val said =
                    Modifier
                        .background(
                            Studio.colors.surface2,
                            Studio.shapes.card,
                        ).padding(Studio.dimens.space12)
                Text(
                    Studio.lexicon.text(P67Words.COACH),
                    Modifier.padding(Studio.dimens.space16).then(said),
                    Studio.type.label,
                )
            }
        }

        is NightHint.Hand -> {
            hand(hint, spot, gone)
        }
    }
}

@Composable
private fun hand(
    hint: NightHint.Hand,
    spot: (LaneId, Double) -> Offset,
    gone: () -> Unit,
) {
    var elapsed by remember(hint) { mutableDoubleStateOf(START) }
    val leave by rememberUpdatedState(gone)
    LaunchedEffect(hint) {
        val start = withFrameNanos { it }
        while (elapsed < NightHint.Hand.GONE) withFrameNanos { elapsed = (it - start) / MILLI }
        leave()
    }
    val color = Studio.colors.onSurfaceHigh
    Canvas(Modifier.fillMaxSize()) {
        val now = elapsed
        val span = hint.span(now)
        val ink = hint.ink(now).toFloat()
        val (top, foot) = spot(hint.bare.lane, span.start) to spot(hint.bare.lane, span.endInclusive)
        drawLine(color, top, foot, THREAD.dp.toPx(), StrokeCap.Round, alpha = ink)
        val tip = (WIDE - (WIDE - TIP) * hint.press(now)).toFloat()
        drawCircle(color, tip.dp.toPx(), (top + foot) / HALF, ink)
    }
}

private const val START = 0.0
private const val MILLI = 1_000_000.0
private const val HALF = 2f
private const val THREAD = 3
private const val WIDE = 20.0
private const val TIP = 14.0
