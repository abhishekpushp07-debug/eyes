package studio.surfaces

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.surfaces.compare.CompareImages
import studio.surfaces.compare.CompareLabels
import studio.surfaces.compare.CompareState
import studio.surfaces.compare.ImagePoint
import studio.surfaces.compare.SharedTransform
import studio.surfaces.compare.Wipe
import studio.surfaces.compare.compareSurface
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class CompareStateTest {
    @Test
    fun sixtyMountedDividerChangesRedrawOppositePixelsWithoutRecomposition() {
        val transform = SharedTransform(RIGHT, ImagePoint(LEFT, LEFT))
        val images = CompareImages(layer(Color.RED), layer(Color.BLUE), mutableStateOf(transform), mutableStateOf(null))
        val labels = CompareLabels("Wipe", "Hold", "Before", "Both")
        var compositions = NO_COMPOSITIONS
        val existing = Recomposer.runningRecomposers.value
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            view.setContent {
                StudioTheme(dark = false, reduceMotion = true) {
                    SideEffect { compositions++ }
                    images.compareSurface(labels, Studio.type.body.copy(color = Studio.colors.onSurfaceHigh), {})
                }
            }
            val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            repeat(PAIR) { view.settle(canvas) }
            val root = view.getChildAt(FIRST) as RootForTest
            // Finish initial semantics attachment and measure the real control on both sides first.
            root.moveTo(PAN)
            view.settle(canvas)
            root.moveTo(RIGHT - PAN)
            view.settle(canvas)
            assertEquals(Color.RED, bitmap.getPixel(WIDTH / PAIR, WIDTH / PAIR))
            val recomposer = (Recomposer.runningRecomposers.value - existing).single()
            val before = recomposer.changeCount
            val mounts = compositions
            check(mounts > NO_COMPOSITIONS)
            repeat(MOVES) { index ->
                val left = index % PAIR == FIRST
                root.moveTo(if (left) PAN else RIGHT - PAN)
                view.settle(canvas)
                assertEquals(if (left) Color.BLUE else Color.RED, bitmap.getPixel(WIDTH / PAIR, WIDTH / PAIR))
            }
            assertEquals(mounts, compositions)
            assertEquals(before, recomposer.changeCount)
        }
    }

    private fun RootForTest.moveTo(fraction: Float) {
        val nodes = semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
        val move = nodes.mapNotNull { it.config.getOrNull(SemanticsActions.SetProgress)?.action }.single()
        check(move(fraction))
    }

    private fun layer(color: Int) =
        Bitmap.createBitmap(WIDTH, WIDTH, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }.asImageBitmap()

    private fun ComposeView.settle(canvas: Canvas) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(FRAME_MS))
        measure(
            MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
        )
        layout(FIRST, FIRST, WIDTH, HEIGHT)
        (getChildAt(FIRST) as RootForTest).measureAndLayoutForTest()
        draw(canvas)
    }

    @Test
    fun wipeClampsAndTemporaryHoldDoesNotMoveTheDivider() {
        val state = CompareState()
        state.move(-RIGHT)
        assertEquals(LEFT, state.divider)
        state.move(ZOOM)
        assertEquals(RIGHT, state.divider)
        repeat(MOVES) { state.move(it.toFloat() / MOVES) }
        val previous = state.divider
        state.holdingEarlier = true
        assertEquals(RIGHT, state.earlierClip)
        state.holdingEarlier = false
        assertEquals(previous, state.earlierClip)
    }

    /** He goes back to the talk and opens the pictures again: the edge and the switch are as he left them, and no finger is down. */
    @Test
    fun theEdgeAndTheSwitchComeBackAndAFingerDoesNot() {
        val wipe = Wipe(PAN)
        wipe.press()
        assertTrue(wipe.held)
        assertFalse(wipe.again().held)
        wipe.release()
        wipe.switch()
        val back = wipe.again()
        assertEquals(PAN, back.fraction)
        assertTrue(back.held)
        back.switch()
        assertFalse(back.again().held)
    }

    /** Whoever shows the earlier picture by a switch and then holds the word lets go of both, as ever. */
    @Test
    fun aFingerThatLetsGoShowsBothAgain() {
        val wipe = Wipe(initialHold = true)
        wipe.press()
        wipe.release()
        assertFalse(wipe.held)
    }

    @Suppress("UNCHECKED_CAST") // The registry hands back what it was given.
    private fun Wipe.again(): Wipe {
        val saver = Wipe.Saver as Saver<Wipe, Any>
        val kept = checkNotNull(with(saver) { SaverScope { true }.save(this@again) })
        return checkNotNull(saver.restore(kept))
    }

    @Test
    fun sharedTransformPreservesTheRingAndRejectsOutOfBoundsTaps() {
        val transform = SharedTransform(ZOOM, ImagePoint(PAN, -PAN))
        val point = ImagePoint(PAN, PAN)
        assertEquals(point, transform.image(transform.screen(point)))
        assertNull(transform.image(ImagePoint(-ZOOM, RIGHT)))
    }

    private companion object {
        const val WIDTH = 240
        const val HEIGHT = 360
        const val PAIR = 2
        const val FIRST = 0
        const val FRAME_MS = 32L
        const val NO_COMPOSITIONS = 0
        const val MOVES = 60
        const val LEFT = 0f
        const val RIGHT = 1f
        const val ZOOM = 2f
        const val PAN = 0.25f
    }
}
