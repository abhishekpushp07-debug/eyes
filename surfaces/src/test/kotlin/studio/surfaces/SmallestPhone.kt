@file:Suppress("MagicNumber") // Pixels of the smallest phone.

package studio.surfaces

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

/** The smallest phone we promise, without the bars of the system. */
internal const val WIDE = 360
internal const val TALL = 568

/** From the letters of most people to the largest that Android makes. */
internal val everyLetters = listOf(1f, 1.5f, 2f)

@Composable
internal fun smallestPhone(
    letters: Float,
    content: @Composable () -> Unit,
) = CompositionLocalProvider(LocalDensity provides Density(1f, letters)) {
    // The outer box takes the whole screen, whatever is around it, so that the inner one has the size of the phone.
    Box { Box(Modifier.size(WIDE.dp, TALL.dp)) { content() } }
}

/** What of it can be seen there. */
internal fun SemanticsNode.sight(): Rect = boundsInRoot.intersect(Rect(0f, 0f, WIDE.toFloat(), TALL.toFloat()))

/** Two taps in one place, as fast as a finger is. */
internal fun SpokenScreen.tapTwice(
    at: Offset,
    betweenMs: Long = 120,
) {
    touch(at)
    advance(betweenMs)
    touch(at)
    advance(betweenMs)
}

/** The words that are not there whole: cut off, or broken in their middle. */
internal fun List<TextLayoutResult>.maimed(): List<String> =
    filter { laid ->
        val words = laid.layoutInput.text.text
        val broken =
            (0 until laid.lineCount - 1).any { row ->
                val end = laid.getLineEnd(row)
                end in 1 until words.length && words[end - 1].isLetter() && words[end].isLetter()
            }
        broken || laid.hasVisualOverflow || (0 until laid.lineCount).any(laid::isLineEllipsized)
    }.map { it.layoutInput.text.text }.distinct()
