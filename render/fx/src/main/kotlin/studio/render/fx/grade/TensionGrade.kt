package studio.render.fx.grade

import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.delay
import studio.render.fx.Cost
import studio.render.fx.Effects
import studio.render.fx.Fx
import studio.render.fx.FxParams
import studio.render.fx.SHADER_API
import studio.render.fx.ShaderCache
import studio.render.fx.rate.FrameRateIntent
import studio.render.fx.rate.motionRate
import studio.ui.kit.effects.DeviceTier
import kotlin.math.hypot

@Immutable
public data class GradeParams(
    val tension: () -> Float,
    val tint: Color = Color.Black,
    val animated: Boolean = true,
) : FxParams

internal class TensionGrade(
    private val shaders: ShaderCache<Shader>,
) : Fx {
    override val id = Effects.GRADE
    override val minApi = SHADER_API
    override val minTier = DeviceTier.STANDARD
    override val cost = Cost.CHEAP

    override fun full(params: FxParams): Modifier {
        if (params !is GradeParams) return Modifier
        val shader = shaders.get(SOURCE) as? RuntimeShader ?: return fallback(params)
        return Modifier.composed {
            val frame = remember { mutableIntStateOf(FIRST) }
            val grainActive =
                remember(params) {
                    computedStateOf { params.animated && darkness(params.tension()) > ZERO }
                }
            val animate = grainActive.value
            if (animate) {
                LaunchedEffect(Unit) {
                    while (true) {
                        delay(PERIOD_MS)
                        frame.intValue = frame.intValue.inc() % FRAMES
                    }
                }
            }
            val brush = remember(shader) { ShaderBrush(shader) }
            val tint = params.tint.toArgb()
            Modifier.motionRate(FrameRateIntent.GRAIN, animate).drawWithCache {
                val radial = gradient(params.tint, size.width, size.height)
                onDrawWithContent {
                    drawContent()
                    val level = params.tension()
                    val edge = darkness(level)
                    if (edge <= ZERO) return@onDrawWithContent
                    if (drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
                        shader.setFloatUniform("size", size.width, size.height)
                        shader.setFloatUniform("strength", edge, grain(level, params.animated))
                        shader.setColorUniform("tint", tint)
                        shader.setFloatUniform("frame", frame.intValue.toFloat())
                        drawRect(brush)
                    } else {
                        drawRect(radial, alpha = edge)
                    }
                }
            }
        }
    }

    override fun fallback(params: FxParams): Modifier {
        if (params !is GradeParams) return Modifier
        return Modifier.drawWithCache {
            val brush = gradient(params.tint, size.width, size.height)
            onDrawWithContent {
                drawContent()
                val alpha = darkness(params.tension())
                if (alpha > ZERO) drawRect(brush, alpha = alpha)
            }
        }
    }

    private fun gradient(
        tint: Color,
        width: Float,
        height: Float,
    ) = Brush.radialGradient(
        CLEAR_RADIUS to tint.copy(alpha = ZERO),
        ONE to tint.copy(alpha = ONE),
        radius = (hypot(width, height) * HALF).coerceAtLeast(ONE),
    )

    internal companion object {
        const val SOURCE = "grade/grade.agsl"
        const val PERIOD_MS = 42L
        private const val FRAMES = 1024
        private const val FIRST = 0
        private const val START = 0.2f
        private const val MAX_EDGE = 0.38f
        private const val MAX_GRAIN = 0.04f
        private const val CLEAR_RADIUS = 0.70f
        private const val HALF = 0.5f
        private const val ONE = 1f
        private const val ZERO = 0f

        private fun amount(level: Float) =
            if (level.isFinite()) ((level - START) / (ONE - START)).coerceIn(ZERO, ONE) else ZERO

        fun darkness(level: Float): Float = amount(level) * MAX_EDGE

        fun grain(
            level: Float,
            animated: Boolean,
        ): Float = if (animated) amount(level) * MAX_GRAIN else ZERO
    }
}
