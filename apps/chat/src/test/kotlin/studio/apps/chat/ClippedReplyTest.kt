package studio.apps.chat

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.gesture.LocalSwipeRows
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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
@Suppress("MagicNumber") // Synthetic mdpi cuts, including observations 31 and 44.
internal class ClippedReplyTest {
    private val selection = Selection({})
    private val swipes = SwipeRows()
    private var replies = 0
    private var headers = 0

    @Test
    fun directReplySurvivesRevealButNotUnplacement() {
        exercise(1f, 176 until 807, 19 until 196, false)
        exercise(1.3f, 96 until 606, -63 until 99, false)
        exercise(2f, 261 until 801, 154 until 273, false)
    }

    @Test
    fun receiptMergesOnlyTheCurrentBubbleReply() {
        exercise(1f, 176 until 807, 85 until 190, true)
        exercise(1.3f, 205 until 807, 156 until 225, true)
        exercise(2f, 261 until 801, 67 until 282, true)
    }

    @Composable
    private fun message(
        height: Int,
        outgoing: Boolean,
        forwarded: Boolean = false,
    ) {
        val layouts = rememberRowLayouts(388, 0, RowCacheBudget(1, 2), style = { TextStyle(fontSize = 12.sp) })
        val glyphs = layouts.prepare(BubbleInput(2, "M", null, "0"), outgoing)
        val row = glyphs.copy(layout = glyphs.layout.copy(size = PixelSize(310, height)))
        val style = BubbleStyle(BubbleSpec.corners(outgoing, true, 1f), BubbleInk(0, 0, 0, 0, 0), "M")
        val paths = rememberBubblePaths()
        val target = remember { SwipeTarget(SwipeReply(outgoing, {}) { replies++ }, outgoing) { false } }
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

    @Test
    fun aForwardingLabelAloneCannotKeepTheReceiptActive() {
        val list = LazyListState()
        withConversation(ChatViewport(412, 915, 1.3f), content = {
            Column {
                LazyColumn(Modifier.size(388.dp, 480.dp), state = list, reverseLayout = true) {
                    item { message(69, outgoing = true, forwarded = true) }
                    item { Spacer(Modifier.size(388.dp, 600.dp)) }
                }
            }
        }) { view ->
            fun owner() = view.mediaNodes(true).single { SemanticsActions.CustomActions in it.config }
            val original = owner()
            val saved = original.reply()
            view.shift(list, 69)
            val hidden = owner()
            val away = hidden.reply()
            assertTrue(hidden.layoutInfo.isPlaced && hidden.boundsInRoot.isEmpty)
            assertFalse(saved())
            assertFalse(checkNotNull(hidden.config[SemanticsActions.OnLongClick].action)())
            view.shift(list, -48)
            assertEquals(original.id, view.recipient(48, true, true).id)
            view.settleChat(1)
            assertFalse(saved())
            assertFalse(away())
            assertTrue(view.recipient(48, true, true).reply()())
            assertEquals(1, replies)
        }
    }

    private fun exercise(
        scale: Float,
        viewport: IntRange,
        row: IntRange,
        outgoing: Boolean,
    ) {
        val list = LazyListState(1, 0)
        val top = viewport.first
        val height = row.count()
        val visible = row.last - top + 1
        withConversation(ChatViewport(412, 915, scale), content = {
            Column(Modifier.padding(horizontal = 12.dp)) {
                Spacer(Modifier.size(388.dp, top.dp).clickable { headers++ })
                LazyColumn(
                    Modifier.size(388.dp, viewport.count().dp),
                    state = list,
                    reverseLayout = true,
                    horizontalAlignment = if (outgoing) Alignment.End else Alignment.Start,
                ) {
                    item { Spacer(Modifier.size(height.dp)) }
                    item { Spacer(Modifier.size((viewport.last - row.last).dp)) }
                    item {
                        CompositionLocalProvider(LocalSwipeRows provides swipes) { message(height, outgoing) }
                    }
                }
            }
        }) { view ->
            val start = replies
            view.holdAcrossCut(list, top, visible, outgoing)
            view.interrupt(list, row, top, outgoing)
            val scroll = checkNotNull(view.viewport().config[SemanticsActions.ScrollBy].action)
            assertTrue(scroll(0f, (48 - visible).toFloat()))
            view.settleChat(1)
            var remaining = 60
            while (list.isScrollInProgress && remaining-- > 0) view.settleChat(1)
            assertFalse(list.isScrollInProgress)
            assertTrue(view.recipient(48, outgoing, true).reply()())
            view.touch(top + 47f, if (outgoing) -64f else 64f)
            assertEquals(start + 4, replies)
        }
    }

    private fun ComposeView.shift(
        list: LazyListState,
        delta: Int,
    ) {
        assertEquals(delta.toFloat(), list.dispatchRawDelta(delta.toFloat()))
        settleChat(1)
    }

    private fun ComposeView.holdAcrossCut(
        list: LazyListState,
        top: Int,
        visible: Int,
        outgoing: Boolean,
    ) {
        val y = top + visible / 2f
        val edge = visible - visible / 2
        for (distance in listOf(edge, edge - 1)) {
            fun cut() {
                shift(list, -distance)
                val bottom = recipient(visible - distance, outgoing, true).boundsInRoot.bottom
                assertEquals(distance < edge, y < bottom)
                shift(list, distance)
            }
            val expected = if (distance < edge) replies + 1 else replies
            touch(y) {
                cut()
                settleChat(37)
            }
            assertEquals(distance < edge, selection.clear())
            touch(y, if (outgoing) -64f else 64f, ::cut)
            assertEquals(expected, replies)
        }
    }

    private fun ComposeView.interrupt(
        list: LazyListState,
        row: IntRange,
        top: Int,
        outgoing: Boolean,
    ) {
        val before = headers
        val start = replies
        val visible = row.last - top + 1
        val initial = recipient(visible, outgoing, true)
        assertEquals(row.first.toFloat(), initial.positionInRoot.y)
        assertEquals(row.count(), initial.size.height)
        assertEquals(visible + 24f, initial.touchBoundsInRoot.height)
        val retained = initial.reply()
        val hold = checkNotNull(initial.config[SemanticsActions.OnLongClick].action)
        val y = top + visible / 2f
        touch(top - 1f)
        assertEquals(before + 1, headers)
        touch(y, if (outgoing) -64f else 64f) {
            assertEquals(1, swipes.active.size)
            shift(list, -row.count())
            val cached = recipient(visible, outgoing, false)
            assertEquals(initial.id, cached.id)
            val away = cached.reply()
            assertFalse(retained())
            assertFalse(away())
            assertFalse(hold())
            shift(list, row.count())
            assertEquals(initial.id, recipient(visible, outgoing, true).id)
            assertFalse(retained())
            assertFalse(away())
            assertFalse(hold())
        }
        assertEquals(start, replies)
        val current = recipient(visible, outgoing, true)
        assertTrue(checkNotNull(current.config[SemanticsActions.OnLongClick].action)())
        assertEquals(2L, selection.key)
        assertTrue(checkNotNull(current.config[SemanticsActions.OnClick].action)())
        assertTrue(current.reply()())
        assertEquals(start + 1, replies)
    }

    private fun ComposeView.viewport() = mediaNodes(true).single { SemanticsActions.ScrollBy in it.config }

    private fun SemanticsNode.reply() = config[SemanticsActions.CustomActions].single().action

    private fun ComposeView.recipient(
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

    private fun ComposeView.touch(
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
