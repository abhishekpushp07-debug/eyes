package studio.apps.chat.media

internal object VoiceWaveform {
    private const val SEED_FACTOR = 31
    private const val MULTIPLIER = 1_664_525
    private const val INCREMENT = 1_013_904_223
    private const val BYTE_SHIFT = 24

    /** JVM String.hashCode and Int arithmetic are stable across sessions, locales and devices. */
    fun bars(
        assetId: String,
        durationMs: Long,
        peaks: List<Int>?,
    ): List<Float> {
        peaks?.let(VoiceBars::from)?.let { return it }
        var seed = assetId.hashCode() * SEED_FACTOR + durationMs.hashCode()
        return List(VoiceBars.BARS) {
            seed = seed * MULTIPLIER + INCREMENT
            (seed ushr BYTE_SHIFT).toFloat() / VoiceBars.MAX
        }
    }
}
