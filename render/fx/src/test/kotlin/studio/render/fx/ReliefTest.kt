package studio.render.fx

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlendMode
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Picture
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.render.fx.relief.RELIEF_SOURCE
import studio.render.fx.relief.ReliefParams
import studio.script.model.story.LampSpot
import studio.ui.kit.effects.DeviceTier
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ReliefTest {
    private val modern = Conditions(SHADER_API, DeviceTier.STANDARD, ALL, false)
    private val shader = RuntimeShader(source())
    private val params = ReliefParams(heights()) { Offset(-RIM, NONE) }

    @Test
    fun theLampStaysUnderReducedMotionAndNothingElseSwitchesItOff() {
        val registry = FxRegistry(ShaderCache({ shader }, {}))
        for (reduced in listOf(false, true)) {
            val state = modern.copy(reduceMotion = reduced)
            assertEquals(Form.FULL, registry.form(Effects.RELIEF, state))
            assertTrue(registry.lights(state))
            assertNotEquals(Modifier, registry.modifier(Effects.RELIEF, params, state))
            val weak = listOf(state.copy(api = OLD), state.copy(tier = DeviceTier.LOW), state.copy(allowance = FIRST))
            for (still in weak) {
                assertEquals(Form.FALLBACK, registry.form(Effects.RELIEF, still))
                assertFalse(registry.lights(still))
                assertEquals(Modifier, registry.modifier(Effects.RELIEF, params, still))
            }
        }
    }

    @Test
    fun aMissingShaderLeavesThePageToTheStills() {
        val failures = mutableListOf<String>()
        val registry = FxRegistry(ShaderCache<Shader>({ throw IllegalArgumentException() }, failures::add))
        assertEquals(Modifier, registry.modifier(Effects.RELIEF, params, modern))
        assertFalse(registry.lights(modern))
        assertEquals(listOf(RELIEF_SOURCE), failures)
    }

    @Test
    fun overheadThePageStaysAndALowLampShowsTheGrooveFromItsOwnSide() {
        val overhead = lit(NONE)
        for (x in listOf(EDGE, GROOVE, SIDE - EDGE)) assertTrue(Color.red(overhead.getPixel(x, HALF)) >= WHITE - SMALL)
        for (lamp in listOf(-RIM, RIM)) {
            val page = lit(lamp)
            val left = page.column(GROOVE - WALL)
            val right = page.column(GROOVE + WALL)
            // The wall under the lamp lies in shadow, the far one catches the light.
            assertTrue(if (lamp < NONE) right > left * CLEAR else left > right * CLEAR, "lamp $lamp: $left and $right")
        }
    }

    private fun lit(lamp: Float): Bitmap {
        shader.setInputBuffer("heights", BitmapShader(heights(), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP))
        for (name in listOf("size", "mapSize")) shader.setFloatUniform(name, SIDE.toFloat(), SIDE.toFloat())
        shader.setFloatUniform("lamp", lamp, NONE)
        shader.setFloatUniform("shows", LampSpot.shows(abs(lamp)))
        val picture = Picture()
        val canvas = picture.beginRecording(SIDE, SIDE)
        canvas.drawColor(Color.WHITE)
        val light = Paint()
        light.shader = shader
        light.blendMode = BlendMode.MODULATE
        canvas.drawPaint(light)
        return picture.readback()
    }

    private fun Bitmap.column(x: Int): Double = (FIRST until SIDE).map { y -> Color.green(getPixel(x, y)) }.average()

    /** A flat sheet with one groove from top to bottom. */
    private fun heights(): Bitmap =
        Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.LTGRAY)
            for (y in FIRST until SIDE) for (x in GROOVE - WALL..GROOVE + WALL) setPixel(x, y, Color.GRAY)
        }

    private fun source(): String =
        RuntimeEnvironment
            .getApplication()
            .assets
            .open(RELIEF_SOURCE)
            .bufferedReader()
            .use { it.readText() }

    private companion object {
        const val FIRST = 0
        const val ALL = 4
        const val OLD = 32
        const val SIDE = 128
        const val HALF = SIDE / 2
        const val EDGE = 8
        const val GROOVE = HALF
        const val WALL = 2
        const val WHITE = 255
        const val SMALL = 2
        const val NONE = 0f
        const val RIM = 1f
        const val CLEAR = 1.3
    }
}
