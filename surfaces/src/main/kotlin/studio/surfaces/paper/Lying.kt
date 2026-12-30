package studio.surfaces.paper

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import studio.script.model.story.PaperBox
import studio.ui.phone.paper.Cut
import studio.ui.phone.paper.Laid
import kotlin.math.roundToInt

/** How the two cuts of every pair on the strip lie on one another. Found while the second cut still flies. */
@Stable
internal class Lying(
    private val table: HandTable,
    private val apart: Float,
) {
    private val known = mutableStateMapOf<Pair<PaperBox, PaperBox>, Laid>()

    /** How large the cuts are is known at once. How they lie on one another is searched for. */
    fun of(trait: String): Laid = boxes(trait).let { known[it] ?: Laid(height = it.tall(apart)) }

    suspend fun find(
        first: ImageBitmap,
        second: ImageBitmap,
    ) {
        for (pair in table.strip.pairs.map(::boxes)) {
            if (pair !in known) known[pair] = lie(first, second, pair) { withFrameNanos {} }
        }
    }

    private fun boxes(trait: String) = table.box(Cut(trait, false)) to table.box(Cut(trait, true))
}

@Composable
internal fun PaperDesk.lying(
    papers: List<DrawnPaper>,
    table: HandTable,
): Lying {
    val (first, second) = papers.map { paper -> paper.scan?.let { image(it) } }
    val (shape, other) = papers.map { it.ratio(image) }
    val lying = remember(table, shape / other) { Lying(table, shape / other) }
    LaunchedEffect(lying, table.strip, first, second) {
        if (first != null && second != null) lying.find(first, second)
    }
    return lying
}

/** Both sheets are as wide as their window, so a cell is the same part of the width on both. */
internal suspend fun lie(
    first: ImageBitmap,
    second: ImageBitmap,
    boxes: Pair<PaperBox, PaperBox>,
    turn: suspend () -> Unit,
): Laid {
    val cell = (boxes.first.height * first.height / first.width / CELLS).toFloat()
    val apart = first.run { width.toFloat() / height } / second.run { width.toFloat() / height }
    return lay(first.ink(boxes.first, cell), second.ink(boxes.second, cell), boxes.tall(apart), turn)
}

/** The height of the second cut in heights of the first. The first sheet is [apart] times as wide for its height as the second. */
private fun Pair<PaperBox, PaperBox>.tall(apart: Float): Float = (second.height / first.height).toFloat() * apart

private fun ImageBitmap.ink(
    place: PaperBox,
    cell: Float,
): Ink {
    val wide = (place.width * width).roundToInt().coerceAtLeast(ONE)
    val tall = (place.height * height).roundToInt().coerceAtLeast(ONE)
    val left = (place.x * width).roundToInt().coerceAtMost(width - wide)
    val top = (place.y * height).roundToInt().coerceAtMost(height - tall)
    // The pictures of a pack lie in the memory of the graphics chip. Only a copy can be read.
    val cut = Bitmap.createBitmap(asAndroidBitmap(), left, top, wide, tall).copy(Bitmap.Config.ARGB_8888, false)
    val pixels = IntArray(wide * tall)
    cut.getPixels(pixels, NONE, wide, NONE, NONE, wide, tall)
    return Ink.of(pixels, wide, cell * width)
}

private const val NONE = 0
private const val ONE = 1
private const val CELLS = 36
