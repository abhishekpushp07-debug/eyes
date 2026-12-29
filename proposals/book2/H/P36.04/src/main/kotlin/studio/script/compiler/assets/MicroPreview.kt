package studio.script.compiler.assets

import kotlin.math.roundToInt

/** Low-frequency sRGB preview, packed RRGGBBAA in and opaque RRGGBBAA out. */
object MicroPreview {
    private val linear = DoubleArray(256) {
        val channel = it / 255.0
        if (channel <= 0.04045) channel / 12.92 else StrictMath.pow((channel + 0.055) / 1.055, 2.4)
    }

    private fun pixels(width: Int, height: Int): Int {
        require(width in 1..2048 && height in 1..2048)
        return width * height
    }

    private fun basis(size: Int) = Array(3) { k ->
        DoubleArray(size) { i ->
            when {
                k == 0 -> 1.0
                k >= size -> 0.0
                else -> StrictMath.sqrt(2.0) * StrictMath.cos(Math.PI * (i + 0.5) * k / size)
            }
        }
    }

    fun encode(rgba: IntArray, width: Int, height: Int): ByteArray {
        val count = pixels(width, height)
        require(rgba.size == count)
        val horizontal = basis(width)
        val vertical = basis(height)
        val sums = DoubleArray(27)
        val row = DoubleArray(9)
        var light = 0.0
        for (y in 0 until height) {
            row.fill(0.0)
            for (x in 0 until width) {
                val pixel = rgba[y * width + x]
                val alpha = pixel and 255
                val red = ((pixel ushr 24) * alpha + 127) / 255
                val green = ((pixel ushr 16 and 255) * alpha + 127) / 255
                val blue = ((pixel ushr 8 and 255) * alpha + 127) / 255
                light += 0.2126 * linear[red] + 0.7152 * linear[green] + 0.0722 * linear[blue]
                for (u in 0..2) {
                    val weight = horizontal[u][x]
                    row[3 * u] += red * weight
                    row[3 * u + 1] += green * weight
                    row[3 * u + 2] += blue * weight
                }
            }
            for (v in 0..2) for (i in row.indices) sums[9 * v + i] += row[i] * vertical[v][y]
        }
        val bytes = ByteArray(28)
        for (i in sums.indices) {
            val coefficient = (sums[i] / count).roundToInt()
            bytes[i] = if (i < 3) coefficient.toByte() else coefficient.coerceIn(-128, 127).toByte()
        }
        bytes[27] = (light * 255 / count).roundToInt().toByte()
        return bytes
    }

    fun decode(bytes: ByteArray, width: Int, height: Int): IntArray {
        require(bytes.size == 28)
        val output = IntArray(pixels(width, height))
        val horizontal = basis(width)
        val vertical = basis(height)
        val row = DoubleArray(9)
        for (y in 0 until height) {
            for (i in row.indices) {
                val top = if (i < 3) bytes[i].toInt() and 255 else bytes[i].toInt()
                row[i] = top + bytes[9 + i] * vertical[1][y] + bytes[18 + i] * vertical[2][y]
            }
            for (x in 0 until width) {
                var rgb = 0
                for (i in 0..2) {
                    val channel = row[i] + row[3 + i] * horizontal[1][x] + row[6 + i] * horizontal[2][x]
                    rgb = (rgb shl 8) or channel.roundToInt().coerceIn(0, 255)
                }
                output[y * width + x] = (rgb shl 8) or 255
            }
        }
        return output
    }

    fun luminance(bytes: ByteArray): Float {
        require(bytes.size == 28)
        return (bytes[27].toInt() and 255) / 255f
    }
}
