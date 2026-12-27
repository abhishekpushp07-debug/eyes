package studio.apps.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.apps.chat.media.LocalViewerCoverage
import studio.apps.chat.media.PhotoActions
import studio.apps.chat.media.PhotoBubble
import studio.apps.chat.media.PhotoOverlayState
import studio.apps.chat.media.ViewerActions
import studio.apps.chat.media.ViewerCoverage
import studio.apps.chat.media.ViewerDetails
import studio.apps.chat.media.ZoomState
import studio.apps.chat.media.photoBubbleView
import studio.apps.chat.media.photoOverlay
import studio.apps.chat.media.photoViewer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Suppress("MagicNumber") // Pixel coordinates and frame counts are gesture fixtures.
class PhotoCompositionTest {
    @Test
    fun onlyTheLastViewerUncoversTheActiveConversation() {
        val first = ViewerCoverage()
        val second = ViewerCoverage()
        val owner = mutableStateOf(first)
        val count = mutableIntStateOf(2)
        withConversation(content = {
            CompositionLocalProvider(LocalViewerCoverage provides owner.value) {
                repeat(count.intValue) { LocalViewerCoverage.current?.cover() }
            }
        }) { view ->
            assertTrue(first.open)
            count.intValue = 1
            view.layoutChat()
            assertTrue(first.open)
            owner.value = second
            view.layoutChat()
            assertFalse(first.open)
            assertTrue(second.open)
            count.intValue = 0
            view.layoutChat()
            assertFalse(second.open)
        }
    }

    @Test
    fun nativeViewerGestureMutatesTheLayerWithoutComposingItsImage() {
        val state = ZoomState(IntSize(640, 480), IntSize(360, 640))
        val actions = ViewerActions({}, {})
        var draws = 0
        withConversation(content = {
            photoViewer(state, ViewerDetails("A", "12.30", "64 × 48"), actions, showInfo = true) {
                SideEffect { draws++ }
                Box(Modifier.fillMaxSize().background(Color.Blue))
            }
        }) { view ->
            assertTrue("64 × 48" in view.mediaLabels())
            val initial = draws
            repeat(120) {
                state.onGesture(Offset(180f, 320f), Offset.Zero, 1.01f)
                view.settleChat(1)
            }
            state.finish(state.settle(Velocity.Zero))
            view.captureChat()
            assertEquals(3f, state.layer.scale)
            assertEquals(initial, draws)
            state.doubleTap(Offset(100f, 200f))
            assertEquals(1f, state.layer.scale)
        }
    }

    @Test
    fun aNewInsetCannotOpenOrSelectTheCoveredPartOfAPhoto() {
        val inset = mutableIntStateOf(0)
        var opens = 0
        var holds = 0
        val actions = PhotoActions({ opens++ }, { holds++ })
        withConversation(content = {
            Box(Modifier.fillMaxSize()) {
                val viewport =
                    Modifier
                        .size(279.dp, 92.dp)
                        .padding(top = inset.intValue.dp)
                        .clipToBounds()
                        .wrapContentSize(Alignment.BottomStart, unbounded = true)
                Box(viewport) {
                    photoBubbleView(PhotoBubble("12.30", false), DpSize(279.dp, 209.dp), actions) {
                        Box(Modifier.fillMaxSize())
                    }
                }
            }
        }) { view ->
            for (hold in listOf(false, true)) {
                view.pressAcrossInset(inset, 11f, hold)
                assertEquals(0, opens)
                assertEquals(0, holds)
            }
            // The new edge is y64. Within touch slop, keep both ends on the visible side.
            view.pressAcrossInset(inset, 63f, false, 2f)
            view.pressAcrossInset(inset, 65f, false, -2f)
            assertEquals(0, opens)
            view.pressAcrossInset(inset, 73f, false)
            assertEquals(1, opens)
            view.pressAcrossInset(inset, 73f, true)
            assertEquals(1, holds)
            assertEquals(1, opens)
        }
    }

    private fun ComposeView.pressAcrossInset(
        inset: MutableIntState,
        y: Float,
        hold: Boolean,
        move: Float = 0f,
    ) {
        inset.intValue = 0
        layoutChat()
        val before = mediaNodes().single { SemanticsActions.OnLongClick in it.config }
        assertEquals(92f, before.boundsInRoot.height)
        val finger = TimelineFinger(this, Offset(139f, y))
        inset.intValue = 64
        layoutChat()
        val after = mediaNodes().single { SemanticsActions.OnLongClick in it.config }
        assertEquals(before.id, after.id)
        assertEquals(64f, after.boundsInRoot.top)
        assertEquals(28f, after.boundsInRoot.height)
        if (move != 0f) finger.moveBy(move)
        if (hold) settleChat(40)
        finger.lift()
        settleChat()
    }

    @Test
    fun sharedOriginComesFromTheTranslatedImageAtTapTime() {
        val shift = mutableFloatStateOf(0f)
        val top = mutableListOf<Float>()
        val actions = PhotoActions({ top += it.top }, {})
        withConversation(content = {
            Box(Modifier.graphicsLayer { translationY = shift.floatValue }) {
                photoBubbleView(PhotoBubble("12.30", false), DpSize(240.dp, 180.dp), actions) {
                    Box(Modifier.fillMaxSize())
                }
            }
        }) { view ->
            val click = view.mediaNodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.OnClick)?.action }
            assertTrue(click())
            shift.floatValue = 35f
            view.settleChat()
            assertTrue(click())
            assertEquals(35f, top.last() - top.first())
        }
    }

    @Test
    fun openingAndClosingASiblingOverlayLeavesTheBubbleComposedOnce() {
        val overlay = PhotoOverlayState()
        val actions = PhotoActions(overlay::open, {})
        val state = ZoomState(IntSize(640, 480), IntSize(360, 640))
        var calls = 0
        withConversation(content = {
            Box {
                photoBubbleView(PhotoBubble("12.30", false, "Caption", true), DpSize(240.dp, 180.dp), actions) {
                    SideEffect { calls++ }
                    Box(Modifier.fillMaxSize().background(Color.Blue))
                }
            }
            photoOverlay(overlay) { origin ->
                val close = ViewerActions(overlay::close, {})
                val detail = ViewerDetails("A", "12.30", "Info", origin)
                photoViewer(state, detail, close) { Box(Modifier.fillMaxSize()) }
            }
        }) { view ->
            assertTrue("Caption" in view.mediaLabels())
            val start = calls
            val click = view.mediaNodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.OnClick)?.action }
            assertTrue(click())
            view.layoutChat()
            assertTrue("Save as evidence" in view.mediaLabels())
            overlay.close()
            view.layoutChat()
            assertEquals(start, calls)
        }
    }
}
