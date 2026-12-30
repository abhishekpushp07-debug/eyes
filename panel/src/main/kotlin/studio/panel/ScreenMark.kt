package studio.panel

import studio.script.model.seal.BuildMark
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** A picture as it came back: one red, green and blue value for each point, row by row, as `0xRRGGBB`. */
public class ScreenPicture(
    public val width: Int,
    public val height: Int,
    public val points: IntArray,
) {
    init {
        require(
            width > NONE && height > NONE && points.size == width * height,
        ) { "A picture needs width times height points" }
    }

    /** Blue counts most, because the mark lies mostly in blue. This is the brightness and the blueness of JPEG added. */
    internal fun light(at: Int): Float {
        val point = points[at]
        return RED * (point shr RED_SHIFT and FULL) + GREEN * (point shr GREEN_SHIFT and FULL) + BLUE * (point and FULL)
    }

    private companion object {
        const val RED = 0.13f
        const val GREEN = 0.256f
        const val BLUE = 0.614f
        const val RED_SHIFT = 16
        const val GREEN_SHIFT = 8
        const val FULL = 0xff
    }
}

/** [agree] of the [of] cells that could be read say this mark. Chance alone gives half of them. */
public data class SeenMark(
    val mark: BuildMark,
    val agree: Int,
    val of: Int,
) {
    /** How many standard deviations of a coin the agreement lies above chance. */
    val sure: Double get() = (agree + agree - of) / sqrt(max(of, ONE).toDouble())
}

/**
 * The 256 bits of the SHA-256 of a mark are the 16 by 16 cells of a tile. The tile is as wide as the phone, is drawn
 * smoothed and repeats downwards. A picture is turned back into 256 signs, which are compared with every known mark.
 *
 * A light and a dark cell differ by one step of red and green and two of blue, on every ground. One step is the least a
 * screen can show, and the eye hardly sees blue; but JPEG keeps blue apart, so what it forgets in one it keeps in the other.
 * A light cell is the ground itself: nothing shines on a black screen in a dark room, and there it cannot be read either.
 */
public object ScreenMark {
    public const val SIDE: Int = 16

    /** The most any colour value may change, of 255. */
    public const val DEEPEST: Int = 3

    /**
     * [SIDE] rows of opaque ARGB: what a cell leaves of the ground. It is drawn twice. A colour burn takes from what is dark
     * and a product from what is light, together the same from every ground and nothing from black.
     */
    public fun tile(mark: BuildMark): IntArray {
        val cells = cells(mark)
        return IntArray(CELLS) { if (cells.holds(it)) LIGHT else DARK }
    }

    /** Null says "I do not know", which is the right answer for a picture that carries none of these marks. */
    public fun find(
        picture: ScreenPicture,
        marks: Collection<BuildMark>,
    ): SeenMark? = strongest(picture, marks)?.takeIf { it.sure >= SURE }

    internal fun strongest(
        picture: ScreenPicture,
        marks: Collection<BuildMark>,
    ): SeenMark? {
        val known = marks.distinct().map { it to turns(cells(it)) }
        val relief = Relief.of(picture)
        return widths(relief)
            .flatMap { relief.readings(it) }
            .mapNotNull { reading -> known.map { (mark, turns) -> reading.best(mark, turns) }.maxByOrNull { it.sure } }
            .maxByOrNull { it.sure }
    }

    private fun cells(mark: BuildMark): LongArray {
        val digest = MessageDigest.getInstance("SHA-256").digest((SALT + mark.value).encodeToByteArray())
        return bits { digest[it / Byte.SIZE_BITS].toInt() shr it % Byte.SIZE_BITS and ONE == ONE }
    }

    /** A picture may begin anywhere, so every shift of the tile is tried. */
    private fun turns(cells: LongArray): LongArray {
        val turns = LongArray(CELLS * WORDS)
        for (by in NONE..<CELLS) {
            bits { cells.holds((it / SIDE + by / SIDE) % SIDE * SIDE + (it % SIDE + by % SIDE) % SIDE) }
                .copyInto(turns, by * WORDS)
        }
        return turns
    }

    /** How wide a cell may be, in samples: from a phone shown small inside the picture to a cut-out of its half. */
    private fun widths(relief: Relief): Sequence<Double> {
        val steps = (ln(MOST_CELLS / FEWEST_CELLS) / WIDTH_STEP).roundToInt()
        return (NONE..steps).asSequence().map { relief.columns / MOST_CELLS * exp(it * WIDTH_STEP) }
    }
}

/** What is left of a picture when its own shapes are taken away. [heights] is NaN where the picture is not calm. */
private class Relief(
    val columns: Int,
    val heights: FloatArray,
) {
    private val seen = heights.indices.filterNot { heights[it].isNaN() }.toIntArray()

    /** The picture folded onto one tile, once for each of the places a cell may begin at. */
    fun readings(cell: Double): Sequence<Reading> {
        val sums = FloatArray(FINE * FINE)
        val counts = IntArray(FINE * FINE)
        val fine =
            IntArray(max(columns, heights.size / max(columns, ONE))) {
                ((it + HALF) / cell * PARTS).toInt() %
                    FINE
            }
        for (sample in seen) {
            val into = fine[sample / columns] * FINE + fine[sample % columns]
            sums[into] += heights[sample]
            counts[into]++
        }
        return (NONE..<PARTS * PARTS).asSequence().map { Reading.of(sums, counts, it) }
    }

    companion object {
        fun of(picture: ScreenPicture): Relief {
            val step = max(SMALLEST_SAMPLE, (picture.width / SAMPLES_ACROSS).roundToInt())
            val columns = picture.width / step
            val rows = picture.height / step
            val calm = FloatArray(columns * rows) { calm(picture, it % columns * step, it / columns * step, step) }
            return Relief(columns, FloatArray(calm.size) { calm[it] - surface(calm, columns, it) })
        }

        /** The mean of a small square, or NaN when letters, edges or a texture run through it. */
        private fun calm(
            picture: ScreenPicture,
            left: Int,
            top: Int,
            step: Int,
        ): Float {
            var sum = FLAT
            var low = Float.MAX_VALUE
            var high = -Float.MAX_VALUE
            for (row in top..<top + step) {
                for (at in row * picture.width + left..<row * picture.width + left + step) {
                    val light = picture.light(at)
                    sum += light
                    low = min(low, light)
                    high = max(high, light)
                }
            }
            return if (high - low > CALM) Float.NaN else sum / (step * step)
        }

        /** The brightness of the same surface around a sample. A bubble and the ground behind it never mix. */
        private fun surface(
            calm: FloatArray,
            columns: Int,
            at: Int,
        ): Float {
            if (calm[at].isNaN()) return Float.NaN
            val reach = (columns * REACH).roundToInt()
            val left = max(NONE, at % columns - reach) - at % columns
            val right = min(columns - ONE, at % columns + reach) - at % columns
            var sum = FLAT
            var count = NONE
            for (down in -reach..reach step STRIDE) {
                for (across in left..right step STRIDE) {
                    val light = calm.getOrElse(at + down * columns + across) { Float.NaN }
                    if (abs(light - calm[at]) > SAME_SURFACE || light.isNaN()) continue
                    sum += light
                    count++
                }
            }
            return if (count < FEWEST_AROUND) Float.NaN else sum / count
        }
    }
}

/** One sign for each cell that has enough calm ground to show one. */
private class Reading(
    val light: LongArray,
    val known: LongArray,
) {
    private val of = known.sumOf(Long::countOneBits)

    fun best(
        mark: BuildMark,
        turns: LongArray,
    ): SeenMark {
        var fewest = of
        for (turn in turns.indices step WORDS) fewest = min(fewest, against(turns, turn))
        return SeenMark(mark, of - fewest, of)
    }

    /** How many readable cells speak against a turn. */
    private fun against(
        turns: LongArray,
        turn: Int,
    ): Int {
        var sum = NONE
        for (word in NONE..<WORDS) sum += (known[word] and (light[word] xor turns[turn + word])).countOneBits()
        return sum
    }

    companion object {
        fun of(
            sums: FloatArray,
            counts: IntArray,
            start: Int,
        ): Reading {
            val light = FloatArray(CELLS)
            val ground = IntArray(CELLS)
            for (at in sums.indices) {
                val row = (at / FINE - start / PARTS + FINE) % FINE / PARTS
                val column = (at % FINE - start % PARTS + FINE) % FINE / PARTS
                light[row * SIDE + column] += sums[at]
                ground[row * SIDE + column] += counts[at]
            }
            val enough = ground.max() * ENOUGH
            return Reading(bits { light[it] > FLAT }, bits { ground[it] > enough && light[it] != FLAT })
        }

        private const val SIDE = ScreenMark.SIDE
    }
}

private inline fun bits(holds: (Int) -> Boolean): LongArray {
    val words = LongArray(WORDS)
    for (at in NONE..<CELLS) if (holds(at)) words[at / Long.SIZE_BITS] = words[at / Long.SIZE_BITS] or (BIT shl at)
    return words
}

private fun LongArray.holds(at: Int): Boolean = this[at / Long.SIZE_BITS] ushr at and BIT == BIT

private const val NONE = 0
private const val ONE = 1
private const val HALF = 0.5
private const val BIT = 1L
private const val FLAT = 0f
private const val CELLS = ScreenMark.SIDE * ScreenMark.SIDE
private const val WORDS = CELLS / Long.SIZE_BITS
private const val SALT = "screen/1/"

/** One step of red and green and two of blue below white. The third is left to the rounding of a phone. */
private const val DARK = 0xFFFEFEFD.toInt()
private const val LIGHT = 0xFFFFFFFF.toInt()

/** Measured in ScreenMarkTest: foreign pictures reach 6.1, marked ones after JPEG, scaling and a cut keep 11.7. */
internal const val SURE = 8.0

private const val MOST_CELLS = 26.0
private const val FEWEST_CELLS = 8.0
private const val WIDTH_STEP = 0.02
private const val PARTS = 3
private const val FINE = ScreenMark.SIDE * PARTS
private const val SAMPLES_ACROSS = 128f
private const val SMALLEST_SAMPLE = 2
private const val CALM = 8f
private const val REACH = 0.1
private const val STRIDE = 2
private const val SAME_SURFACE = 4f
private const val FEWEST_AROUND = 12
private const val ENOUGH = 0.15f
