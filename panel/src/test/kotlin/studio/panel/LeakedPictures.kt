// The arithmetic of a screen, a messenger and a JPEG is full of numbers that have no better name than themselves.
@file:Suppress("MagicNumber")

package studio.panel

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal fun ScreenPicture.box(
    left: Int,
    top: Int,
    size: Pair<Int, Int>,
    colour: Int,
) {
    for (row in top.coerceIn(0, height)..<(top + size.second).coerceIn(0, height)) {
        val from = row * width
        points.fill(colour, from + left.coerceIn(0, width), from + (left + size.first).coerceIn(0, width))
    }
}

/** What a repeated, smoothed shader puts over the phone: premultiplied, blended and rounded in eight bits. */
internal fun ScreenPicture.under(tile: IntArray): ScreenPicture {
    val cell = width.toFloat() / ScreenMark.SIDE
    val alpha = FloatArray(tile.size) { (tile[it] ushr 24).toFloat() }
    val given =
        listOf(16, 8, 0).map { shift ->
            FloatArray(tile.size) { alpha[it] * (tile[it] shr shift and 0xff) / 255 }
        }
    val marked =
        IntArray(points.size) {
            val x = (it % width + 0.5f) / cell - 0.5f
            val y = (it / width + 0.5f) / cell - 0.5f
            val kept = 1 - alpha.smooth(x, y) / 255
            rgb { part -> (points[it] shr 16 - 8 * part and 0xff) * kept + given[part].smooth(x, y) }
        }
    return ScreenPicture(width, height, marked)
}

private fun FloatArray.smooth(
    x: Float,
    y: Float,
): Float {
    val side = ScreenMark.SIDE
    val left = floor(x).toInt()
    val top = floor(y).toInt()

    fun at(
        down: Int,
        across: Int,
    ) = this[(top + down).mod(side) * side + (left + across).mod(side)]
    val right = x - left
    val upper = at(0, 0) * (1 - right) + at(0, 1) * right
    val lower = at(1, 0) * (1 - right) + at(1, 1) * right
    return upper * (1 - y + top) + lower * (y - top)
}

private inline fun rgb(part: (Int) -> Float): Int {
    var out = 0
    for (at in 0..2) out = out shl 8 or part(at).roundToInt().coerceIn(0, 255)
    return out
}

internal fun ScreenPicture.cut(
    left: Float = 0f,
    top: Float = 0f,
    right: Float = 1f,
    bottom: Float = 1f,
): ScreenPicture {
    val x = (left * width).toInt()
    val y = (top * height).toInt()
    val w = (right * width).toInt() - x
    val h = (bottom * height).toInt() - y
    return ScreenPicture(w, h, IntArray(w * h) { points[(it / w + y) * width + it % w + x] })
}

/** One of the three values of every point. */
private class Plane(
    val width: Int,
    val height: Int,
    val light: FloatArray,
) {
    /** Each new point is the mean of the ground under it. */
    fun scaled(
        w: Int,
        h: Int,
    ): Plane {
        val across = width.toFloat() / w
        val down = height.toFloat() / h
        val narrow = FloatArray(w * height) { mean(it % w * across, across, width) { x -> light[it / w * width + x] } }
        return Plane(w, h, FloatArray(w * h) { mean(it / w * down, down, height) { y -> narrow[y * w + it % w] } })
    }

    /** The part of JPEG that forgets: blocks of eight, the cosine transform and a table of steps. */
    fun forgotten(steps: IntArray): Plane {
        val out = light.copyOf()
        for (top in 0..<height step 8) for (left in 0..<width step 8) block(out, top, left, steps)
        return Plane(width, height, out)
    }

    private fun block(
        out: FloatArray,
        top: Int,
        left: Int,
        steps: IntArray,
    ) {
        val points =
            FloatArray(64) {
                light[minOf(top + it / 8, height - 1) * width + minOf(left + it % 8, width - 1)] -
                    128
            }
        val waves = turned(turned(points) { k, n -> WAVE[k * 8 + n] }) { k, n -> WAVE[k * 8 + n] }
        for (at in waves.indices) waves[at] = (waves[at] / steps[at]).roundToInt() * steps[at].toFloat()
        val back = turned(turned(waves) { n, k -> WAVE[k * 8 + n] }) { n, k -> WAVE[k * 8 + n] }
        for (at in back.indices) {
            val row = top + at / 8
            val column = left + at % 8
            if (row < height && column < width) out[row * width + column] = back[at] + 128
        }
    }
}

private inline fun mean(
    from: Float,
    span: Float,
    end: Int,
    light: (Int) -> Float,
): Float {
    val to = from + span
    var sum = 0f
    var all = 0f
    for (at in from.toInt()..minOf(end - 1, to.toInt())) {
        val part = maxOf(0f, minOf(to, at + 1f) - maxOf(from, at.toFloat()))
        sum += light(at) * part
        all += part
    }
    return sum / all
}

internal fun ScreenPicture.smaller(factor: Float): ScreenPicture {
    val w = (width * factor).roundToInt()
    val h = (height * factor).roundToInt()
    val parts = List(3) { part -> plane { (it shr 16 - 8 * part and 0xff).toFloat() }.scaled(w, h) }
    return ScreenPicture(w, h, IntArray(w * h) { rgb { part -> parts[part].light[it] } })
}

private fun ScreenPicture.plane(value: (Int) -> Float) =
    Plane(
        width,
        height,
        FloatArray(points.size) {
            value(points[it])
        },
    )

/** Brightness in full, blueness and redness at half the size, all with the standard tables. */
internal fun ScreenPicture.jpeg(quality: Int): ScreenPicture {
    fun steps(table: IntArray) = IntArray(64) { ((table[it] * (200 - 2 * quality) + 50) / 100).coerceAtLeast(1) }

    fun colour(
        red: Float,
        green: Float,
        blue: Float,
    ): Plane {
        val whole = plane { 128 + red * (it shr 16 and 0xff) + green * (it shr 8 and 0xff) + blue * (it and 0xff) }
        return whole.scaled((width + 1) / 2, (height + 1) / 2).forgotten(steps(COLOURS))
    }
    val bright =
        plane {
            0.299f * (it shr 16 and 0xff) + 0.587f * (it shr 8 and 0xff) + 0.114f * (it and 0xff)
        }.forgotten(steps(BRIGHTNESS))
    val blueness = colour(-0.1687f, -0.3313f, 0.5f)
    val redness = colour(0.5f, -0.4187f, -0.0813f)
    val out =
        IntArray(points.size) {
            val half = it / width / 2 * blueness.width + it % width / 2
            val y = bright.light[it]
            val cb = blueness.light[half] - 128
            val cr = redness.light[half] - 128
            rgb { part ->
                if (part ==
                    0
                ) {
                    y + 1.402f * cr
                } else if (part == 1) {
                    y - 0.3441f * cb - 0.7141f * cr
                } else {
                    y + 1.772f * cb
                }
            }
        }
    return ScreenPicture(width, height, out)
}

/** Rows become columns on the way, so two passes give the transform the right way round. */
private inline fun turned(
    from: FloatArray,
    weight: (Int, Int) -> Float,
): FloatArray {
    val to = FloatArray(64)
    for (at in to.indices) {
        val row = at % 8
        var sum = 0f
        for (n in 0..<8) sum += from[row * 8 + n] * weight(at / 8, n)
        to[at] = sum
    }
    return to
}

private val WAVE =
    FloatArray(64) {
        (
            cos((it % 8 + 0.5) * (it / 8) * PI / 8) *
                if (it <
                    8
                ) {
                    sqrt(0.125)
                } else {
                    0.5
                }
        ).toFloat()
    }

private val BRIGHTNESS =
    intArrayOf(
        16,
        11,
        10,
        16,
        24,
        40,
        51,
        61,
        12,
        12,
        14,
        19,
        26,
        58,
        60,
        55,
        14,
        13,
        16,
        24,
        40,
        57,
        69,
        56,
        14,
        17,
        22,
        29,
        51,
        87,
        80,
        62,
        18,
        22,
        37,
        56,
        68,
        109,
        103,
        77,
        24,
        35,
        55,
        64,
        81,
        104,
        113,
        92,
        49,
        64,
        78,
        87,
        103,
        121,
        120,
        101,
        72,
        92,
        95,
        98,
        112,
        100,
        103,
        99,
    )

private val COLOURS =
    IntArray(64) { 99 }.also {
        intArrayOf(17, 18, 24, 47).copyInto(it)
        intArrayOf(18, 21, 26, 66).copyInto(it, 8)
        intArrayOf(24, 26, 56).copyInto(it, 16)
        intArrayOf(47, 66).copyInto(it, 24)
    }
