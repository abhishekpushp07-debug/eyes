package studio.surfaces.timeline

import android.os.SystemClock
import android.view.MotionEvent
import android.view.ViewConfiguration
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
        val names = checkNotNull(host).height - axis.reach.height.toFloat()
        at(type, checkNotNull(desk).columns.thread(column).toFloat(), names + y, down)
    }

    /** What a finger moves before it is no tap any more. */
    val slop: Float get() = ViewConfiguration.get(checkNotNull(host).context).scaledTouchSlop.toFloat()

    /** Anywhere on the board. */
    fun at(
        type: Int,
        x: Float,
        y: Float,
        down: Long,
    ) {
        val screen = checkNotNull(host)
        val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), type, x, y, NONE)
        try {
            screen.dispatchTouchEvent(event)
        } finally {
            event.recycle()
        }
        frame()
    }

    /** A quick touch anywhere on the board. */
    fun press(
        x: Float,
        y: Float,
    ) {
        val down = SystemClock.uptimeMillis()
        at(MotionEvent.ACTION_DOWN, x, y, down)
        at(MotionEvent.ACTION_UP, x, y, down)
    }

    /** The last row of what lies at the foot, as his finger finds it. */
    fun pressLast(rows: Int) {
        val screen = checkNotNull(host)
        press(screen.width / HALF, screen.height - view.peek.height.toFloat() / rows / HALF)
        pass(SETTLES)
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
        const val HALF = 2f
        const val SETTLES = 400L
    }
}
