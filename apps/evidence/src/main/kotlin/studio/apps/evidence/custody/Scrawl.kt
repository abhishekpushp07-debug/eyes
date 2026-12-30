package studio.apps.evidence.custody

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle

/** A name that he cannot read yet. The same stranger always signs with the same line. */
@Composable
internal fun scrawl(
    hand: Int,
    pen: TextStyle,
) {
    val em = with(LocalDensity.current) { pen.fontSize.toDp() }
    val line = remember(hand) { PathParser().parsePathString(signatures[hand % signatures.size]).toPath() }
    Canvas(Modifier.size(em * WIDE, em)) {
        scale(size.height / EM, Offset.Zero) {
            drawPath(line, pen.color, style = Stroke(NIB, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** Drawn in a box of 70 by 20. More strangers than this on one label would be a crowd. */
private val signatures =
    listOf(
        "M3,16 C6,2 13,-1 12,7 C11,16 4,15 8,9 C13,3 15,10 16,14 C18,8 21,8 21,14 C23,7 27,9 26,14 C30,9 33,13 40,12 L66,10",
        "M4,3 L4,16 M2,5 C16,-2 18,9 5,10 C14,11 16,17 22,13 C26,9 28,15 32,13 C35,2 39,1 37,13 C44,10 48,14 62,11 M10,19 L52,17",
        "M14,3 C2,1 2,9 9,9 C16,10 12,18 3,15 M18,13 C20,8 24,8 23,13 C28,9 28,18 24,19 C22,14 33,12 38,13 C46,9 50,15 67,7",
        "M3,15 L9,2 L14,15 M5,11 C12,7 18,12 21,14 C23,3 26,2 25,14 C28,9 31,9 31,14 C37,11 39,14 42,13 M46,5 L58,17 M58,4 L47,17",
        "M3,4 C20,0 10,18 6,16 C2,13 18,8 22,13 C24,9 27,10 27,13 C30,17 30,19 28,19 C27,15 36,12 41,13 C43,9 46,10 46,13 L64,13",
        "M4,2 C2,20 14,18 13,3 C13,12 17,16 20,12 C22,9 24,10 24,14 C28,9 30,16 36,12 C39,16 43,8 46,14 M3,19 C20,16 40,20 65,16",
    )
private const val WIDE = 3.5f
private const val EM = 20f
private const val NIB = 1.3f
