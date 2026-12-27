package studio.app

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.script.model.ir.OpContext

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = FrameApp::class, qualifiers = "w412dp-h915dp-mdpi")
internal class ChatEdgeRecipientTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun firstTapOnTheTopVisibleRowOpensItsOwnThread() {
        val previous = RuntimeEnvironment.getFontScale()
        try {
            RuntimeEnvironment.setFontScale(DOUBLE)
            SlicePlayer(frames) { stage, root ->
                // Stop before press() dispatches its semantic action. The passive audit runs separately.
                if (stage == "chats" && root.upperRow() != null) throw AtUpperRow()
            }.use { player ->
                assertThrows(AtUpperRow::class.java) { player.playEpisodeOne() }
                player.pressTopRow()
            }
        } finally {
            RuntimeEnvironment.setFontScale(previous)
        }
    }

    private class AtUpperRow : RuntimeException()

    private fun View.upperRow() =
        sliceNodes()
            .filter { node ->
                !node.boundsInWindow.isEmpty && SemanticsActions.OnClick in node.config &&
                    generateSequence(node) { it.parent }.all { it.layoutInfo.isPlaced } &&
                    generateSequence(node.parent) { it.parent }.any { list ->
                        val axis = list.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)
                        axis != null && axis.value() > NO_SHIFT
                    }
            }.minByOrNull { it.boundsInWindow.top }

    private fun SlicePlayer.pressTopRow() {
        check(root === activity.window.decorView)
        val row = checkNotNull(root.upperRow())
        val labels = row.labels()
        val thread = title.cast.threads.single { thread -> labels.any { it.startsWith(thread.title) } }
        val id = thread.id
        val before = state
        check(before.viewState.openThread != id)
        val point = row.boundsInWindow.center
        val down = SystemClock.uptimeMillis()

        fun dispatch(action: Int) {
            val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, point.x, point.y, NO_FLAGS)
            try {
                event.source = InputDevice.SOURCE_TOUCHSCREEN
                check(activity.dispatchTouchEvent(event))
            } finally {
                event.recycle()
            }
        }

        dispatch(MotionEvent.ACTION_DOWN)
        frames.step()
        check(state.director.focus == before.director.focus)
        check(state.viewState.openThread == before.viewState.openThread)
        check(state.committedInputs == before.committedInputs && state.viewState.scroll == before.viewState.scroll)
        check(state.readThrough == before.readThrough && state.viewState.readThrough == before.viewState.readThrough)
        dispatch(MotionEvent.ACTION_UP)
        advanceUntil("fresh chat row tap") {
            state.viewState.openThread == id && state.director.focus == OpContext.InThread(id)
        }
        check(state.lastRejection == null)

        // Opening the recipient can publish its own viewport and read marks on a later frame.
        settle()
        val after = state
        check(after.viewState.openThread == id && after.director.focus == OpContext.InThread(id))
        check(after.lastRejection == null)
        check(after.viewState.scroll - id == before.viewState.scroll - id)
        check(after.readThrough - id == before.readThrough - id)
        check(after.viewState.readThrough - id == before.viewState.readThrough - id)
        check(after.readThrough == after.viewState.readThrough)
    }

    private companion object {
        const val DOUBLE = 2f
        const val NO_FLAGS = 0
    }
}
