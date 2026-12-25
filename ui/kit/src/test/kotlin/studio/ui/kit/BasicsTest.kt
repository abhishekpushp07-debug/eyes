package studio.ui.kit

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.ui.kit.components.Icon
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.kit.tokens.HapticSpec
import studio.ui.kit.tokens.Haptics
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class BasicsTest {
    @Test
    fun backIconKeepsItsIntrinsicSizeInsideTheMinimumTouchTarget() {
        var icon = IntSize.Zero
        var target = IntSize.Zero
        var density = ZERO.toFloat()
        assertKitTouchTargets(ONE) {
            density = LocalDensity.current.density
            Box {
                Pressable({}, Modifier.onSizeChanged { target = it }, description = "Back") {
                    Icon(Icons.Back, null, Modifier.onSizeChanged { icon = it })
                }
            }
        }
        val expectedIcon = (ICON * density).toInt()
        val expectedTarget = (TARGET * density).toInt()
        assertEquals(IntSize(expectedIcon, expectedIcon), icon)
        assertEquals(IntSize(expectedTarget, expectedTarget), target)
    }

    @Test
    fun gridPressDrawsOnTheFirstFrameAndYieldsToScrolling() {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            val grid = LazyGridState()
            var activations = ZERO
            var compositions = ZERO
            var placements = ZERO
            view.setContent {
                CompositionLocalProvider(LocalHapticPlayer provides { activations++ }) {
                    LazyVerticalGrid(GridCells.Fixed(ONE), state = grid, overscrollEffect = null) {
                        item(key = "cover", contentType = "cover") {
                            Pressable({ activations++ }, Modifier.height(COVER.dp), description = "Open title") {
                                SideEffect { compositions++ }
                                Box(Modifier.fillMaxSize().onPlaced { placements++ }.background(Color.White))
                            }
                        }
                    }
                }
            }
            view.layoutSquare()
            val rest = view.centerPixel()
            val placed = placements
            val start = SystemClock.uptimeMillis()
            view.touch(start, MotionEvent.ACTION_DOWN)
            frame()
            assertNotEquals(rest, view.centerPixel())
            assertEquals(ONE, compositions)
            assertEquals(placed, placements)
            view.touch(start, MotionEvent.ACTION_MOVE, DRAG)
            frame()
            view.touch(start, MotionEvent.ACTION_MOVE, END)
            frame()
            assertTrue(grid.firstVisibleItemScrollOffset > ZERO)
            assertEquals(rest, view.centerPixel())
            view.touch(start, MotionEvent.ACTION_UP, END)
            frame()
            assertEquals(ZERO, activations)
        }
    }

    @Test
    fun touchFeedbackNeverRecomposesTheLabelAndClicksOnlyOnRelease() {
        verifyPress(true)
        verifyPress(false)
    }

    @Test
    fun themedClicksUseTheSamePressEvenBeforeTheGridSendsAnInteraction() {
        verifyThemedControl { click -> Modifier.clickable(onClick = click) }
        verifyThemedControl { click -> Modifier.combinedClickable(onClick = click) }
        verifyThemedControl { click -> Modifier.selectable(false, onClick = click) }
    }

    @Test
    fun disabledThemedClicksNeverRespond() {
        verifyThemedControl(false) { click -> Modifier.clickable(enabled = false, onClick = click) }
    }

    @Test
    fun aCombinedLongActionDoesNotTickAgainOnRelease() {
        var held = false
        verifyThemedControl(hold = true) { click ->
            Modifier.combinedClickable(onClick = click, onLongClick = { held = true })
        }
        assertTrue(held)
    }

    private fun verifyThemedControl(
        enabled: Boolean = true,
        hold: Boolean = false,
        modifier: (() -> Unit) -> Modifier,
    ) {
        val feedback = mutableListOf<HapticSpec>()
        var clicks = ZERO
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            view.setContent {
                StudioTheme {
                    CompositionLocalProvider(LocalHapticPlayer provides { feedback.add(it) }) {
                        LazyVerticalGrid(GridCells.Fixed(ONE), overscrollEffect = null) {
                            item(key = "row", contentType = "row") {
                                Box(modifier { clicks++ }.height(COVER.dp).background(Color.White))
                            }
                        }
                    }
                }
            }
            view.layoutSquare()
            val rest = view.centerPixel()
            val start = SystemClock.uptimeMillis()
            view.touch(start, MotionEvent.ACTION_DOWN)
            frame()
            if (enabled) assertNotEquals(rest, view.centerPixel()) else assertEquals(rest, view.centerPixel())
            assertTrue(feedback.isEmpty())
            val main = shadowOf(Looper.getMainLooper())
            if (hold) main.idleFor(Duration.ofMillis(LONG_PRESS))
            view.touch(start, MotionEvent.ACTION_UP)
            main.idleFor(Duration.ofMillis(HOLD))
            val tapped = enabled && !hold
            assertEquals(if (tapped) ONE else ZERO, clicks)
            assertEquals(if (tapped) listOf(Haptics.tick) else emptyList(), feedback)
            assertEquals(rest, view.centerPixel())
        }
    }

    private fun verifyPress(enabled: Boolean) {
        val feedback = mutableListOf<HapticSpec>()
        var compositions = ZERO
        var clicks = ZERO
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            view.setContent {
                StudioTheme {
                    CompositionLocalProvider(LocalHapticPlayer provides { feedback.add(it) }) {
                        Pressable(onClick = { clicks++ }, enabled = enabled) {
                            SideEffect { compositions++ }
                            Text("Open")
                        }
                    }
                }
            }
            val main = shadowOf(Looper.getMainLooper())
            view.layoutSquare()
            val start = SystemClock.uptimeMillis()
            view.touch(start, MotionEvent.ACTION_DOWN)
            main.idleFor(Duration.ofMillis(HOLD))
            assertEquals(ONE, compositions)
            assertEquals(ZERO, clicks)
            assertTrue(feedback.isEmpty())
            view.touch(start, MotionEvent.ACTION_UP)
            main.idleFor(Duration.ofMillis(HOLD))
            assertEquals(ONE, compositions)
            assertEquals(if (enabled) ONE else ZERO, clicks)
            assertEquals(if (enabled) listOf(Haptics.tick) else emptyList(), feedback)
        }
    }

    private fun ComposeView.layoutSquare() {
        shadowOf(Looper.getMainLooper()).idle()
        val bound = MeasureSpec.makeMeasureSpec(SIDE, MeasureSpec.EXACTLY)
        measure(bound, bound)
        layout(ZERO, ZERO, SIDE, SIDE)
    }

    private fun frame() {
        Snapshot.sendApplyNotifications()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(FRAME_MS))
    }

    private fun ComposeView.centerPixel(): Int {
        val image = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        draw(Canvas(image))
        return image.getPixel(CENTER.toInt(), CENTER.toInt())
    }

    private fun ComposeView.touch(
        start: Long,
        action: Int,
        y: Float = CENTER,
    ) {
        val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, CENTER, y, ZERO)
        try {
            dispatchTouchEvent(event)
        } finally {
            event.recycle()
        }
    }

    private companion object {
        const val ICON = 24
        const val TARGET = 48
        const val ZERO = 0
        const val ONE = 1
        const val SIDE = 240
        const val CENTER = 120f
        const val COVER = 480
        const val DRAG = 60f
        const val END = 20f
        const val FRAME_MS = 16L
        const val HOLD = 160L
        const val LONG_PRESS = 750L
    }
}
