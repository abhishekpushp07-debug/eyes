package studio.ui.kit.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import studio.ui.kit.Studio
import studio.ui.kit.tokens.MotionTokens

/**
 * A bracket between two lines, on its way out of the finger. It goes up and down with one speed, so the nearer line is
 * bitten first and the hand feels how far the other one is.
 */
@Stable
internal class PaperBracket(
    marked: Int?,
) {
    var gap: Int? by mutableStateOf(marked)

    /** Where the finger was, from the top of the page. Null: the middle. */
    var finger: Float? = null

    /** How much of the way it has come. */
    var part by mutableFloatStateOf(FULL)

    fun span(
        from: Float,
        to: Float,
    ): ClosedFloatingPointRange<Float> {
        val at = (finger ?: ((from + to) / BOTH)).coerceIn(from, to)
        val length = maxOf(at - from, to - at) * (FULL - (FULL - part) * (FULL - part))
        return maxOf(from, at - length)..minOf(to, at + length)
    }

    /** How many lines it has bitten. */
    fun bites(
        from: Float,
        to: Float,
    ): Int = span(from, to).let { now -> listOf(now.start <= from, now.endInclusive >= to).count { it } }

    companion object {
        const val START = 0f
        const val FULL = 1f
        const val NONE = 0
        private const val BOTH = 2
        const val GROWS_MS = 180
    }
}

/** A mark that was there before the page came stands there. A new one grows, with a tick at every line it reaches. */
@Composable
internal fun rememberBracket(
    marked: Int?,
    ends: (gap: Int) -> Pair<Float, Float>,
): PaperBracket {
    val bracket = remember { PaperBracket(marked) }
    val still = Studio.reduceMotion
    val tick = rememberTick()
    LaunchedEffect(marked) {
        if (marked == bracket.gap) return@LaunchedEffect
        bracket.gap = marked
        bracket.part = if (still) PaperBracket.FULL else PaperBracket.START
        if (marked == null) return@LaunchedEffect
        if (still) return@LaunchedEffect tick()
        val (from, to) = ends(marked)
        var bitten = PaperBracket.NONE
        animate(
            PaperBracket.START,
            PaperBracket.FULL,
            animationSpec = MotionTokens.timed(PaperBracket.GROWS_MS, LinearEasing),
        ) { part, _ ->
            bracket.part = part
            repeat(bracket.bites(from, to) - bitten) { tick() }
            bitten = bracket.bites(from, to)
        }
    }
    return bracket
}
