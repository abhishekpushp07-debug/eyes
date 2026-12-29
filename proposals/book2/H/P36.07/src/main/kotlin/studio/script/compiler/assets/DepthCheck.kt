package studio.script.compiler.assets

/** Checks an optional depth binding before retaining it. The title policy supplies both limits. */
internal class DepthCheck(
    private val maxEncodedBytes: Long,
    private val minimumSampleRange: Int,
) {
    init {
        require(maxEncodedBytes >= 0)
        require(minimumSampleRange in 1..255)
    }

    /** Original header and measured file length, before any resizing or colour conversion. */
    class DepthMap(
        val width: Int,
        val height: Int,
        val channels: Int,
        val bitsPerChannel: Int,
        val encodedBytes: Long,
    )

    data class Art(
        val width: Int,
        val height: Int,
        val depthStrength: Float? = null,
        val questionUsesRegions: Boolean = false,
        val freezeDuringQuestion: Boolean = false,
    )

    enum class Severity { INFO, ERROR }

    enum class Diagnostic(val severity: Severity = Severity.ERROR) {
        ASSET_DEPTH_SIZE,
        ASSET_DEPTH_FORMAT,
        ASSET_DEPTH_FLAT(Severity.INFO),
        BIND_DEPTH_STRENGTH,
        BIND_DEPTH_REGIONS_FREEZE,
    }

    /** Only a retained map and its resolved strength are eligible for packaging. */
    data class Binding(val map: DepthMap, val depthStrength: Float)
    data class Result(val binding: Binding?, val diagnostic: Diagnostic? = null)

    /** Read at most the requested number of unscaled samples in row order. Decode failures return null. */
    fun check(
        art: Art,
        depth: DepthMap?,
        titleDepthStrength: Float,
        readSamples: (count: Int) -> ByteArray?,
    ): Result {
        if (depth == null) return Result(null)
        // P36.02 limits the full image to 2048 pixels per side.
        if (depth.width !in 1..1024 || depth.height !in 1..1024 ||
            depth.width * 2 != art.width || depth.height * 2 != art.height ||
            depth.encodedBytes !in 1L..maxEncodedBytes
        ) {
            return Result(null, Diagnostic.ASSET_DEPTH_SIZE)
        }
        if (depth.channels != 1 || depth.bitsPerChannel != 8) {
            return Result(null, Diagnostic.ASSET_DEPTH_FORMAT)
        }
        val strength = art.depthStrength ?: titleDepthStrength
        if (strength !in 0f..1f) return Result(null, Diagnostic.BIND_DEPTH_STRENGTH)
        val count = depth.width * depth.height
        val samples = readSamples(count) ?: return Result(null, Diagnostic.ASSET_DEPTH_FORMAT)
        if (samples.size != count) return Result(null, Diagnostic.ASSET_DEPTH_SIZE)
        if (!hasEnoughRange(samples)) return Result(null, Diagnostic.ASSET_DEPTH_FLAT)
        if (art.questionUsesRegions && !art.freezeDuringQuestion) {
            return Result(null, Diagnostic.BIND_DEPTH_REGIONS_FREEZE)
        }
        return Result(Binding(depth, strength))
    }

    private fun hasEnoughRange(samples: ByteArray): Boolean {
        var low = 255
        var high = 0
        for (sample in samples) {
            val value = sample.toInt() and 0xff
            low = minOf(low, value)
            high = maxOf(high, value)
            if (high - low >= minimumSampleRange) return true
        }
        return false
    }
}
