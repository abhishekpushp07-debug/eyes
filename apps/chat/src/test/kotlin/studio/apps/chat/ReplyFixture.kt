package studio.apps.chat

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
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
import studio.apps.chat.timeline.LocalTextRoute
import studio.apps.chat.timeline.PhotoRoutes
import studio.apps.chat.timeline.PixelSize
import studio.apps.chat.timeline.RowCacheBudget
import studio.apps.chat.timeline.Selection
import studio.apps.chat.timeline.TextRoute
import studio.apps.chat.timeline.ThreadTicks
import studio.apps.chat.timeline.TickStyle
import studio.apps.chat.timeline.conversationBubble
import studio.apps.chat.timeline.forwardedMessage
import studio.apps.chat.timeline.receiptBubble
import studio.apps.chat.timeline.rememberBubblePaths
import studio.apps.chat.timeline.rememberRowLayouts
import studio.apps.chat.timeline.selectMessage
import studio.engine.director.DirectorState
import studio.kernel.ThreadId
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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

    protected fun checkQuickCut(thread: ThreadId) {
        val routes = PhotoRoutes(thread) { true }
        val route = TextRoute(routes, 2) { true }
        val visible = mutableIntStateOf(48)
        val header = mutableIntStateOf(48)
        withConversation(ChatViewport(scale = 1.3f), content = {
            Box {
                val press = remember { PressBounds(mutableStateOf(null)) }
                val button = Modifier.offset { IntOffset(310, header.intValue - 48) }.size(48.dp)
                Spacer(routes.more(button, press).clickable { headers++ })
                Box(Modifier.offset { IntOffset(0, visible.intValue - 69) }) {
                    CompositionLocalProvider(LocalTextRoute provides route) { message(69, outgoing = false) }
                }
            }
        }) { view ->
            // Draw both placements before the next recomposition can dispose the original callbacks.
            fun place(height: Int) {
                visible.intValue = height
                Snapshot.sendApplyNotifications()
                view.captureChat().recycle()
                view.ownerAt(height)
            }

            val original = view.ownerAt(48)
            val reply = original.reply()
            val hold = checkNotNull(original.config[SemanticsActions.OnLongClick].action)
            place(47)
            val cut = routes.textOptions(thread).single()
            assertFalse(reply() || hold())
            place(48)
            assertTrue(routes.textOptions(thread).isEmpty())
            assertFalse(cut.reply())
            assertFalse(reply())
            assertFalse(hold())
            view.settleChat()
            assertFalse(reply() || hold())
            assertTrue(view.ownerAt(48).reply()())
            assertEquals(1, replies)
            place(47)
            view.moreFallback(routes, header)
        }
    }

    private fun ComposeView.moreFallback(
        routes: PhotoRoutes,
        header: MutableIntState,
    ) {
        fun more(height: Int) {
            header.intValue = height
            Snapshot.sendApplyNotifications()
            captureChat().recycle()
            val button = mediaNodes(true).single { it.boundsInRoot.width == 48f }
            assertEquals(height.toFloat(), button.boundsInWindow.height)
        }

        more(46)
        settleChat()
        val fallback = ownerAt(47)
        val respond = fallback.reply()
        val select = checkNotNull(fallback.config[SemanticsActions.OnLongClick].action)
        more(48)
        val moved = routes.textOptions(routes.thread).single()
        assertFalse(respond())
        assertFalse(select())
        more(46)
        assertTrue(routes.textOptions(routes.thread).isEmpty())
        assertFalse(moved.reply() || moved.select())
        assertFalse(respond())
        assertFalse(select())
        settleChat()
        assertTrue(ownerAt(47).reply()())
        assertEquals(2, replies)
    }

    private fun ComposeView.ownerAt(height: Int): SemanticsNode {
        val owner = mediaNodes(true).single { SemanticsActions.CustomActions in it.config }
        val window = Rect(0f, 0f, width.toFloat(), this.height.toFloat())
        assertEquals(height.toFloat(), owner.boundsInWindow.height)
        assertEquals(height.toFloat(), owner.touchBoundsInRoot.intersect(window).height)
        return owner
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
