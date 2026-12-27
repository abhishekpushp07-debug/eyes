package studio.apps.chat

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.offset
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.EvidenceAnchors
import studio.ui.phone.plugin.LocalEvidenceAnchors
import studio.ui.phone.plugin.PhotoSlot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

// Fixed history height isolates a change of origin from scrolling or remeasuring the list.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class EdgePlacementTest {
    private val fixture = MediaSessionFixture()
    private val anchors = EvidenceAnchors()
    private val shift = mutableStateOf(IntOffset.Zero)
    private val photo = 15

    private enum class Move { DOWN, ROUND_TRIP, CLIPPED, SWIPE }

    @Test
    fun tapRevealsTheClippedPhotoAtTheNewOrigin() = checkPlacement(Move.DOWN)

    @Test
    fun returningToTheSameOriginDoesNotReviveTheOldAction() = checkPlacement(Move.ROUND_TRIP)

    @Test
    fun bothTheButtonAndTheRevealedPhotoFitInsideTheRoot() = checkPlacement(Move.CLIPPED)

    @Test
    fun swipingTheClippedPhotoRetiresItsCornerUntilCancel() = checkPlacement(Move.SWIPE)

    private fun passage(): EpisodePack {
        val contacts = fixture.cast.contacts
        val me = contacts.single { it.kind == ContactKind.ME }.id
        val peer = contacts.single { it.id != me }.id
        val ops =
            buildList {
                add(Op.Enter(fixture.context))
                repeat(36) {
                    val body = if (it + 1 == photo) Body.Media("photo") else Body.Text("Note $it")
                    add(Op.Say(peer, body))
                }
                add(Op.Say(me, Body.Text("Ready")))
                add(Op.Lock("Finished", true))
            }
        val image = AssetRef("landscape", "image", true, "4:3", op = photo)
        return EpisodePack(fixture.pack.header, ops).withAssets(false, listOf(image)).withHashes()
    }

    private fun checkPlacement(move: Move) {
        val pack = passage()
        fixture.playing(pack).use { time ->
            val chat = TimelinePassage(fixture, time, pack)
            chat.session.intent(Intent.SetPace(Pace.INSTANT))
            chat.open()
            chat.until { it.director.ready?.text == "Ready" }
            chat.readThrough(chat.items.size)
            val before = chat.session.state.value
            val images =
                object : PhotoSlot by SessionPhotosTest.RecordingImages() {
                    override fun thumbnailSize(bounds: IntSize): IntSize = bounds
                }
            val graph = InstalledChat(chat.session, fixture.title, pack, images)
            graph.host.use { host ->
                mount(graph) {
                    val label = host.lex.text(LexKeys.MEDIA_SHOW_IN_CHAT)
                    val source = positionPhoto()
                    if (move == Move.SWIPE) {
                        cancelSwipe(label, source)
                        val dismiss = host.lex.text(LexKeys.LIVE_QUOTE_DISMISS)
                        assertFalse(chatNodes().any { it.chatLabel() == dismiss })
                    } else {
                        moveHost(label, source, move)
                    }
                    pressCorner(label, source, move)
                }
            }
            val after = chat.session.state.value
            assertEquals(before.director.focus, after.director.focus)
            assertEquals(before.readThrough, after.readThrough)
            assertEquals(before.viewState.readThrough, after.viewState.readThrough)
            assertEquals(before.committedInputs, after.committedInputs)
            assertEquals(before.playback, after.playback)
        }
    }

    private fun mount(
        graph: InstalledChat,
        inspect: ComposeView.() -> Unit,
    ) {
        val plugin = ChatPlugins.forTitle(fixture.title).single { it.kind == "chat" }
        val app =
            fixture.cast.threads
                .single()
                .host
        val route = AppRoute(app, fixture.thread)
        withConversation(ChatViewport(412, 915, 1.3f), {
            StudioTheme(reduceMotion = true) {
                CompositionLocalProvider(
                    LocalEvidenceAnchors provides anchors,
                    LocalStudioLexicon provides graph.host.lex,
                ) {
                    Layout(
                        content = { Box(Modifier.fillMaxSize()) { plugin.Screen(route, graph.host) } },
                        modifier = Modifier.fillMaxSize(),
                    ) { children, constraints ->
                        val page = children.single().measure(constraints.offset(vertical = -221))
                        layout(412, 915) { page.place(IntOffset(0, 130) + shift.value) }
                    }
                }
            }
        }, inspect)
    }

    private fun ComposeView.positionPhoto(): LayoutCoordinates {
        settleChat(30)
        assertTrue(checkNotNull(timelineNode().config[SemanticsActions.ScrollToIndex].action)(16))
        settleChat(36)
        val source = assertNotNull(anchors.source(fixture.thread, photo))
        val history = timelineNode().boundsInRoot
        val scroll = checkNotNull(timelineNode().config[SemanticsActions.ScrollBy].action)
        assertTrue(scroll(0f, history.top + 22f - source.boundsInRoot().bottom))
        settleChat(40)
        assertEquals(22f, source.boundsInRoot().height)
        return source
    }

    private fun ComposeView.cancelSwipe(
        label: String,
        source: LayoutCoordinates,
    ) {
        val history = timelineNode().boundsInRoot
        val slice = source.boundsInRoot()
        val button = corner(label)
        val old = checkNotNull(button.config[SemanticsActions.OnClick].action)
        val hit = button.touchBoundsInRoot
        assertEquals(61f, hit.left - slice.right)
        val checkLower = trackLowerCorner(label, history.bottom)
        val down = SystemClock.uptimeMillis()
        val start = slice.center

        touch(down, MotionEvent.ACTION_DOWN, start)
        settleChat(1)
        for (dx in listOf(61f, 62f, 72f)) {
            touch(down, MotionEvent.ACTION_MOVE, start + Offset(dx, 0f))
            assertFalse(old(), "Old corner accepted a press before the first frame at $dx px")
            repeat(3) {
                settleChat(1)
                assertEquals(history, timelineNode().boundsInRoot)
                assertEquals(slice.translate(dx, 0f), source.boundsInRoot())
                assertTrue(corners(label).isEmpty(), "Corner still present at $dx px")
                assertFalse(old())
                checkLower()
            }
        }
        touch(down, MotionEvent.ACTION_CANCEL, start + Offset(72f, 0f))
        settleChat(12)
        assertEquals(history, timelineNode().boundsInRoot)
        assertEquals(slice, source.boundsInRoot())
        assertEquals(hit, corner(label).touchBoundsInRoot)
        assertFalse(old())
        checkLower()
    }

    private fun ComposeView.trackLowerCorner(
        label: String,
        bottom: Float,
    ): () -> Unit {
        fun lower() =
            chatNodes().single {
                it.layoutInfo.isPlaced && it.chatLabel() == label && it.boundsInRoot.bottom == bottom
            }

        val initial = lower()
        val id = initial.id
        val press = checkNotNull(initial.config[SemanticsActions.OnClick].action)
        return {
            val current = lower()
            assertEquals(id, current.id)
            assertSame(press, current.config[SemanticsActions.OnClick].action)
        }
    }

    private fun ComposeView.touch(
        down: Long,
        action: Int,
        at: Offset,
    ) {
        val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, at.x, at.y, 0)
        try {
            assertTrue(dispatchTouchEvent(event) || action == MotionEvent.ACTION_CANCEL)
        } finally {
            event.recycle()
        }
    }

    private fun ComposeView.moveHost(
        label: String,
        source: LayoutCoordinates,
        move: Move,
    ) {
        val history = timelineNode().boundsInRoot
        val slice = source.boundsInRoot()
        val old = checkNotNull(corner(label).config[SemanticsActions.OnClick].action)
        // This parent does not clip. Compose can report a full target outside the physical root.
        val delta =
            if (move == Move.CLIPPED) {
                IntOffset(width - history.right.toInt() + 29, -history.top.toInt() - 19)
            } else {
                IntOffset(0, 64)
            }
        shift.value = delta
        settleChat(1)
        assertEquals(history.translate(delta.x.toFloat(), delta.y.toFloat()), timelineNode().boundsInRoot)
        assertEquals(slice.translate(delta.x.toFloat(), delta.y.toFloat()), source.boundsInRoot())
        assertFalse(old())
        if (move == Move.ROUND_TRIP) {
            shift.value = IntOffset.Zero
            settleChat(12)
            assertEquals(slice, source.boundsInRoot())
            assertFalse(old())
        }
    }

    private fun ComposeView.pressCorner(
        label: String,
        source: LayoutCoordinates,
        move: Move,
    ) {
        val root = Rect(0f, 0f, width.toFloat(), height.toFloat())
        if (move == Move.CLIPPED) assertEquals(3f, source.boundsInRoot().intersect(root).height)
        val button = corner(label)
        val hit = button.touchBoundsInRoot
        assertEquals(button.boundsInRoot, hit)
        assertEquals(hit, hit.intersect(root))
        assertTrue(hit.width >= 48f && hit.height >= 48f && !hit.overlaps(source.boundsInRoot()))
        val press = checkNotNull(button.config[SemanticsActions.OnClick].action)
        if (move == Move.ROUND_TRIP) assertTrue(press()) else TimelineFinger(this, hit.center).lift()
        settleChat(36)
        assertEquals(209f, source.boundsInRoot().intersect(root).height)
        assertFalse(press())
    }

    private fun ComposeView.corner(label: String) = corners(label).single()

    private fun ComposeView.corners(label: String) =
        chatNodes().filter {
            it.layoutInfo.isPlaced &&
                it.chatLabel() == label &&
                it.boundsInRoot.top == timelineNode().boundsInRoot.top.coerceAtLeast(0f)
        }
}
