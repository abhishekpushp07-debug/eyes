package studio.apps.chat

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.AlbumKind
import studio.apps.chat.media.LocalPhotoAtRest
import studio.apps.chat.media.OpenedAlbum
import studio.apps.chat.media.PhotoBounds
import studio.apps.chat.media.PhotoPlace
import studio.apps.chat.media.ViewerActions
import studio.apps.chat.media.ViewerDetails
import studio.apps.chat.media.ZoomState
import studio.apps.chat.media.albumGrid
import studio.apps.chat.media.albumViewer
import studio.apps.chat.media.photoContent
import studio.apps.chat.media.photoViewer
import studio.apps.chat.media.photoWindow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Full-screen fixture, drag coordinates and virtual animation frames.
class PhotoAtRestTest {
    private val zoom = ZoomState(IntSize(640, 480), IntSize(360, 640))
    private val details = ViewerDetails("A", "12.30", "4:3", PhotoPlace(PhotoBounds(8f, 16f, 100f, 75f)))
    private var down = 0L

    @Test
    fun initialDialogProbeKeepsTheZoomWindowButRealResizesApply() {
        val owner = IntSize(412, 915)
        assertEquals(owner, IntSize(412, 916).photoWindow(owner))
        assertEquals(owner, owner.photoWindow(owner))
        for (size in listOf(IntSize(412, 914), IntSize(412, 930), IntSize(915, 412), IntSize(460, 916))) {
            assertEquals(size, size.photoWindow(owner))
        }
        assertEquals(owner, owner.photoWindow(IntSize.Zero))
    }

    @Test
    fun aSettledPhotoDoesNotFlyFromItsThumbnailAgainAfterResize() = resizePhoto(duringClose = false)

    @Test
    fun aResizeDuringCloseStillDeliversExactlyOneDismissal() = resizePhoto(duringClose = true)

    private fun album(
        count: Int,
        kind: AlbumKind,
    ) = OpenedAlbum(List(count) { ZoomState(IntSize(640, 480), IntSize(360, 640)) }, 0, kind)

    private fun resizePhoto(duringClose: Boolean) {
        val window = mutableStateOf(IntSize(360, 640))
        var closed = 0
        val controls = ViewerActions({ closed++ }, {})
        lateinit var image: LayoutCoordinates
        withConversation(content = {
            val size = window.value
            // A real dialog resize replaces the zoom geometry while the opened picture stays the same.
            val current = remember(size) { ZoomState(IntSize(640, 480), size) }
            Box(Modifier.requiredSize(size.width.dp, size.height.dp)) {
                photoViewer(current, details, controls) {
                    Box(Modifier.fillMaxSize().onPlaced { image = it })
                }
            }
        }) { view ->
            view.settleChat(45)
            assertEquals(360f, image.boundsInRoot().width, 1f)
            if (duringClose) {
                view.requestClose()
                view.settleChat(2)
                assertEquals(0, closed)
            }
            window.value = IntSize(360, 592)
            view.settleChat(2)
            view.mediaNodes() // Finish placement before sampling the transformed image.
            assertEquals(window.value, image.size)
            if (!duringClose) {
                assertEquals(360f, image.boundsInRoot().width, 1f)
                assertEquals(0, closed)
                view.requestClose()
            }
            view.settleChat(45)
            assertEquals(1, closed)
        }
    }

    @Test
    fun contactZoomAndClosingStopMotionWithoutRecomposingTheImage() {
        lateinit var idle: () -> Boolean
        var calls = 0
        var closed = false
        val actions = ViewerActions({ closed = true }, {})
        withConversation(content = {
            photoViewer(zoom, details, actions) {
                AlbumKind.PHOTO.photoContent {
                    val current = checkNotNull(LocalPhotoAtRest.current)
                    SideEffect {
                        idle = current
                        calls++
                    }
                    Box(Modifier.fillMaxSize())
                }
            }
        }) { view ->
            assertFalse(idle())
            view.settleChat(45)
            assertTrue(idle())
            val before = calls
            view.pressAndCancel(idle)
            zoom.doubleTap(Offset(180f, 320f))
            repeat(8) {
                zoom.onGesture(Offset(180f, 320f), Offset(4f, 8f), 1f)
                view.settleChat(1)
                assertFalse(idle())
            }
            zoom.doubleTap(Offset(180f, 320f))
            view.settleChat()
            assertTrue(idle())
            assertEquals(before, calls)
            view.requestClose()
            assertFalse(idle())
            view.settleChat(45)
            assertTrue(closed)
        }
        assertFalse(idle())
    }

    @Test
    fun aSwipeTransfersMotionOnlyToTheSettledPage() {
        val pages = mutableMapOf<Int, (() -> Boolean)?>()
        withConversation(content = {
            albumViewer(album(3, AlbumKind.PHOTO), {}) { page ->
                val current = LocalPhotoAtRest.current
                SideEffect { pages[page] = current }
                Box(Modifier.fillMaxSize())
            }
        }) { view ->
            val first = checkNotNull(pages[0])
            assertTrue(first())
            view.touch(MotionEvent.ACTION_DOWN, 300f)
            assertFalse(first())
            for (x in listOf(250f, 180f, 100f, 60f)) {
                view.touch(MotionEvent.ACTION_MOVE, x)
                assertTrue(pages.values.none { it?.invoke() == true })
            }
            view.touch(MotionEvent.ACTION_UP, 60f)
            assertTrue(pages.values.none { it?.invoke() == true })
            view.settleChat(75)
            view.layoutChat()
            assertFalse(first())
            assertEquals(setOf(1), pages.filterValues { it?.invoke() == true }.keys)
        }
        assertTrue(pages.values.none { it?.invoke() == true })
    }

    @Test
    fun thumbnailsScansScreenshotsAndComparisonOverlaysHaveNoMotionSource() {
        val single = ViewerActions({}, {})
        val comparison = ViewerActions({}, {}, onRegionTap = {})
        var draws = 0
        withConversation(content = {
            albumGrid(2, {}) {
                assertNull(LocalPhotoAtRest.current)
                SideEffect { draws++ }
            }
            for (kind in listOf(AlbumKind.SCAN, AlbumKind.SCREENSHOT)) {
                albumViewer(album(2, kind), {}) {
                    assertNull(LocalPhotoAtRest.current)
                    SideEffect { draws++ }
                }
                photoViewer(zoom, details, single) {
                    kind.photoContent {
                        assertNull(LocalPhotoAtRest.current)
                        SideEffect { draws++ }
                    }
                }
            }
            photoViewer(zoom, details, comparison) {
                assertNull(LocalPhotoAtRest.current)
                SideEffect { draws++ }
            }
        }) { view ->
            view.settleChat(45)
            assertTrue(draws >= 7)
        }
    }

    private fun ComposeView.pressAndCancel(idle: () -> Boolean) {
        // Both the image and the toolbar live under the dialog pointer root.
        for (y in listOf(320f, 64f)) {
            touch(MotionEvent.ACTION_DOWN, 180f, y)
            assertFalse(idle())
            touch(MotionEvent.ACTION_CANCEL, 180f, y)
            assertTrue(idle())
        }
    }

    private fun ComposeView.requestClose() {
        val close =
            mediaNodes(merged = true).single {
                it.config
                    .getOrNull(SemanticsProperties.ContentDescription)
                    ?.singleOrNull() == "Close"
            }
        assertTrue(checkNotNull(close.config.getOrNull(SemanticsActions.OnClick)?.action)())
    }

    private fun ComposeView.touch(
        action: Int,
        x: Float,
        y: Float = 320f,
    ) {
        if (action == MotionEvent.ACTION_DOWN) down = SystemClock.uptimeMillis()
        val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, y, 0)
        try {
            dispatchTouchEvent(event)
        } finally {
            event.recycle()
        }
        settleChat(1)
    }
}
