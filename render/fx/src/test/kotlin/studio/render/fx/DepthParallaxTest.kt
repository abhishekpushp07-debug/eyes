package studio.render.fx

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Picture
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.render.fx.depth.DepthParallax
import studio.render.fx.depth.DepthParams
import studio.render.fx.depth.ImageSurface
import studio.render.fx.depth.LocalTilt
import studio.render.fx.depth.ParallaxInput
import studio.render.fx.depth.ParallaxPath
import studio.render.fx.depth.SOURCE
import studio.render.fx.depth.Tilt
import studio.ui.kit.effects.DeviceTier
import kotlin.math.hypot

internal class DepthParallaxTest {
    @Test
    fun offsetsAreBoundedForDiagonalTiltAndOnlyAffectDrawing() {
        val effect = DepthParallax(NEW, true, true)
        val input = ParallaxInput(ImageSurface.VIEWER, ONE, false, true)
        assertEquals(ParallaxPath.SHADER, effect.path(input))
        effect.update(effect.path(input), ZERO, ZERO, WIDTH, ONE)
        assertEquals(ZERO, effect.x)
        assertEquals(ZERO, effect.y)
        effect.update(effect.path(input), ONE, ONE, WIDTH, ONE)
        assertTrue(hypot(effect.x, effect.y) <= LIMIT)
        assertEquals(ONE, input.zoom)
        assertEquals(ParallaxPath.NONE, effect.path(input.copy(zoom = ZOOM)))
        assertEquals(ParallaxPath.NONE, effect.path(input.copy(gesture = true)))
        assertEquals(ParallaxPath.NONE, DepthParallax(NEW, false, true).path(input))
        val old = DepthParallax(OLD, true, true)
        assertEquals(ParallaxPath.SHIFT, old.path(input))
        old.update(old.path(input), ZOOM, ZERO, WIDTH, ONE)
        assertEquals(SHIFT, old.x)
    }

    private companion object {
        const val OLD = 31
        const val NEW = 33
        const val ONE = 1f
        const val ZERO = 0f
        const val ZOOM = 2f
        const val WIDTH = 1000f
        const val LIMIT = 12.0001f
        const val SHIFT = 6f
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class DepthParallaxPixelsTest {
    @Test
    fun foregroundMovesWithTheFallbackAndStaysWithinTheWidthLimit() {
        val fallback = DepthParallax(OLD, true, false)
        val full = DepthParallax(NEW, true, true)
        val source =
            RuntimeEnvironment
                .getApplication()
                .assets
                .open(SOURCE)
                .bufferedReader()
                .use { it.readText() }
        val shader = RuntimeShader(source)
        val image = bitmap(Color.BLACK)
        val white = Paint().apply { color = Color.WHITE }
        Canvas(image).drawRect(CENTER.toFloat(), ZERO, WIDTH.toFloat(), HEIGHT.toFloat(), white)
        shader.setInputShader("image", image.sample())
        for (name in listOf("size", "imageSize", "mapSize")) {
            shader.setFloatUniform(name, WIDTH.toFloat(), HEIGHT.toFloat())
        }
        shader.setFloatUniform("crop", ZERO)
        for (tilt in listOf(-ONE, ZERO, ONE)) {
            fallback.update(ParallaxPath.SHIFT, tilt, ZERO, WIDTH.toFloat(), ONE)
            full.update(ParallaxPath.SHADER, tilt, ZERO, WIDTH.toFloat(), ONE)
            shader.setFloatUniform("shift", full.x, full.y)
            val near = shader.displacement(Color.WHITE)
            assertEquals((tilt * MAX_PIXELS).toInt(), near)
            assertEquals(fallback.x.compareTo(ZERO), near.compareTo(START))
            assertEquals(START, shader.displacement(Color.BLACK))
        }
    }

    private fun bitmap(color: Int) =
        Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }

    private fun Bitmap.sample() = BitmapShader(this, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)

    private fun RuntimeShader.displacement(depth: Int): Int {
        setInputBuffer("depthMap", bitmap(depth).sample())
        val picture = Picture()
        val paint = Paint().apply { shader = this@displacement }
        picture.beginRecording(WIDTH, HEIGHT).drawPaint(paint)
        val row = picture.readback()
        return (START until WIDTH).first { x -> row.getPixel(x, HEIGHT / TWO) == Color.WHITE } - CENTER
    }

    private companion object {
        const val OLD = 31
        const val NEW = 33
        const val WIDTH = 2_000
        const val HEIGHT = 16
        const val TWO = 2
        const val CENTER = WIDTH / TWO
        const val MAX_PIXELS = 24
        const val START = 0
        const val ONE = 1f
        const val ZERO = 0f
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class DepthParallaxHitTest {
    @Test
    fun movingPixelsDoNotMoveTheClueCoordinates() {
        val bitmap = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
        val params = DepthParams(bitmap, bitmap, ImageSurface.VIEWER)
        val tilt = TestTilt()
        val registry = FxRegistry(ShaderCache({ error("no shader on API 31") }, {}))
        val shift = registry.modifier(Effects.DEPTH, params, Conditions(OLD, DeviceTier.STANDARD, MID, false))
        val hits = mutableListOf<Offset>()
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            view.setContent {
                CompositionLocalProvider(LocalTilt provides tilt) {
                    Box(shift.fillMaxSize().pointerInput(Unit) { detectTapGestures { hits += it } })
                }
            }
            val main = shadowOf(Looper.getMainLooper())
            main.idle()
            val bound = MeasureSpec.makeMeasureSpec(SIDE, MeasureSpec.EXACTLY)
            view.measure(bound, bound)
            view.layout(NONE, NONE, SIDE, SIDE)
            for (angle in listOf(Offset.Zero, Offset(MAX, MAX))) {
                tilt.angle = angle
                view.draw(Canvas(bitmap))
                assertEquals(angle, tilt.lastRead)
                view.tap()
                main.idle()
            }
            assertEquals(listOf(CLUE, CLUE), hits)
            view.disposeComposition()
            assertEquals(NONE, tilt.listeners)
        }
    }

    private class TestTilt : Tilt {
        var angle by mutableStateOf(Offset.Zero)
        var lastRead: Offset? = null
        var listeners = NONE

        override fun read() = angle.also { lastRead = it }

        override fun subscribe(): () -> Unit {
            listeners++
            return { listeners-- }
        }
    }

    private fun ComposeView.tap() {
        val start = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, CLUE.x, CLUE.y, NONE)
            try {
                dispatchTouchEvent(event)
            } finally {
                event.recycle()
            }
        }
    }

    private companion object {
        const val SIDE = 240
        const val NONE = 0
        const val OLD = 31
        const val MID = 3
        const val MAX = 1f
        const val CLUE_X = 64f
        const val CLUE_Y = 120f
        val CLUE = Offset(CLUE_X, CLUE_Y)
    }
}
