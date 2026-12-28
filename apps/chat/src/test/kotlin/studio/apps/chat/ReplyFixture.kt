package studio.apps.chat

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import studio.apps.chat.gesture.SwipeReply
import studio.apps.chat.gesture.SwipeRows
import studio.apps.chat.gesture.SwipeTarget
import studio.apps.chat.gesture.replyBubble
import studio.apps.chat.live.Receipts
import studio.apps.chat.timeline.BubbleInk
import studio.apps.chat.timeline.BubbleInput
import studio.apps.chat.timeline.BubbleReceipts
import studio.apps.chat.timeline.BubbleSpec
import studio.apps.chat.timeline.BubbleStyle
import studio.apps.chat.timeline.PixelSize
import studio.apps.chat.timeline.RowCacheBudget
import studio.apps.chat.timeline.Selection
import studio.apps.chat.timeline.ThreadTicks
import studio.apps.chat.timeline.TickStyle
import studio.apps.chat.timeline.conversationBubble
import studio.apps.chat.timeline.forwardedMessage
import studio.apps.chat.timeline.receiptBubble
import studio.apps.chat.timeline.rememberBubblePaths
import studio.apps.chat.timeline.rememberRowLayouts
import studio.apps.chat.timeline.selectMessage
import studio.engine.director.DirectorState
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

@Suppress("MagicNumber")
internal abstract class ReplyFixture {
    protected val selection = Selection({})
    protected val swipes = SwipeRows()
    protected var replies = 0
    protected var headers = 0

    @Composable
    protected fun message(
        height: Int,
        outgoing: Boolean,
        forwarded: Boolean = false,
        canReply: () -> Boolean = { true },
    ) {
        val layouts = rememberRowLayouts(388, 0, RowCacheBudget(1, 2), style = { TextStyle(fontSize = 12.sp) })
        val glyphs = layouts.prepare(BubbleInput(2, "M", null, "0"), outgoing)
        val row = glyphs.copy(layout = glyphs.layout.copy(size = PixelSize(310, height)))
        val style = BubbleStyle(BubbleSpec.corners(outgoing, true, 1f), BubbleInk(0, 0, 0, 0, 0), "M")
        val paths = rememberBubblePaths()
        val target =
            remember(outgoing, canReply) {
                SwipeTarget(SwipeReply(outgoing, {}, canReply) { replies++ }, outgoing) { false }
            }
        withMessageActions({ true }) {
            val body: @Composable () -> Unit = {
                val select = Modifier.selectMessage(2, selection, "hold")
                if (outgoing) {
                    val owner = remember { Receipts(ThreadTicks(), DirectorState()) }
                    val ticks = BubbleReceipts(owner, TickStyle(Color.Gray, Color.Blue))
                    receiptBubble(row, style, paths, ticks, select)
                } else {
                    conversationBubble(row, style, paths, select)
                }
            }
            target.replyBubble("reply", true, {}) {
                if (forwarded) forwardedMessage("Forwarded", outgoing, Modifier, body) else body()
            }
        }
    }

    protected fun ComposeView.shift(
        list: LazyListState,
        delta: Int,
    ) {
        assertEquals(delta.toFloat(), list.dispatchRawDelta(delta.toFloat()))
        settleChat(1)
    }

    protected fun ComposeView.viewport() = mediaNodes(true).single { SemanticsActions.ScrollBy in it.config }

    protected fun SemanticsNode.reply() = config[SemanticsActions.CustomActions].single().action

    protected fun ComposeView.recipient(
        visible: Int,
        outgoing: Boolean,
        placed: Boolean,
    ): SemanticsNode {
        val child = mediaNodes().single { SemanticsActions.CustomActions in it.config }
        val owner = mediaNodes(true).single { SemanticsActions.CustomActions in it.config }
        assertEquals(outgoing, child.id != owner.id)
        assertSame(child.reply(), owner.reply())
        assertEquals(placed, generateSequence(child.layoutInfo) { it.parentInfo }.all { it.isPlaced })
        assertEquals(310f, child.boundsInRoot.width)
        assertEquals(visible.toFloat(), child.boundsInRoot.height)
        assertEquals(child.boundsInRoot, owner.boundsInRoot)
        assertEquals(owner.boundsInRoot, owner.touchBoundsInRoot.intersect(viewport().boundsInRoot))
        return owner
    }

    protected fun ComposeView.touch(
        y: Float,
        dx: Float = 0f,
        held: () -> Unit = {},
    ) {
        val start = SystemClock.uptimeMillis()

        fun send(action: Int) {
            val x = if (action == MotionEvent.ACTION_DOWN) 206f else 206f + dx
            val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, x, y, 0)
            dispatchTouchEvent(event)
            event.recycle()
            settleChat(1)
        }

        send(MotionEvent.ACTION_DOWN)
        if (dx != 0f) send(MotionEvent.ACTION_MOVE)
        held()
        send(MotionEvent.ACTION_UP)
        var remaining = 60
        while (swipes.active.isNotEmpty() && remaining-- > 0) settleChat(1)
        assertTrue(swipes.active.isEmpty())
    }
}
