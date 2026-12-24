package studio.render.fx.rate

internal enum class Rate { NONE, LOW, NORMAL }

internal enum class FrameRateIntent(
    private val preferred: Rate,
) {
    READING(Rate.NONE),
    SCROLL(Rate.NONE),
    GESTURE(Rate.NONE),
    TRANSITION(Rate.NONE),
    TYPING_DOTS(Rate.NORMAL),
    WAVEFORM(Rate.NORMAL),
    GRAIN(Rate.LOW),
    CLOCK(Rate.LOW),
    ;

    fun rate(
        api: Int,
        running: Boolean,
    ): Rate = if (api >= ANDROID_15 && running) preferred else Rate.NONE

    private companion object {
        const val ANDROID_15 = 35
    }
}
