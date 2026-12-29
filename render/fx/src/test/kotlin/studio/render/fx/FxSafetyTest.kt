package studio.render.fx

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Picture
import android.graphics.RuntimeShader
import android.graphics.Shader
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.render.fx.depth.SOURCE
import studio.render.fx.fault.Glitch
import studio.render.fx.fault.Shake
import studio.render.fx.grade.TensionGrade
import studio.render.fx.relief.RELIEF_SOURCE
import studio.script.model.story.LampSpot
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.tokens.Sounds
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class FxSafetyTest {
    @Test
    fun everyShaderCompilesAndItsPeakOutputStaysWithinTheFlashLimit() {
        val registry = registry(RuntimeEnvironment.getApplication().assets)
        val strip = Strip()
        for (id in registry.ids) {
            val samples = (START until SAMPLES).map { index -> strip.render(id, index) }
            val flashes = samples.zipWithNext().count { (a, b) -> abs(a - b) > FLASH }
            assertTrue(flashes <= MAX_FLASHES, "$id flashes=$flashes")
            assertTrue(samples.all { it > DARK && it < LIGHT }, "$id lost the strip")
        }
    }

    @Test
    fun motionPolicyKeepsOnlyStaticContrast() {
        val registry = registry(RuntimeEnvironment.getApplication().assets)
        val conditions = Conditions(SHADER_API, DeviceTier.HIGH, FULL, true)
        for (id in listOf(Effects.SHAKE, Effects.GLITCH, Effects.DEPTH)) {
            assertEquals(Form.NONE, registry.form(id, conditions))
        }
        val (running, reduced, resumed) = conditions.copy(reduceMotion = false).grainFrameTimes(conditions)
        assertTrue(running.isNotEmpty())
        assertTrue(reduced.isEmpty())
        assertTrue(resumed.isNotEmpty())
        assertTrue(TensionGrade.darkness(ONE) > ZERO)
        for (id in listOf(Effects.GRADE, Effects.RELIEF)) assertEquals(Form.FULL, registry.form(id, conditions))
    }

    @Test
    fun allInformativeCuesHaveASimultaneousVisual() {
        val cues =
            mapOf(
                "message.incoming" to VisibleCue.BUBBLE,
                "message.elsewhere" to VisibleCue.BANNER,
                "member.removed" to VisibleCue.REMOVAL_ROW,
                "pin.saved" to VisibleCue.PIN_CARD,
                "reminder" to VisibleCue.REMINDER_ROW,
                "call" to VisibleCue.CALL_ROW,
            )
        cues.forEach { (cue, visual) ->
            assertEquals(visual, visualForCue(cue))
            assertEquals(visual, visualForCue(requireNotNull(Sounds.forCue(cue))))
        }
    }
}

private class Strip {
    private lateinit var pixels: Bitmap
    private lateinit var surface: Canvas
    private val pattern =
        Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888).apply {
            for (x in START until WIDTH) {
                val color = if (x % BLOCK < HALF_BLOCK) Color.WHITE else Color.BLACK
                for (y in START until HEIGHT) setPixel(x, y, color)
            }
        }
    private val samples = BitmapShader(pattern, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    private val paint = Paint()
    private val grade = load(TensionGrade.SOURCE)
    private val depth = load(SOURCE)
    private val glitch = load(Glitch.SOURCE)
    private val relief = load(RELIEF_SOURCE)

    private fun load(path: String): RuntimeShader {
        val assets = RuntimeEnvironment.getApplication().assets
        val source = assets.open(path).bufferedReader().use { it.readText() }
        return RuntimeShader(source).apply { setFloatUniform("size", WIDTH.toFloat(), HEIGHT.toFloat()) }
    }

    fun render(
        id: String,
        frame: Int,
    ): Double {
        val elapsed = frame * STEP_MS
        val picture = Picture()
        surface = picture.beginRecording(WIDTH, HEIGHT)
        surface.drawColor(Color.BLACK)
        paint.shader = samples
        if (id == Effects.SHAKE && elapsed < SHAKE_MS) {
            surface.save()
            surface.translate(Shake.spring(elapsed), ZERO)
            surface.drawPaint(paint)
            surface.restore()
        } else {
            surface.drawPaint(paint)
        }
        effect(id, frame, elapsed)
        pixels = picture.readback()
        if (id == Effects.GRADE) assertEquals(pattern.getPixel(CENTER, START), pixels.getPixel(CENTER, START))
        return meanLuminance()
    }

    private fun effect(
        id: String,
        frame: Int,
        elapsed: Int,
    ) {
        when (id) {
            Effects.GRADE -> drawGrade(elapsed)
            Effects.GLITCH -> if (elapsed < GLITCH_MS) drawGlitch(elapsed)
            Effects.DEPTH -> drawDepth(frame)
            Effects.RELIEF -> drawRelief(frame)
            Effects.SHAKE -> Unit
            else -> error("Register a safety rendering for $id")
        }
    }

    private fun drawGrade(elapsed: Int) {
        grade.setFloatUniform("strength", TensionGrade.darkness(ONE), TensionGrade.grain(ONE, true))
        grade.setColorUniform("tint", Color.BLACK)
        grade.setFloatUniform("frame", (elapsed / TensionGrade.PERIOD_MS).toFloat())
        paint.shader = grade
        surface.drawPaint(paint)
    }

    private fun drawGlitch(elapsed: Int) {
        glitch.setInputShader("target", samples)
        glitch.setFloatUniform("phase", elapsed.toFloat() / GLITCH_MS)
        paint.shader = glitch
        surface.drawPaint(paint)
    }

    private fun drawDepth(frame: Int) {
        depth.setInputShader("image", samples)
        depth.setInputBuffer("depthMap", samples)
        depth.setFloatUniform("imageSize", WIDTH.toFloat(), HEIGHT.toFloat())
        depth.setFloatUniform("mapSize", WIDTH.toFloat(), HEIGHT.toFloat())
        val direction = if (frame % BOTH == START) ONE else -ONE
        depth.setFloatUniform("shift", WIDTH * MAX_SHIFT * direction, ZERO)
        paint.shader = depth
        surface.drawPaint(paint)
    }

    /** A quick finger: from overhead to one rim, across to the other and back within a second. */
    private fun drawRelief(frame: Int) {
        relief.setInputBuffer("heights", samples)
        relief.setFloatUniform("mapSize", WIDTH.toFloat(), HEIGHT.toFloat())
        val lamp = sin(frame * BOTH * PI.toFloat() / SAMPLES)
        relief.setFloatUniform("lamp", lamp, ZERO)
        relief.setFloatUniform("shows", LampSpot.shows(abs(lamp)))
        paint.shader = relief
        paint.blendMode = BlendMode.MODULATE
        surface.drawPaint(paint)
        paint.blendMode = BlendMode.SRC_OVER
    }

    private fun meanLuminance(): Double {
        var total = ZERO
        for (y in START until HEIGHT) {
            for (x in START until WIDTH) total += Color.luminance(pixels.getPixel(x, y))
        }
        return total.toDouble() / (WIDTH * HEIGHT)
    }
}

/** Use HWUI for AGSL and read back an ordinary software bitmap for exact assertions. */
internal fun Picture.readback(): Bitmap {
    endRecording()
    return Bitmap.createBitmap(this, width, height, Bitmap.Config.ARGB_8888)
}

private const val START = 0
private const val ONE = 1f
private const val ZERO = 0f
private const val BOTH = 2
private const val FULL = 4
private const val WIDTH = 256
private const val HEIGHT = 32
private const val CENTER = 128
private const val BLOCK = 32
private const val HALF_BLOCK = 16
private const val MAX_SHIFT = 0.012f
private const val SAMPLES = 50
private const val STEP_MS = 20
private const val GLITCH_MS = 210
private const val SHAKE_MS = 360
private const val FLASH = 0.10
private const val MAX_FLASHES = 3
private const val DARK = 0.1
private const val LIGHT = 0.9
