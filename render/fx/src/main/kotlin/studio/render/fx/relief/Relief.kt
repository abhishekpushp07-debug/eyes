package studio.render.fx.relief

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.nativeCanvas
import studio.render.fx.Cost
import studio.render.fx.Effects
import studio.render.fx.Fx
import studio.render.fx.FxParams
import studio.render.fx.SHADER_API
import studio.render.fx.ShaderCache
import studio.render.fx.forget
import studio.script.model.story.LampSpot
import studio.ui.kit.effects.DeviceTier

/** Where the lamp stands now: a point in the unit circle, y down. The middle is overhead, the rim lies flat. */
public fun interface Lamp {
    public fun at(): Offset
}

/**
 * The light falls on whatever the sheet draws, a picture or typed text. [heights] is the height picture of the sheet: lighter
 * stands higher, and red, green and blue are what a lamp on the left, above and on the right shows. The lamp is read while
 * drawing, so moving it composes nothing. A sheet with a torn edge draws into its own layer, or the table behind it is lit too.
 */
@Immutable
public class ReliefParams(
    internal val heights: Bitmap,
    internal val lamp: Lamp,
) : FxParams

internal class Relief(
    private val shaders: ShaderCache<Shader>,
) : Fx {
    override val id = Effects.RELIEF
    override val minApi = SHADER_API
    override val minTier = DeviceTier.STANDARD
    override val cost = Cost.HEAVY

    override fun full(params: FxParams): Modifier {
        if (params !is ReliefParams) return Modifier
        val shader = shaders.get(RELIEF_SOURCE) as? RuntimeShader ?: return fallback(params)
        return Modifier.composed {
            DisposableEffect(shader) {
                onDispose { shader.forget(HEIGHTS) }
            }
            Modifier.drawWithCache {
                val light = Light(shader, params)
                onDrawWithContent { light.draw(this) }
            }
        }
    }

    /** A still cannot be made from the sheet alone, so the caller shows one; [studio.render.fx.reliefRuns] tells it when. */
    override fun fallback(params: FxParams): Modifier = Modifier
}

private class Light(
    private val shader: RuntimeShader,
    private val params: ReliefParams,
) {
    private val brush = ShaderBrush(shader)
    private val heights =
        BitmapShader(params.heights, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            filterMode = BitmapShader.FILTER_MODE_LINEAR
        }

    /** The page first, then the light multiplied over it. With the lamp overhead the page is left alone. */
    fun draw(scope: ContentDrawScope) {
        scope.drawContent()
        val lamp = params.lamp.at()
        if (lamp == Offset.Zero || !scope.drawContext.canvas.nativeCanvas.isHardwareAccelerated) return
        shader.setInputBuffer(HEIGHTS, heights)
        shader.setFloatUniform("mapSize", params.heights.width.toFloat(), params.heights.height.toFloat())
        shader.setFloatUniform("size", scope.size.width, scope.size.height)
        shader.setFloatUniform("lamp", lamp.x, lamp.y)
        shader.setFloatUniform("shows", LampSpot.shows(lamp.getDistance()))
        scope.drawRect(brush, blendMode = BlendMode.Modulate)
    }
}

internal const val RELIEF_SOURCE = "relief/relief.agsl"
private const val HEIGHTS = "heights"
