package studio.apps.chat

import android.os.SystemClock
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import studio.apps.chat.timeline.FOLLOW_LATEST_DP
import studio.ui.phone.shell.PhoneFrameTag
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private const val SHADE_FRAMES = 36
private const val ONE_FRAME = 1
private const val TRANSPARENT = 0f
private const val SHORT_DRAG_PX = 160f
private const val PRESS_MS = 0L
private const val MOVE_MS = 300L
private const val RELEASE_MS = 450L
private const val NO_META = 0

internal enum class HistoryPress { IMMEDIATE, SETTLED, BEFORE_LAYOUT, SHORT_DRAG }

internal class CoveredHistory(
    private val press: HistoryPress,
) {
    private val page = PhoneFrameTag(PhoneFrameTag.Screen.CHAT, null)
    private var frame: PhoneFrameTag? = null
    val publish: (PhoneFrameTag?) -> Unit = { frame = it }

    fun check(
        view: ComposeView,
        corner: SemanticsNode,
        row: SemanticsNode,
        unchanged: () -> Unit,
    ) {
        assertEquals(page, frame)
        val list = view.timelineNode().id
        val original = view.position(list, row.id)
        val show = assertNotNull(corner.chatLabel())
        val current = view.messageNode(show)
        assertEquals(corner.id, current.id)
        val retained = assertNotNull(current.config[SemanticsActions.OnClick].action)

        fun stationary(
            accepted: Boolean,
            covered: Boolean = true,
        ) {
            val samples =
                List(SHADE_FRAMES) {
                    view.settleChat(ONE_FRAME)
                    view.position(list, row.id)
                }.distinct()
            if (covered) view.checkShade(show)
            assertFalse(accepted, "Unexpected history activation from $original to $samples")
            assertEquals(listOf(original), samples)
            unchanged()
        }

        val handle = view.handle()
        if (press == HistoryPress.SHORT_DRAG) {
            view.shortDrag(handle, retained) { stationary(it) }
        } else {
            view.openShade(handle, retained, row.size.height - original.clipped.height) { stationary(it) }
        }
        view.restore(corner, retained) { stationary(it, covered = false) }
    }

    private fun ComposeView.openShade(
        handle: SemanticsNode,
        retained: () -> Boolean,
        hidden: Float,
        stationary: (Boolean) -> Unit,
    ) {
        val open = handle.notifications()
        // At mdpi this reveal must first measure the new footer. Cover it before any layout.
        if (press == HistoryPress.BEFORE_LAYOUT) {
            assertTrue(hidden > FOLLOW_LATEST_DP)
            assertTrue(retained())
        }
        assertTrue(open.action())
        assertFalse(open.action())
        if (press == HistoryPress.SETTLED) stationary(false)
        stationary(press != HistoryPress.BEFORE_LAYOUT && retained())
        (context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
    }

    private fun ComposeView.handle() =
        chatNodes().single { node ->
            node.config.getOrNull(SemanticsActions.CustomActions)?.any { it.label == "Notifications" } == true
        }

    private fun SemanticsNode.notifications() =
        config[SemanticsActions.CustomActions].single { it.label == "Notifications" }

    private fun ComposeView.shortDrag(
        handle: SemanticsNode,
        retained: () -> Boolean,
        stationary: (Boolean) -> Unit,
    ) {
        val open = handle.notifications()
        val start = handle.boundsInRoot.center
        val down = SystemClock.uptimeMillis()

        fun send(
            action: Int,
            y: Float,
            elapsed: Long,
        ) {
            val event = MotionEvent.obtain(down, down + elapsed, action, start.x, y, NO_META)
            try {
                assertTrue(dispatchTouchEvent(event))
            } finally {
                event.recycle()
            }
        }
        send(MotionEvent.ACTION_DOWN, start.y, PRESS_MS)
        settleChat()
        // TimelineFinger pumps a frame after each move. Call the retained action before that first frame.
        send(MotionEvent.ACTION_MOVE, start.y + SHORT_DRAG_PX, MOVE_MS)
        val accepted = retained()
        assertFalse(open.action())
        stationary(accepted)
        send(MotionEvent.ACTION_UP, start.y + SHORT_DRAG_PX, RELEASE_MS)
    }

    private fun ComposeView.restore(
        corner: SemanticsNode,
        retained: () -> Boolean,
        stationary: (Boolean) -> Unit,
    ) {
        settleChat(SHADE_FRAMES)
        assertEquals(page, frame)
        stationary(retained())
        val restored = messageNode(assertNotNull(corner.chatLabel()))
        val subject = corner.config[SemanticsProperties.StateDescription]
        assertEquals(subject, restored.config[SemanticsProperties.StateDescription])
        val fresh = assertNotNull(restored.config[SemanticsActions.OnClick].action)
        assertTrue(fresh())
        assertFalse(fresh())
    }

    private fun ComposeView.checkShade(show: String) {
        assertEquals(page.copy(surface = PhoneFrameTag.Surface.SHADE), frame)
        assertFalse(chatNodes().any { it.chatLabel() == show })
        if (press == HistoryPress.SHORT_DRAG) return
        val notice = messageNode("Arrival")
        assertTrue(notice.layoutInfo.isPlaced && notice.computeEffectiveAlpha() > TRANSPARENT)
        assertNotNull(notice.config[SemanticsActions.OnClick].action)
    }

    private data class Position(
        val viewport: Rect,
        val axis: Float,
        val clipped: Rect,
    )

    private fun ComposeView.position(
        listId: Int,
        rowId: Int,
    ): Position {
        // The merged tree hides the page under the shade. Follow the original IDs in the unmerged tree.
        val nodes = mediaNodes()
        val list = nodes.single { it.id == listId }
        val row = nodes.single { it.id == rowId }
        assertTrue(list.layoutInfo.isPlaced && row.layoutInfo.isPlaced)
        val offset = list.config[SemanticsProperties.VerticalScrollAxisRange].value()
        return Position(list.boundsInRoot, offset, row.boundsInRoot)
    }
}
