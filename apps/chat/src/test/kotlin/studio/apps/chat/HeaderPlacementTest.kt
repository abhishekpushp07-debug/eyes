package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.replyAction
import studio.apps.chat.timeline.PhotoRoutes
import studio.apps.chat.timeline.Selection
import studio.apps.chat.timeline.TextRoute
import studio.apps.chat.timeline.visibleInRoot
import studio.kernel.ThreadId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

private const val TARGET = 48
private const val LARGE = 1.3f
private const val DOUBLE = 2f
private const val LARGE_CUT = 21
private const val DOUBLE_CUT = 14
private const val MESSAGE = 2
private const val ROW_LABEL = "row"
private const val REPLY_LABEL = "reply"

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class HeaderPlacementTest {
    private val routes = PhotoRoutes(ThreadId("test")) { true }
    private val placed = mutableStateOf<PressBounds?>(null)
    private val first = PressBounds(mutableStateOf(null))
    private val next = PressBounds(mutableStateOf(null))
    private val header = mutableStateOf(first, neverEqualPolicy())
    private val row = PressBounds(mutableStateOf(null))
    private val route = TextRoute(routes, MESSAGE) { true }
    private val pick = Selection.Pick(null)
    private val quotes = mutableListOf<Int>()
    private var direct: (() -> Boolean)? = null
    private var placement: LayoutCoordinates? = null
    private var global: Rect? = null
    private val button =
        Modifier
            .size(TARGET.dp)
            .onPlaced { placement = it }
            .onGloballyPositioned { global = it.visibleInRoot() }

    @Test
    fun sameSizeReplacementAtLargeText() = exercise(LARGE, LARGE_CUT)

    @Test
    fun sameSizeReplacementAtDoubleText() = exercise(DOUBLE, DOUBLE_CUT)

    private fun exercise(
        scale: Float,
        visible: Int,
    ) {
        withConversation(ChatViewport(scale = scale), content = {
            Box {
                val owner = header.value
                Layout(content = { Spacer(routes.more(button, owner)) }) { children, constraints ->
                    val child = children.single().measure(constraints)
                    layout(child.width, child.height) {
                        if (placed.value === owner) child.place(IntOffset.Zero)
                    }
                }
                route.bindSelection(row, { false }, { false }) { pick }
                route.bindLabel(ROW_LABEL)
                route.bindReply { quotes.add(route.seq) }
                val allowed = route.direct()
                SideEffect { direct = allowed }
                val base =
                    Modifier
                        .offset { IntOffset(TARGET, visible - TARGET) }
                        .size(TARGET.dp)
                        .then(row.modifier)
                        .onGloballyPositioned { route.short = it.visibleInRoot().height < TARGET }
                Spacer(if (allowed == null) base else base.replyAction(REPLY_LABEL, allowed) { quotes.add(route.seq) })
            }
        }) { view ->
            assertEquals(visible.toFloat(), assertNotNull(row.exposed).visibleInRoot().height)
            assertNull(placement)
            assertNull(global)
            assertTrue(routes.owns(first, routes.interval))
            val original = view.fallback()
            placed.value = first
            view.drawHeader(first)
            assertFalse(original())
            view.replace()
            view.reenter()
        }
    }

    private fun ComposeView.replace() {
        val interval = routes.interval
        val token = assertNotNull(first.token)
        val previous = assertNotNull(route.option())
        val frame = placement
        header.value = first
        settleChat()
        assertSame(interval, routes.interval)
        assertSame(token, first.token)
        assertEquals(previous, route.option())

        // Settling the attached activity can lay out the replacement. Only the first owner has placement yet.
        placement = null
        global = null
        header.value = next
        settleChat()
        assertTrue(routes.owns(next, routes.interval))
        assertFalse(routes.owns(first, routes.interval))
        assertNotSame(interval, routes.interval)
        assertNull(first.token)
        assertFalse(first.visible())
        assertNull(placement)
        assertNull(global)
        assertNull(next.token)
        assertNull(routes.token())
        assertFalse(previous.reply())
        val fallback = assertNotNull(direct)
        assertTrue(fallback())
        placed.value = next
        drawHeader(next)
        assertSame(frame, placement)
        assertNull(first.token)
        assertFalse(first.visible())
        assertNotSame(token, next.token)
        assertFalse(fallback())
    }

    private fun ComposeView.reenter() {
        val previous = assertNotNull(route.option())
        val token = assertNotNull(next.token)
        val interval = routes.interval
        placed.value = null
        settleChat()
        captureChat().recycle()
        settleChat()
        assertNull(next.token)
        assertSame(interval, routes.interval)
        val stale = fallback()
        assertFalse(previous.reply())
        placement = null
        global = null
        placed.value = next
        drawHeader(next)
        assertNotSame(interval, routes.interval)
        assertNotSame(token, next.token)
        assertFalse(previous.reply())
        assertFalse(stale())
        assertTrue(routes.textOptions(routes.thread).single().reply())
        assertEquals(listOf(MESSAGE), quotes)
    }

    private fun ComposeView.fallback(): () -> Boolean {
        assertNull(route.option())
        assertTrue(assertNotNull(direct)())
        val owner = mediaNodes(true).single { SemanticsActions.CustomActions in it.config }
        return owner.config[SemanticsActions.CustomActions].single().action
    }

    private fun ComposeView.drawHeader(press: PressBounds) {
        settleChat()
        captureChat().recycle()
        assertTrue(routes.owns(press, routes.interval))
        assertSame(assertNotNull(placement), press.exposed)
        assertEquals(Rect(Offset.Zero, Size(TARGET.toFloat(), TARGET.toFloat())), global)
        val current = assertNotNull(routes.token())
        assertSame(routes.interval, current.first)
        assertSame(press.token, current.second)
        settleChat()
        assertNull(direct)
        assertNotNull(route.option())
    }
}
