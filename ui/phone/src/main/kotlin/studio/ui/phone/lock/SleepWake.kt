package studio.ui.phone.lock

private const val SLEEP_MS = 350L
private const val FIRST_LIGHT_MS = 200L
private const val FULL_LIGHT_MS = 800L
private const val REDUCED_MS = 120L
private const val MIN_SCALE = 0.98f
private const val FIRST_LIGHT = 0.4f
private const val FULL = 1f
private const val START = 0L

internal data class ScreenLayer(
    val alpha: Float,
    val scale: Float,
    val showArrival: Boolean,
)

internal class SleepWake(
    private val reducedMotion: Boolean,
) {
    val sleepMs: Long get() = if (reducedMotion) REDUCED_MS else SLEEP_MS
    val arrivalMs: Long get() = if (reducedMotion) REDUCED_MS else FIRST_LIGHT_MS
    val wakeMs: Long get() = if (reducedMotion) REDUCED_MS else FULL_LIGHT_MS

    fun sleep(ms: Long): ScreenLayer {
        val t = fraction(ms, sleepMs)
        val scale = if (reducedMotion) FULL else FULL - (FULL - MIN_SCALE) * t
        return ScreenLayer(FULL - t, scale, false)
    }

    fun wake(ms: Long): ScreenLayer {
        val alpha =
            when {
                reducedMotion -> {
                    fraction(ms, REDUCED_MS)
                }

                ms <= FIRST_LIGHT_MS -> {
                    FIRST_LIGHT * fraction(ms, FIRST_LIGHT_MS)
                }

                else -> {
                    FIRST_LIGHT +
                        (FULL - FIRST_LIGHT) * fraction(ms - FIRST_LIGHT_MS, FULL_LIGHT_MS - FIRST_LIGHT_MS)
                }
            }
        return ScreenLayer(alpha, FULL, ms >= arrivalMs)
    }

    private fun fraction(
        ms: Long,
        duration: Long,
    ): Float = ms.coerceIn(START, duration).toFloat() / duration
}
