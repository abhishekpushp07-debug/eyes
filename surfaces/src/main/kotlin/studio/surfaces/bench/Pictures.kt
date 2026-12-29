package studio.surfaces.bench

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.flow.collectLatest
import studio.kernel.AssetId
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench

/** Reads the pictures of the layers out of the pack, away from the main thread. */
public fun interface BenchPictures {
    /**
     * Some [rows] of a folded [picture], each 2000 columns and 128 pixels before it is made [shrink] times smaller, as a mask
     * of one byte a pixel. Null when it cannot be read: the bench goes on with sound and words.
     */
    public suspend fun piece(
        picture: AssetId,
        rows: IntRange,
        shrink: Int,
    ): ImageBitmap?
}

/**
 * How much of a picture is kept. The whole of it, made so small that it costs no more than one sharp row, and the row under
 * the line with the two beside it. A row is forty seconds: no screen ever sees more than two of them.
 */
internal class Fold(
    private val lastRow: Int,
) {
    val all: IntRange = FIRST..lastRow
    val shrink: Int = generateSequence(NEXT) { it + it }.first { lastRow < it * it }

    /** Nothing when the whole is sharp already. */
    fun near(row: Int): IntRange =
        if (shrink == NEXT) IntRange.EMPTY else maxOf(FIRST, row - NEXT)..minOf(lastRow, row + NEXT)
}

/** The picture of one layer and the light in which it is drawn, the same light as its fader. */
@Stable
internal class LayerInk(
    val kind: LayerKind,
    whole: ImageBitmap?,
    color: Color,
) {
    val tint: ColorFilter = ColorFilter.tint(color)

    /** The whole recording. Until a sharp row is there this one stands in for it, only softer. */
    var whole: ImageBitmap? by mutableStateOf(whole)
        private set
    private val rows = mutableStateMapOf<Int, ImageBitmap>()

    fun sharp(row: Int): ImageBitmap? = rows[row]

    /** What is far from the line is given back before anything new is read. */
    fun forget(near: IntRange) {
        rows.keys.retainAll(near.toSet())
    }

    suspend fun read(
        picture: AssetId,
        fold: Fold,
        from: BenchPictures,
    ) {
        whole = from.piece(picture, fold.all, fold.shrink)
    }

    suspend fun sharpen(
        picture: AssetId,
        row: Int,
        from: BenchPictures,
    ) {
        if (row !in rows) from.piece(picture, row..row, NEXT)?.let { rows[row] = it }
    }
}

/** The inks of [bench], filled as they are read: first everything small, then what lies around the line of [reel]. */
@Composable
internal fun rememberInks(
    bench: SoundBench,
    reel: Reel,
    pictures: BenchPictures,
): List<LayerInk> {
    val lights = bench.layers.map { layerLight(it.kind) }
    val inks = remember(bench, lights) { bench.layers.mapIndexed { at, it -> LayerInk(it.kind, null, lights[at]) } }
    LaunchedEffect(inks, reel, pictures) {
        val tape = Tape.strip(WHOLE, bench.lengthMs)
        val fold = Fold(tape.lastRow)
        val layers = inks.zip(bench.layers) { ink, layer -> ink to layer.picture }
        for ((ink, picture) in layers) ink.read(picture, fold, pictures)
        snapshotFlow { tape.rowAt(tape.px(reel.placeMs)) }.collectLatest { row ->
            val near = fold.near(row)
            for (ink in inks) ink.forget(near)
            for (next in near.sortedBy { it != row }) {
                for ((ink, picture) in layers) ink.sharpen(picture, next, pictures)
            }
        }
    }
    return inks
}
