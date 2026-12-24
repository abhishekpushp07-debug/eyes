package studio.render.fx.fault

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.SystemClock
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import studio.render.fx.Cost
import studio.render.fx.Effects
import studio.render.fx.Fx
import studio.render.fx.FxParams
import studio.render.fx.SHADER_API
import studio.render.fx.ShaderCache
import studio.ui.kit.effects.DeviceTier

/** One gate belongs to the whole phone, including any banner or bubble target. */
public class FaultGate {
    private var lastGlitch: Long? = null

    /** Use elapsedRealtime for both requests and draws so sleep counts towards expiry. */
    public fun request(
        cue: String,
        nowMs: Long,
        reduceMotion: Boolean,
    ): Fault? {
        if (reduceMotion) return null
        return when (cue) {
            Effects.GLITCH -> {
                val last = lastGlitch
                if (last != null && nowMs - last < COOLDOWN_MS) return null
                lastGlitch = nowMs
                Fault(cue, GLITCH_MS, nowMs)
            }

            Effects.SHAKE -> {
                Fault(cue, SHAKE_MS, nowMs)
            }

            else -> {
                null
            }
        }
    }
}

@Immutable
public class Fault internal constructor(
    public val id: String,
    internal val duration: Int,
    private val requestedAt: Long,
) : FxParams {
    internal fun elapsed(nowMs: Long): Int = (nowMs - requestedAt).coerceIn(START.toLong(), duration.toLong()).toInt()

    internal fun active(elapsed: Int): Boolean = elapsed in START until duration
}

internal class Glitch(
    private val shaders: ShaderCache<Shader>,
) : Fx {
    override val id = Effects.GLITCH
    override val minApi = SHADER_API
    override val minTier = DeviceTier.STANDARD
    override val cost = Cost.HEAVY

    override fun full(params: FxParams): Modifier {
        if (params !is Fault || params.id != id) return Modifier
        val shader = shaders.get(SOURCE) as? RuntimeShader ?: return fallback(params)
        return params.temporary { elapsed ->
            Modifier.graphicsLayer {
                shader.setFloatUniform("size", size.width, size.height)
                shader.setFloatUniform("phase", elapsed().toFloat() / params.duration)
                renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "target").asComposeRenderEffect()
            }
        }
    }

    override fun fallback(params: FxParams): Modifier {
        if (params !is Fault || params.id != id) return Modifier
        return params.temporary { elapsed ->
            Modifier.graphicsLayer { translationX = density * jitter(elapsed()) }
        }
    }

    internal companion object {
        const val SOURCE = "fault/glitch.agsl"

        fun jitter(elapsed: Int): Float =
            when (elapsed / SLICE) {
                START -> STRONG
                SECOND -> -STRONG
                THIRD -> FAINT
                else -> STILL
            }
    }
}

/** Remove the entire target layer at the end, including on cancellation or a motion-policy change. */
internal fun Fault.temporary(layer: (() -> Int) -> Modifier): Modifier =
    Modifier.composed {
        var time by remember(this@temporary) { mutableIntStateOf(elapsed(SystemClock.elapsedRealtime())) }
        LaunchedEffect(this@temporary) {
            while (active(time)) time = withFrameMillis { elapsed(SystemClock.elapsedRealtime()) }
        }
        val running = remember(this@temporary) { androidx.compose.runtime.computedStateOf { active(time) } }
        if (running.value) layer { time } else Modifier
    }

private const val START = 0
private const val SECOND = 1
private const val THIRD = 2
private const val SLICE = 70
private const val GLITCH_MS = 210
private const val SHAKE_MS = 360
private const val COOLDOWN_MS = 2_000L
private const val STRONG = 2f
private const val FAINT = 1f
private const val STILL = 0f
