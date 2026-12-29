package studio.surfaces

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AssetId
import studio.script.model.Words
import studio.script.model.story.DarkSpan
import studio.script.model.story.FeedPicture
import studio.surfaces.WallSample.MINUTE
import studio.surfaces.WallSample.SECOND
import studio.surfaces.wall.WallPage
import studio.surfaces.wall.WallState
import studio.surfaces.wall.rememberWallLook
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@Suppress("MagicNumber") // Minutes and frames of an invented wall.
@OptIn(InternalComposeTracingApi::class)
internal class WallPageTest {
    private val frames = ViewFrames()
    private val state = WallState(WallSample.clock(FOUR))

    @Test
    fun aDragOverTenThousandPlacesComposesNothing() {
        val stills = CountingStills(WallSample.stills)
        val composed = Composed()
        frames.mount { view ->
            view.show(stills)
            val from = view.lane("Stairs").boundsInRoot.center
            view.touch(MotionEvent.ACTION_DOWN, from)
            view.touch(MotionEvent.ACTION_MOVE, from + Offset(SLOP, 0f))
            view.paint()
            val drawn = stills.asked
            val places = mutableSetOf<Long>()
            Composer.setTracer(composed)
            try {
                repeat(MOVES) { move ->
                    view.touch(MotionEvent.ACTION_MOVE, from + Offset(SLOP + move % WIDE * STEP, 0f))
                    places += state.place
                    if (move % PAINT == 0) view.paint()
                }
                assertTrue(places.size > MANY, "${places.size} places")
                assertTrue(
                    stills.asked >= drawn + MOVES / PAINT * FOUR,
                    "the pictures are drawn again: ${stills.asked}",
                )
                assertEquals(emptySet(), composed.names, "composed while dragging")
                view.touch(MotionEvent.ACTION_UP, from)
                state.bring(
                    state.clock.wall.feeds
                        .last(),
                )
                view.paint()
                assertTrue(
                    composed.names.any { "CameraLane" in it },
                    "a lane that changes is counted: ${composed.names}",
                )
            } finally {
                Composer.setTracer(null)
            }
        }
    }

    @Test
    fun aTouchBringsACameraToTheFrontAndLeavesTheTime() {
        state.go(404 * SECOND)
        frames.mount { view ->
            view.show(emptyMap())
            assertFalse(view.lane("Corridor").config[SemanticsProperties.Selected])
            val at = view.lane("Corridor").boundsInRoot.center
            view.touch(MotionEvent.ACTION_DOWN, at)
            view.touch(MotionEvent.ACTION_UP, at)
            assertTrue(view.lane("Corridor").config[SemanticsProperties.Selected])
        }
        assertEquals("corridor", state.front.id)
        assertEquals(404 * SECOND, state.place)
    }

    @Test
    fun theLineIsDrawnToAMovementAndLetsGoWithoutAJump() {
        val event = 250 * SECOND
        state.go(event - 40 * SECOND)
        var caught = 0
        var held = 0
        var last = state.place
        repeat(800) {
            if (state.drag(100.0, reach = 20.0 * SECOND)) caught++
            assertTrue(state.place >= last, "it never runs back")
            assertTrue(state.place - last <= 200, "from $last to ${state.place}")
            if (state.place == event) held++
            last = state.place
        }
        assertEquals(1, caught)
        assertTrue(held > 100, "$held steps on the beginning")
        assertTrue(abs(state.place - (event + 40 * SECOND)) <= SECOND, "${state.place}")
        assertFalse(state.drag(-1e9, 0.0))
        assertEquals(0, state.place)
    }

    @Test
    fun aSecondIsASecondWhileSomebodyMovesAndQuietIsRacedThrough() {
        state.go(401 * SECOND)
        state.toggle()
        repeat(100) { state.tick(16) }
        assertEquals(401 * SECOND + 1_600, state.place)
        state.go(427 * SECOND)
        var frames = 0
        while (state.place < 660 * SECOND) {
            state.tick(16)
            frames++
        }
        assertEquals(660 * SECOND, state.place)
        assertTrue(frames * 16 < 4_000, "${frames * 16} ms for four minutes")
        assertTrue(state.playing)
        state.go(state.clock.places.last - 5)
        state.tick(16)
        assertFalse(state.playing)
        state.toggle()
        assertEquals(0, state.place)
    }

    @Test
    fun oneStepIsOneFrameForwardAndBack() {
        state.go(401 * SECOND)
        repeat(30) { frame ->
            assertEquals(FeedPicture.Film(AssetId("yard-film"), frame), state.clock.picture(state.front, state.place))
            state.step(1)
        }
        repeat(31) { state.step(-1) }
        assertEquals(FeedPicture.Quiet, state.clock.picture(state.front, state.place))
        state.before()
        assertEquals(250 * SECOND, state.place)
        state.next()
        assertEquals(401 * SECOND, state.place)
    }

    @Test
    fun aCameraIsBlindOnlyWhereItIsDark() {
        val dark = WallState(WallSample.clock(FOUR, listOf(DarkSpan(8 * MINUTE, 9 * MINUTE, "Covered"))))
        assertEquals(emptyList(), dark.clock.wall.faults(WallSample.films))
        dark.go(8 * MINUTE)
        assertNull(dark.blind)
        dark.bring(dark.clock.wall.feeds[2])
        assertEquals(FeedPicture.Dark("Covered"), dark.blind)
        dark.go(9 * MINUTE)
        assertNull(dark.blind)
    }

    private fun ComposeView.show(stills: Map<AssetId, ImageBitmap>) {
        setContent {
            StudioTheme(reduceMotion = true) {
                CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                    WallPage("Which way?", state, rememberWallLook(stills))
                }
            }
        }
        paint()
    }

    private fun ComposeView.lane(name: String): SemanticsNode {
        frames.advance(FRAME)
        val root = getChildAt(0) as RootForTest
        root.measureAndLayoutForTest()
        return root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true).single {
            it.config.getOrNull(SemanticsProperties.Selected) != null && name in it.label
        }
    }

    private fun ComposeView.touch(
        action: Int,
        at: Offset,
    ) {
        val now = SystemClock.uptimeMillis()
        val event = MotionEvent.obtain(now, now, action, at.x, at.y, 0)
        dispatchTouchEvent(event)
        event.recycle()
    }

    private fun ComposeView.paint() {
        frames.advance(FRAME)
        draw(Canvas(paper))
    }

    /** The name of every composable that runs while this listens. */
    private class Composed : CompositionTracer {
        val names = mutableSetOf<String>()

        override fun isTraceInProgress() = true

        override fun traceEventStart(
            key: Int,
            dirty1: Int,
            dirty2: Int,
            info: String,
        ) {
            names += info
        }

        override fun traceEventEnd() = Unit
    }

    private class CountingStills(
        private val all: Map<AssetId, ImageBitmap>,
    ) : Map<AssetId, ImageBitmap> by all {
        var asked = 0

        override fun get(key: AssetId): ImageBitmap? {
            asked++
            return all[key]
        }
    }

    private companion object {
        val paper: Bitmap = Bitmap.createBitmap(360, 640, Bitmap.Config.ARGB_8888)
        const val FOUR = 4
        const val MOVES = 10_000
        const val PAINT = 100
        const val WIDE = 400
        const val MANY = 300
        const val SLOP = 30f
        const val STEP = 0.4f
        const val FRAME = 16L
    }
}
