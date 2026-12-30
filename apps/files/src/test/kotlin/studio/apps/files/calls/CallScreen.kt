package studio.apps.files.calls

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getAllSemanticsNodes
import studio.ui.testkit.ViewFrames

/** One finger and one screen reader, where one px is one dp. */
internal fun callScreen(
    content: @Composable () -> Unit,
    play: CallScreen.() -> Unit,
) {
    val frames = ViewFrames()
    frames.mount { view ->
        view.setContent(content)
        CallScreen(view, frames).play()
    }
}

internal class CallScreen(
    private val view: ComposeView,
    private val frames: ViewFrames,
) {
    private val root get() = view.getChildAt(NOTHING) as RootForTest

    fun nodes(): List<SemanticsNode> = root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)

    fun pass(millis: Long) {
        frames.advance(millis)
        root.measureAndLayoutForTest()
    }

    fun tap(
        x: Float,
        y: Float,
    ) {
        val down = SystemClock.uptimeMillis()
        for (type in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), type, x, y, NOTHING)
            try {
                view.dispatchTouchEvent(event)
            } finally {
                event.recycle()
            }
            pass(FRAME)
        }
    }
}

private const val NOTHING = 0
private const val FRAME = 16L
