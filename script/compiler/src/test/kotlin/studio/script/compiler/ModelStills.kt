package studio.script.compiler

import java.util.Base64

/** Synthetic one-pixel WebP stills and malformed variants for model binding. */
internal object ModelStills {
    private val decoder = Base64.getDecoder()
    val front = decoder.decode("UklGRhwAAABXRUJQVlA4TA8AAAAvAAAAAAcQ/Y/+ByKi/wEA")
    val back =
        decoder.decode(
            "UklGRlgAAABXRUJQVlA4WAoAAAAQAAAAAAAAAAAAQUxQSAIAAAAAv1ZQOCAwAAAA" +
                "EAIAnQEqAQABAAIANCWgAnS6AfgB+AADyAD+5mnf+1oDg1X+Z//774UR26/zFAAA",
        )
    val lossless = decoder.decode("UklGRi4AAABXRUJQVlA4WAoAAAAAAAAAAAAAAAAAVlA4TA8AAAAvAAAAAAcQ/Y/+ByKi/wEA")

    @Suppress("MagicNumber") // Byte offsets within the synthetic WebPs.
    fun malformed(): List<ByteArray> {
        val truncated = back.copyOf(back.lastIndex)
        val canvasOnly = decoder.decode("UklGRhYAAABXRUJQVlA4WAoAAAAQAAAAAAAAAAAA")
        val wrongCanvas = back.copyOf().apply { this[16] = 9 }
        val wrongSignature = back.copyOf().apply { this[51] = 0 }
        val shortChunk = front.copyOf(front.size - 2).apply { this[4] = (size - 8).toByte() }
        val duplicate = (front + front.copyOfRange(12, front.size)).apply { this[4] = (size - 8).toByte() }
        val malformed = listOf(truncated, canvasOnly, wrongCanvas, wrongSignature, shortChunk, duplicate)
        val mismatched =
            listOf(
                back.copyOf().apply { this[24] = 1 },
                back.copyOf().apply { this[56] = 2 },
                lossless.copyOf().apply { this[27] = 1 },
                lossless.copyOf().apply { this[39] = 1 },
            )
        return malformed + mismatched + invalidFrames()
    }

    @Suppress("MagicNumber") // Version, frame tag and partition bits in the synthetic frames.
    private fun invalidFrames() =
        listOf(
            front.copyOf().apply { this[24] = 0x20 }, // VP8L version 1
            lossless.copyOf().apply { this[42] = 0x40 },
            back.copyOf().apply { this[48] = 0x11 }, // interframe
            back.copyOf().apply { this[48] = 0x18 }, // reserved profile
            back.copyOf().apply { this[48] = 0 }, // hidden frame
            back.copyOf().apply { this[49] = 0 }, // empty first partition
            back.copyOf().apply { this[50] = 1 }, // first partition past VP8 chunk
        )
}
