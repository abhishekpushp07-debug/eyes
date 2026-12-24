package studio.render.fx.rate

import android.os.Build
import androidx.compose.ui.FrameRateCategory
import androidx.compose.ui.Modifier
import androidx.compose.ui.preferredFrameRate

public enum class Rate { NONE, LOW, NORMAL }

public enum class FrameRateIntent(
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

    public fun rate(
        api: Int,
        running: Boolean,
    ): Rate = if (api >= ANDROID_15 && running) preferred else Rate.NONE

    private companion object {
        const val ANDROID_15 = 35
    }
}

private const val LOW_HZ = 24f

public fun Modifier.motionRate(
    intent: FrameRateIntent,
    running: Boolean,
    api: Int = Build.VERSION.SDK_INT,
): Modifier =
    when (intent.rate(api, running)) {
        Rate.NONE -> this
        Rate.NORMAL -> preferredFrameRate(FrameRateCategory.Normal)
        Rate.LOW -> preferredFrameRate(LOW_HZ)
    }
