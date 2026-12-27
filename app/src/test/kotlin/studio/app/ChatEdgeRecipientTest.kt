package studio.app

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.engine.session.SessionState
import studio.script.model.ir.OpContext

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = FrameApp::class, qualifiers = "w412dp-h915dp-mdpi")
internal class ChatEdgeRecipientTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun firstTapOnTheTopVisibleRowOpensItsOwnThread() = checkTap(reveal = false)

    @Test
    fun firstTapAfterRevealingTheTopRowOpensItsOwnThread() = checkTap(reveal = true)

    private fun checkTap(reveal: Boolean) {
        val previous = RuntimeEnvironment.getFontScale()
        try {
            RuntimeEnvironment.setFontScale(DOUBLE)
            SlicePlayer(frames) { stage, root ->
                // Stop before press() dispatches its semantic action. The passive audit runs separately.
                if (stage == "chats" && root.upperRow() != null) throw AtUpperRow()
            }.use { player ->
                assertThrows(AtUpperRow::class.java) { player.playEpisodeOne() }
                player.pressTopRow(reveal)
            }
        } finally {
            RuntimeEnvironment.setFontScale(previous)
        }
    }

    private class AtUpperRow : RuntimeException()

    private fun SemanticsNode.placedWithParents() = generateSequence(this) { it.parent }.all { it.layoutInfo.isPlaced }

    private fun View.upperRow() =
        sliceNodes()
            .filter { node ->
                !node.boundsInWindow.isEmpty && SemanticsActions.OnClick in node.config &&
                    node.placedWithParents() &&
                    generateSequence(node.parent) { it.parent }.any { list ->
                        val axis = list.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)
                        axis != null && axis.value() > NO_SHIFT
                    }
            }.minByOrNull { it.boundsInWindow.top }

    private fun SlicePlayer.recipient(row: SemanticsNode) =
        row.labels().let { labels ->
            title.cast.threads
                .single { thread -> labels.any { it.startsWith(thread.title) } }
                .id
        }

    private fun SlicePlayer.scrollRow(
        row: SemanticsNode,
        delta: Float,
    ) {
        val scroll =
            generateSequence(row.parent) { it.parent }
                .firstNotNullOfOrNull { it.config.getOrNull(SemanticsActions.ScrollBy)?.action }
        val before = state
        check(scroll?.invoke(NO_SHIFT, delta) == true)
        repeat(SCROLL_FRAMES) {
            frames.step()
            state.checkUnchanged(before)
        }
    }

    private fun SlicePlayer.revealTopRow(initial: SemanticsNode): SemanticsNode {
        val bounds = initial.boundsInWindow
        // An exact row boundary needs a partial step toward the preceding row first.
        val clipped =
            if (bounds.height < initial.size.height) {
                initial
            } else {
                scrollRow(initial, bounds.top - bounds.center.y)
                checkNotNull(root.upperRow())
            }
        val missing = clipped.size.height - clipped.boundsInWindow.height
        check(missing > NO_SHIFT)
        val height = clipped.size.height.toFloat()
        val id = recipient(clipped)
        scrollRow(clipped, -missing)
        val revealed = nodes().single { it.id == clipped.id }
        check(revealed.placedWithParents() && recipient(revealed) == id)
        check(revealed.boundsInWindow.height == height && revealed.size.height.toFloat() == height)
        return revealed
    }

    private fun SlicePlayer.pressTopRow(reveal: Boolean) {
        check(root === activity.window.decorView)
        val before = state
        val initial = checkNotNull(root.upperRow())
        val row = if (reveal) revealTopRow(initial) else initial
        val id = recipient(row)
        val target = OpContext.InThread(id)
        check(before.viewState.openThread != id)
        if (reveal) state.checkUnchanged(before)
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
        state.checkUnchanged(before)
        dispatch(MotionEvent.ACTION_UP)
        var previous = before

        fun recipientOpen(): Boolean {
            val current = state
            current.checkRecipient(previous, target)
            previous = current
            return current.viewState.openThread == id && current.director.focus == target
        }

        advanceUntil("fresh chat row tap", ::recipientOpen)
        // The recipient can publish its viewport and read marks on a later frame.
        repeat(SETTLE_FRAMES) {
            frames.step()
            check(recipientOpen())
        }
    }

    private fun SessionState.checkUnchanged(before: SessionState) {
        check(director.focus == before.director.focus && viewState.openThread == before.viewState.openThread)
        check(committedInputs == before.committedInputs && viewState.scroll == before.viewState.scroll)
        check(readThrough == before.readThrough && viewState.readThrough == before.viewState.readThrough)
        check(lastRejection == before.lastRejection)
    }

    private fun SessionState.checkRecipient(
        before: SessionState,
        target: OpContext.InThread,
    ) {
        val id = target.id
        check(lastRejection == null)
        check(viewState.openThread == before.viewState.openThread || viewState.openThread == id)
        val focus = director.focus
        if (focus is OpContext.InThread) check(focus == before.director.focus || focus == target)
        check(viewState.scroll - id == before.viewState.scroll - id)
        check(readThrough - id == before.readThrough - id)
        check(viewState.readThrough - id == before.viewState.readThrough - id)
        check(readThrough == viewState.readThrough)
        val anchor = viewState.scroll[id]
        if (anchor != null && anchor != before.viewState.scroll[id]) {
            check(anchor.offset >= MIN_OFFSET && view.items(target).any { it.seq == anchor.seq })
        }
        if (readThrough[id] != before.readThrough[id]) {
            val mark = checkNotNull(readThrough[id])
            check(mark > (before.readThrough[id] ?: Int.MIN_VALUE) && view.items(target).any { it.seq == mark })
        }
    }

    private companion object {
        const val SCROLL_FRAMES = 24
        const val SETTLE_FRAMES = 5
        const val DOUBLE = 2f
        const val MIN_OFFSET = 0
        const val NO_FLAGS = 0
    }
}
