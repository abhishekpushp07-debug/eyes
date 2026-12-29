package studio.surfaces.timeline

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.testkit.ViewFrames

/** Real touches of the phone on the real board. Made for a screen on which one px is one dp. */
internal class TouchedBoard(
    private val view: NightView,
    private val still: Boolean = false,
) {
    private val frames = ViewFrames()
    private var host: ComposeView? = null
    private var desk: NightDesk? = null
    var open by mutableStateOf(true)
    var ticks = NONE
        private set
    val axis get() = checkNotNull(view.axis)

    fun play(test: TouchedBoard.() -> Unit) =
        frames.mount { screen ->
            host = screen
            screen.setContent {
                StudioTheme(reduceMotion = still) {
                    CompositionLocalProvider(LocalHapticPlayer provides { ticks++ }) {
                        if (open) nightBoard(view, Modifier.fillMaxSize()) { desk = it }
                    }
                }
            }
            pass(SETTLES)
            test()
        }

    /** Lets the time pass and lays out what is new, as the phone does before it draws. */
    fun pass(millis: Long) {
        frames.advance(millis)
        (host?.getChildAt(NONE) as RootForTest).measureAndLayoutForTest()
        frames.advance(millis)
    }

    fun frame() = frames.advance(FRAME)

    /** On the thread in [column], [y] dp under the names. */
    fun touch(
        type: Int,
        y: Float,
        down: Long = SystemClock.uptimeMillis(),
        column: Int = NONE,
    ) {
        val screen = checkNotNull(host)
        val x = checkNotNull(desk).columns.thread(column).toFloat()
        val names = screen.height - axis.reach.height.toFloat()
        val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), type, x, names + y, NONE)
        try {
            screen.dispatchTouchEvent(event)
        } finally {
            event.recycle()
        }
        frame()
    }

    fun tap(
        y: Float,
        column: Int = NONE,
    ) {
        val down = SystemClock.uptimeMillis()
        touch(MotionEvent.ACTION_DOWN, y, down, column)
        touch(MotionEvent.ACTION_UP, y, down, column)
        pass(SETTLES)
    }

    private companion object {
        const val NONE = 0
        const val FRAME = 16L
        const val SETTLES = 400L
    }
}
