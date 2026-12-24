package studio.benchmark

/** Macrobenchmark frameOverrunMs already accounts for each display's refresh rate. */
internal enum class CompareBudget(
    private val maxLateFrames: Int,
) {
    REFERENCE(NONE),
    FLOOR(TWO_FRAMES),
    ;

    fun accepts(
        frameOverrunMs: List<Double>,
        peakDecodedBytes: Long,
        windowFrameBytes: Long,
    ): Boolean {
        if (frameOverrunMs.isEmpty() || frameOverrunMs.any { !it.isFinite() }) return false
        if (peakDecodedBytes <= NONE || windowFrameBytes <= NONE) return false
        val framesFit = peakDecodedBytes - windowFrameBytes <= windowFrameBytes
        return framesFit && frameOverrunMs.count { it > ON_TIME } <= maxLateFrames
    }
}

private const val NONE = 0
private const val ON_TIME = 0.0
private const val TWO_FRAMES = 2
