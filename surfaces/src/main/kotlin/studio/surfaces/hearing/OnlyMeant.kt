package studio.surfaces.hearing

import android.os.SystemClock
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/**
 * What is [shown] under his finger has just become something else. The second of two quick taps was meant for what lay there before,
 * so no button takes it. A finger that pulls is followed as always, and a screen reader is heard at once.
 */
@Composable
internal fun Modifier.onlyMeant(shown: Any?): Modifier {
    val since = remember { Since(shown) }
    SideEffect { since.look(shown) }
    return pointerInput(since) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, PointerEventPass.Initial)
            if (down.uptimeMillis - since.ms < viewConfiguration.doubleTapTimeoutMillis) down.consume()
        }
    }
}

/** When what he sees last became something else. What he finds as he comes in is not new to him. */
private class Since(
    private var shown: Any?,
) {
    var ms = LONG_AGO
        private set

    fun look(at: Any?) {
        if (at == shown) return
        shown = at
        ms = SystemClock.uptimeMillis()
    }

    private companion object {
        const val LONG_AGO = Long.MIN_VALUE / 2
    }
}
