package studio.script.compiler.assets

import kotlin.math.abs
import org.junit.Test

class MicroPreviewTest {
    private fun fixture(w: Int, h: Int, vector: String, pixel: (Int, Int) -> Int) {
        val original = IntArray(w * h) { pixel(it % w, it / w) }
        val bytes = MicroPreview.encode(original, w, h)
        check(bytes.size == 28 && bytes.contentEquals(MicroPreview.encode(original, w, h)))
        val hex = bytes.joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') }
        check(hex == vector) { hex }
        val image = MicroPreview.decode(bytes, w, h)
        var error = 0L
        for (i in original.indices) {
            check(image[i] and 255 == 255)
            for (shift in 8..24 step 8) {
                error += abs((original[i] ushr shift and 255) - (image[i] ushr shift and 255))
            }
        }
        check(error.toDouble() / (3 * w * h) < 12.0) { "RGB error sum $error" }
    }

    @Test fun black() {
        fixture(1, 1, "00".repeat(28)) { _, _ -> 255 }
        check(MicroPreview.luminance(MicroPreview.encode(intArrayOf(255), 1, 1)) < 0.1f)
    }

    @Test fun white() {
        fixture(7, 5, "ffffff" + "00".repeat(24) + "ff") { _, _ -> -1 }
        check(MicroPreview.luminance(MicroPreview.encode(intArrayOf(-1), 1, 1)) > 0.9f)
    }

    @Test fun landscape() {
        fixture(16, 8, "787040b7000000000000b7000000000000000000000000000000003e") { x, y ->
            (x * 16 shl 24) or (y * 32 shl 16) or (64 shl 8) or 255
        }
    }

    @Test fun portrait() {
        fixture(8, 16, "6040350000de0000000000e000001500000037000000000000000014") { x, y ->
            (abs(2 * y - 15) * 12 shl 24) or (64 shl 16) or (x * y * 2 shl 8) or 255
        }
    }

    @Test fun invisibleRgbAndResizedDecode() {
        val bytes = MicroPreview.encode(intArrayOf(0xffffff00.toInt()), 1, 1)
        check(MicroPreview.decode(bytes, 12, 6).contentEquals(IntArray(72) { 255 }))
    }

    @Test fun invalidInputs() {
        check(runCatching { MicroPreview.encode(intArrayOf(1), 1, 2) }.isFailure)
        check(runCatching { MicroPreview.decode(ByteArray(28), Int.MAX_VALUE, 3) }.isFailure)
        check(runCatching { MicroPreview.decode(ByteArray(27), 1, 1) }.isFailure)
        check(runCatching { MicroPreview.luminance(ByteArray(29)) }.isFailure)
    }
}
