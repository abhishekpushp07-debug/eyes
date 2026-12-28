package studio.apps.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.gesture.LocalSwipeRows
import studio.apps.chat.timeline.LocalTextRoute
import studio.apps.chat.timeline.PhotoRoutes
import studio.apps.chat.timeline.TextOption
import studio.apps.chat.timeline.TextRoute
import studio.kernel.ThreadId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
@Suppress("MagicNumber") // Synthetic mdpi cuts, including observations 31 and 44.
internal class TextRouteTest : ReplyFixture() {
    private val thread = ThreadId("test")

    @Test
    fun onlyCurrentTextActionsMoveBetweenTheCutAndMore() {
        checkQuickCut(thread)
        routed(1f, 177, 20, false)
        routed(1f, 105, 14, true)
        routed(1f, 105, 7, true)
        routed(1.3f, 69, 21, false)
        routed(1.3f, 162, 3, false)
        routed(1.3f, 69, 20, true)
        routed(2f, 119, 14, false)
        routed(2f, 119, 12, false)
        routed(2f, 215, 21, true)
        routed(2f, 215, 12, true)
    }

    @Test
    fun compactTextKeepsItsExpandedTouchUntilClipped() {
        val routes = PhotoRoutes(thread) { true }
        val list = LazyListState(1, 0)
        withConversation(content = {
            Column {
                val press = remember { PressBounds(mutableStateOf(null)) }
                Spacer(routes.more(Modifier.size(48.dp), press).clickable { headers++ })
                LazyColumn(Modifier.size(320.dp, 240.dp), state = list, reverseLayout = true) {
                    item { Spacer(Modifier.size(100.dp)) }
                    item { Spacer(Modifier.size(180.dp)) }
                    item {
                        val route = remember { TextRoute(routes, 2) { true } }
                        CompositionLocalProvider(LocalTextRoute provides route) { message(38, outgoing = false) }
                    }
                    item { Spacer(Modifier.size(100.dp)) }
                }
            }
        }) { view ->
            val direct = view.mediaNodes(true).single { SemanticsActions.OnLongClick in it.config }
            assertEquals(38f, direct.boundsInRoot.height)
            assertEquals(48f, direct.touchBoundsInRoot.intersect(view.viewport().boundsInRoot).height)
            assertTrue(routes.textOptions(thread).isEmpty())
            val hold = checkNotNull(direct.config[SemanticsActions.OnLongClick].action)
            view.shift(list, -23)
            view.settleChat(3)
            val cut = routes.textOptions(thread).single()
            assertFalse(hold())
            view.shift(list, 23)
            view.settleChat(3)
            assertFalse(cut.select() || hold())
            assertTrue(routes.textOptions(thread).isEmpty())
            val restored = view.mediaNodes(true).single { SemanticsActions.OnLongClick in it.config }
            assertTrue(checkNotNull(restored.config[SemanticsActions.OnLongClick].action)())
            assertEquals(2L, selection.key)
        }
    }

    @Test
    fun onlyAReachableHeaderCanTakeLockedTextActions() {
        val header = mutableStateOf(48)
        val routes = PhotoRoutes(thread) { true }
        val route = mutableStateOf<TextRoute?>(null)
        val list = LazyListState(1, 0)
        withConversation(content = {
            Column {
                val press = remember { PressBounds(mutableStateOf(null)) }
                Spacer(routes.more(Modifier.size(header.value.dp), press).clickable { headers++ })
                LazyColumn(Modifier.size(320.dp, 240.dp), state = list, reverseLayout = true) {
                    item { Spacer(Modifier.size(100.dp)) }
                    item { Spacer(Modifier.size(193.dp)) }
                    item {
                        CompositionLocalProvider(LocalTextRoute provides route.value) {
                            message(100, outgoing = true, canReply = { false })
                        }
                    }
                }
            }
        }) { view ->
            view.attachLockedRoute(routes, route)
            val original = routes.textOptions(thread).single()
            assertFalse(original.canReply || original.reply())
            header.value = 47
            view.checkHeader(header.value)
            assertTrue(routes.textOptions(thread).isEmpty())
            val direct = view.recipient(47, true, true)
            assertFalse(direct.reply()())
            val hold = checkNotNull(direct.config[SemanticsActions.OnLongClick].action)
            assertTrue(hold() && selection.clear())
            header.value = 48
            view.checkHeader(header.value)
            assertFalse(original.select() || hold())
            assertTrue(routes.textOptions(thread).single().select())
            assertEquals(0, replies)
        }
    }

    private fun ComposeView.attachLockedRoute(
        routes: PhotoRoutes,
        route: MutableState<TextRoute?>,
    ) {
        val initial = recipient(47, true, true)
        val staleHold = checkNotNull(initial.config[SemanticsActions.OnLongClick].action)
        val staleTap = checkNotNull(initial.config[SemanticsActions.OnClick].action)
        route.value = TextRoute(routes, 2) { false }
        checkHeader(48)
        assertFalse(staleHold())
        assertTrue(routes.textOptions(thread).single().select())
        assertFalse(staleTap())
        assertEquals(2L, selection.key)
        assertTrue(routes.textOptions(thread).single().clear())
    }

    private fun ComposeView.checkHeader(size: Int) {
        settleChat()
        val more = mediaNodes(true).single { it.boundsInRoot.width == size.toFloat() }
        assertEquals(size.toFloat(), more.boundsInWindow.height)
        settleChat()
    }

    private fun routed(
        scale: Float,
        height: Int,
        visible: Int,
        outgoing: Boolean,
    ) {
        val routes = PhotoRoutes(thread) { true }
        val list = LazyListState(1, 0)
        withConversation(ChatViewport(412, 915, scale), content = {
            Column {
                val press = remember { PressBounds(mutableStateOf(null)) }
                Spacer(routes.more(Modifier.size(48.dp), press).clickable { headers++ })
                LazyColumn(Modifier.size(388.dp, 480.dp), state = list, reverseLayout = true) {
                    item { Spacer(Modifier.size(height.dp)) }
                    item { Spacer(Modifier.size(432.dp)) }
                    item {
                        val route = remember { TextRoute(routes, 2) { true } }
                        CompositionLocalProvider(LocalTextRoute provides route, LocalSwipeRows provides swipes) {
                            message(height, outgoing)
                        }
                    }
                }
            }
        }) { view ->
            view.checkCut(list, visible - 48, outgoing, routes)
        }
    }

    private fun ComposeView.checkCut(
        list: LazyListState,
        delta: Int,
        outgoing: Boolean,
        routes: PhotoRoutes,
    ) {
        val start = replies
        val direct = recipient(48, outgoing, true)
        val reply = direct.reply()
        val hold = checkNotNull(direct.config[SemanticsActions.OnLongClick].action)
        val clear = checkNotNull(direct.config[SemanticsActions.OnClick].action)
        val dx = if (outgoing) -64f else 64f
        touch(49f, dx) {
            shift(list, delta)
            settleChat(3)
        }
        assertEquals(start, replies)
        checkEntry(routes)
        assertFalse(reply())
        assertFalse(hold())
        val option = routes.textOptions(thread).single()
        assertTrue(option.canReply && option.select())
        assertEquals(2L, selection.key)
        assertFalse(clear())
        checkReplacement(routes)
        assertTrue(routes.textOptions(thread).single().clear())
        assertFalse(option.reply())
        assertFalse(option.select())
        assertTrue(routes.textOptions(thread).single().reply())
        shift(list, -delta)
        settleChat(3)
        assertTrue(routes.textOptions(thread).isEmpty())
        assertFalse(option.reply())
        assertFalse(option.select())
        assertFalse(reply())
        checkRestored(outgoing, option)
        touch(95f, dx)
        assertEquals(start + 3, replies)
        checkHandoff(list, delta, outgoing, routes)
        settleChat(3)
        assertFalse(option.reply())
        assertTrue(routes.textOptions(thread).single().reply())
        assertEquals(start + 4, replies)
    }

    private fun ComposeView.checkHandoff(
        list: LazyListState,
        delta: Int,
        outgoing: Boolean,
        routes: PhotoRoutes,
    ) {
        val direct = recipient(48, outgoing, true)
        val reply = direct.reply()
        val hold = checkNotNull(direct.config[SemanticsActions.OnLongClick].action)
        val tap = checkNotNull(direct.config[SemanticsActions.OnClick].action)
        // Observe the placement before recomposition can retire the direct semantics.
        assertEquals(delta.toFloat(), list.dispatchRawDelta(delta.toFloat()))
        Snapshot.sendApplyNotifications()
        captureChat().recycle()
        val visible = 48 + delta
        assertEquals(visible.toFloat(), direct.boundsInWindow.height)
        assertEquals(visible + 24f, direct.touchBoundsInRoot.height)
        assertTrue(routes.textOptions(thread).single().canReply)
        if (mediaNodes().none { SemanticsActions.CustomActions in it.config }) {
            checkEntry(routes)
        } else {
            val clipped = recipient(visible, outgoing, true)
            assertSame(reply, clipped.reply())
            assertSame(hold, clipped.config[SemanticsActions.OnLongClick].action)
            assertSame(tap, clipped.config[SemanticsActions.OnClick].action)
        }
        selection.longPress(3L)
        assertFalse(tap())
        assertFalse(hold())
        assertFalse(reply())
        assertEquals(3L, selection.key)
        assertTrue(selection.clear())
        settleChat(1)
        checkEntry(routes)
    }

    private fun checkReplacement(routes: PhotoRoutes) {
        val retained = routes.textOptions(thread).single()
        selection.longPress(3L)
        assertFalse(retained.clear())
        assertEquals(3L, selection.key)
        selection.longPress(2L)
        assertFalse(retained.clear())
        assertFalse(retained.reply())
        assertFalse(retained.select())
        assertEquals(2L, selection.key)
    }

    private fun ComposeView.checkRestored(
        outgoing: Boolean,
        option: TextOption,
    ) {
        val current = recipient(48, outgoing, true)
        assertEquals(48f, current.boundsInWindow.height)
        assertTrue(checkNotNull(current.config[SemanticsActions.OnLongClick].action)())
        assertFalse(option.clear())
        assertTrue(checkNotNull(current.config[SemanticsActions.OnClick].action)())
        assertTrue(current.reply()())
    }

    private fun ComposeView.checkEntry(routes: PhotoRoutes) {
        assertTrue(routes.textOptions(ThreadId("other")).isEmpty())
        assertTrue("M" in mediaLabels(true))
        for (merged in listOf(false, true)) {
            val nodes = mediaNodes(merged)
            assertTrue(nodes.none { SemanticsActions.CustomActions in it.config })
            assertTrue(nodes.none { SemanticsActions.OnLongClick in it.config })
            val more = nodes.single { SemanticsActions.OnClick in it.config }
            assertEquals(48f, more.boundsInWindow.width)
            assertEquals(48f, more.boundsInWindow.height)
            assertEquals(more.boundsInRoot, more.touchBoundsInRoot.intersect(more.boundsInRoot))
        }
    }
}
