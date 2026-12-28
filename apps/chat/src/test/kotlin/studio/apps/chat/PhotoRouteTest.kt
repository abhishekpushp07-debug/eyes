package studio.apps.chat

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.gesture.SwipeReply
import studio.apps.chat.gesture.SwipeTarget
import studio.apps.chat.gesture.replyBubble
import studio.apps.chat.media.PhotoActions
import studio.apps.chat.media.PhotoBubble
import studio.apps.chat.media.photoBubbleView
import studio.apps.chat.timeline.LocalPhotoRoute
import studio.apps.chat.timeline.PhotoRoute
import studio.apps.chat.timeline.PhotoRoutes
import studio.kernel.ThreadId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Visible heights in a synthetic mdpi message.
internal class PhotoRouteTest {
    @Test
    fun clippedActionsMoveToMoreAndOnlyFreshOnesReturn() {
        val row = RoutedPhoto()
        withConversation(ChatViewport(scale = 1.3f), content = { row.show() }) { view ->
            val original = view.mediaNodes(true).single { SemanticsActions.OnLongClick in it.config }
            val actions = original.actions()
            val parent = view.mediaNodes(true).single { SemanticsActions.CustomActions in it.config }
            val reply = parent.config[SemanticsActions.CustomActions].single().action
            val finger = TimelineFinger(view, Offset(100f, 15f))
            row.height = 22
            view.settleChat(40)
            finger.lift()
            assertTrue(row.hits.isEmpty())
            val nodes = view.mediaNodes(true)
            assertEquals(22f, nodes.single { it.id == original.id }.boundsInRoot.height)
            assertTrue("Photo" in view.mediaLabels(true))
            assertTrue(nodes.none { SemanticsActions.CustomActions in it.config })
            assertTrue(
                nodes.none { SemanticsActions.OnLongClick in it.config || SemanticsActions.OnClick in it.config },
            )
            val menu = row.routes.options(row.thread).single()
            assertTrue(menu.reply() && menu.open() && menu.select())
            assertEquals(listOf("reply", "open", "hold"), row.hits)
            for (height in listOf(47, 48, 49, 47)) {
                row.height = height
                view.settleChat()
                val current = view.mediaNodes(true)
                assertEquals(height >= 48, current.any { SemanticsActions.CustomActions in it.config })
                assertEquals(height >= 48, current.any { SemanticsActions.OnLongClick in it.config })
                assertEquals(height >= 48, current.any { SemanticsActions.OnClick in it.config })
                assertEquals(height < 48, row.routes.options(row.thread).isNotEmpty())
                assertEquals(false to false, actions())
                assertTrue(!reply())
            }
            assertTrue(!menu.reply() && !menu.open() && !menu.select())
            assertEquals(3, row.hits.size)
        }
    }

    @Test
    fun childClippingAndHeaderAvailabilityAreIndependent() {
        val row = RoutedPhoto()
        withConversation(content = { row.show() }) { view ->
            row.childOffset = -8
            view.settleChat()
            val nodes = view.mediaNodes(true)
            assertTrue(
                nodes.none { SemanticsActions.OnLongClick in it.config || SemanticsActions.OnClick in it.config },
            )
            val parent = nodes.single { SemanticsActions.CustomActions in it.config }
            assertTrue(parent.config[SemanticsActions.CustomActions].single().action())
            val old = row.routes.options(row.thread).single()
            // The child stays short while only its parent loses and recovers the last few pixels.
            row.height = 45
            view.settleChat()
            assertTrue(row.routes.options(row.thread).isNotEmpty())
            row.height = 53
            view.settleChat()
            assertTrue(!old.reply() && !old.open() && !old.select())
            val beforeHeader = row.routes.options(row.thread).single()
            row.header = 47
            view.settleChat()
            assertTrue(row.routes.options(row.thread).isEmpty())
            val picture = view.mediaNodes(true).single { SemanticsActions.OnLongClick in it.config }
            assertEquals(45f, picture.boundsInRoot.height)
            val direct = picture.actions()
            assertEquals(true to true, direct())
            row.header = 48
            view.settleChat()
            assertEquals(false to false, direct())
            assertTrue(!beforeHeader.open())
            val fresh = row.routes.options(row.thread).single()
            assertTrue(fresh.open())
            assertEquals(listOf("reply", "open", "hold", "open"), row.hits)
        }
    }

    @Test
    fun moreAcceptsTheRoundedTargetButNotOnePixelLess() {
        val row = RoutedPhoto()
        row.height = 22
        withConversation(content = {
            // 168 dpi lays out 48 dp at 50 px and 47 dp at 49 px.
            CompositionLocalProvider(LocalDensity provides Density(1.05f)) { row.show() }
        }) { view ->
            val first = row.routes.options(row.thread).single()
            assertTrue(view.mediaNodes(true).none { SemanticsActions.OnLongClick in it.config })
            row.header = 47
            view.settleChat()
            assertTrue(row.routes.options(row.thread).isEmpty())
            row.header = 48
            view.settleChat()
            assertTrue(!first.open())
            val fresh = row.routes.options(row.thread).single()
            assertTrue(fresh.open())
            assertEquals(listOf("open"), row.hits)
        }
    }

    @Test
    fun aShortParentDoesNotTakeAwayTheFullPhoto() {
        val row = RoutedPhoto()
        row.height = 45
        row.childOffset = 8
        withConversation(content = { row.show() }) { view ->
            val nodes = view.mediaNodes(true)
            assertTrue(nodes.none { SemanticsActions.CustomActions in it.config })
            val child = nodes.single { SemanticsActions.OnLongClick in it.config }
            assertEquals(53f, child.boundsInRoot.height)
            assertEquals(true to true, child.actions()())
            assertTrue(
                row.routes
                    .options(row.thread)
                    .single()
                    .reply(),
            )
            assertEquals(listOf("open", "hold", "reply"), row.hits)
        }
    }

    @Test
    fun aShortSwipeStillCrossesTheCornerWithoutArmingReply() {
        val row = RoutedPhoto()
        withConversation(content = { row.show() }) { view ->
            val id = view.mediaNodes(true).single { SemanticsActions.OnLongClick in it.config }.id
            row.height = 22
            view.settleChat()
            val start = SystemClock.uptimeMillis()
            view.sample(start, MotionEvent.ACTION_DOWN, 0f)
            for (dx in listOf(61f, 62f, 72f)) {
                view.sample(start, MotionEvent.ACTION_MOVE, dx)
                val photo = view.mediaNodes(true).single { it.id == id }
                assertEquals(dx, photo.positionInRoot.x)
                assertTrue(row.hits.isEmpty())
            }
            view.sample(start, MotionEvent.ACTION_UP, 72f)
            view.settleChat(40)
            assertTrue(row.hits.isEmpty())
            row.height = 48
            view.settleChat()
            val fresh = SystemClock.uptimeMillis()
            view.sample(fresh, MotionEvent.ACTION_DOWN, 0f)
            view.sample(fresh, MotionEvent.ACTION_MOVE, 72f)
            view.sample(fresh, MotionEvent.ACTION_UP, 72f)
            assertEquals(listOf("tick", "reply"), row.hits)
        }
    }

    @Test
    fun waitingForFocusCannotClaimOrQueueAReply() {
        val row = RoutedPhoto()
        row.height = 22
        row.allowed = false
        withConversation(content = { row.show() }) { view ->
            val parent = view.mediaNodes(true).single { SemanticsActions.CustomActions in it.config }
            assertTrue(parent.layoutInfo.isPlaced)
            assertEquals(22f, parent.boundsInWindow.height)
            val saved = parent.config[SemanticsActions.CustomActions].single()
            assertEquals("Reply", saved.label)
            val pending = row.routes.options(row.thread).single()
            assertEquals("Photo", pending.description)
            assertTrue(!pending.canReply && !pending.reply() && !saved.action())
            assertTrue(pending.open() && pending.select())
            row.header = 47
            view.settleChat()
            assertTrue(row.routes.options(row.thread).isEmpty())
            val fallback = view.mediaNodes(true).single { SemanticsActions.OnLongClick in it.config }.actions()
            val locked = view.mediaNodes(true).single { SemanticsActions.CustomActions in it.config }
            val retained = locked.config[SemanticsActions.CustomActions].single()
            assertEquals("Reply", retained.label)
            assertTrue(!retained.action() && !pending.open() && !pending.select())
            assertEquals(true to true, fallback())
            row.header = 48
            view.settleChat()
            assertEquals(false to false, fallback())
            val restored = row.routes.options(row.thread).single()
            assertTrue(!restored.canReply && !restored.reply())
            row.allowed = true
            view.settleChat()
            assertTrue(listOf(saved.action, retained.action, pending.reply, restored.reply).none { it() })
            assertTrue(view.mediaNodes(true).none { SemanticsActions.CustomActions in it.config })
            assertEquals(listOf("open", "hold", "open", "hold"), row.hits)
            val fresh = row.routes.options(row.thread).single()
            assertTrue(fresh.canReply && fresh.reply())
            row.allowed = false
            assertTrue(!fresh.reply())
            assertEquals(listOf("open", "hold", "open", "hold", "reply"), row.hits)
        }
    }

    private fun ComposeView.sample(
        start: Long,
        action: Int,
        dx: Float,
    ) {
        val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, 70f + dx, 10f, 0)
        try {
            assertTrue(dispatchTouchEvent(event))
        } finally {
            event.recycle()
        }
        settleChat(3)
    }

    private class RoutedPhoto {
        val thread = ThreadId("test")
        val routes = PhotoRoutes(thread) { true }
        val hits = mutableListOf<String>()
        var height by mutableIntStateOf(53)
        var childOffset by mutableIntStateOf(0)
        var header by mutableIntStateOf(48)
        var allowed by mutableStateOf(true)
        private val more = PressBounds(mutableStateOf(null))
        private val route = PhotoRoute(routes, 7) { allowed }
        private val actions = PhotoActions({ hits += "open" }, { hits += "hold" }, description = "Photo")
        private val swipe = SwipeTarget(SwipeReply(false, { hits += "tick" }, { hits += "reply" }), false) { false }

        @Composable
        fun show() {
            Box(Modifier.fillMaxSize().clipToBounds()) {
                Box(routes.more(Modifier.offset(x = 280.dp).size(48.dp, header.dp), more))
                withMessageActions({ true }) {
                    Box(Modifier.offset { IntOffset(0, height - 53) }.messageBounds()) {
                        CompositionLocalProvider(LocalPhotoRoute provides route) {
                            swipe.replyBubble("Reply", false, {}) { picture() }
                        }
                    }
                }
            }
        }

        @Composable
        private fun picture() {
            Box(Modifier.offset { IntOffset(0, childOffset) }) {
                photoBubbleView(PhotoBubble("12.30", false), DpSize(240.dp, 53.dp), actions) {
                    Box(Modifier.fillMaxSize())
                }
            }
        }
    }

    private fun SemanticsNode.actions(): () -> Pair<Boolean, Boolean> {
        val open = checkNotNull(config[SemanticsActions.OnClick].action)
        val select = checkNotNull(config[SemanticsActions.OnLongClick].action)
        return { open() to select() }
    }
}
