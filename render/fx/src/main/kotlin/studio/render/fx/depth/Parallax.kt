package studio.render.fx.depth

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.LinearGradient
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import studio.render.fx.Cost
import studio.render.fx.Effects
import studio.render.fx.Fx
import studio.render.fx.FxParams
import studio.render.fx.SHADER_API
import studio.render.fx.ShaderCache
import studio.ui.kit.effects.DeviceTier
import kotlin.math.abs

public interface Tilt {
    public fun subscribe(): () -> Unit

    public fun read(): Offset
}

public val LocalTilt: ProvidableCompositionLocal<Tilt?> = staticCompositionLocalOf { null }

/** Supply only the image content, with hit testing and region controls outside this draw modifier. */
@Immutable
public class DepthParams(
    internal val image: Bitmap,
    internal val map: Bitmap,
    internal val surface: ImageSurface,
    internal val zoom: () -> Float = { ONE },
    internal val gesture: () -> Boolean = { false },
) : FxParams

internal class Parallax(
    private val shaders: ShaderCache<Shader>,
) : Fx {
    override val id = Effects.DEPTH
    override val minApi = SHADER_API
    override val minTier = DeviceTier.STANDARD
    override val cost = Cost.HEAVY

    override fun full(params: FxParams): Modifier {
        if (params !is DepthParams || params.surface == ImageSurface.OTHER) return Modifier
        val shader = shaders.get(SOURCE) as? RuntimeShader ?: return fallback(params)
        return moving(params, shader)
    }

    override fun fallback(params: FxParams): Modifier =
        if (params is DepthParams && params.surface != ImageSurface.OTHER) moving(params, null) else Modifier

    private fun moving(
        params: DepthParams,
        shader: RuntimeShader?,
    ) = Modifier.composed {
        val tilt = LocalTilt.current ?: return@composed Modifier
        val enabled = remember(params) { computedStateOf { !params.gesture() && params.zoom() == ONE } }
        if (!enabled.value) return@composed Modifier
        DisposableEffect(tilt, shader) {
            val unsubscribe = tilt.subscribe()
            onDispose {
                unsubscribe()
                // The process cache must not keep the previous photograph alive.
                if (shader != null) detach(shader)
            }
        }
        Modifier.clipToBounds().drawWithCache {
            val effect = DepthParallax(SHADER_API, true, shader != null)
            val textures = shader?.let { Textures(it, params) }
            onDrawWithContent {
                val offset = tilt.read()
                when {
                    offset == Offset.Zero -> {
                        drawContent()
                    }

                    textures != null && drawContext.canvas.nativeCanvas.isHardwareAccelerated -> {
                        effect.update(ParallaxPath.SHADER, offset.x, offset.y, size.width, density)
                        textures.draw(this, effect)
                    }

                    else -> {
                        effect.update(ParallaxPath.SHIFT, offset.x, offset.y, size.width, density)
                        withTransform({
                            translate(effect.x, effect.y)
                            scale(ONE + BOTH * abs(effect.x) / size.width, ONE + BOTH * abs(effect.y) / size.height)
                        }) { this@onDrawWithContent.drawContent() }
                    }
                }
            }
        }
    }

    private fun detach(shader: RuntimeShader) {
        val empty = LinearGradient(ZERO, ZERO, ONE, ONE, CLEAR, CLEAR, Shader.TileMode.CLAMP)
        shader.setInputShader("image", empty)
        shader.setInputShader("depthMap", empty)
    }
}

private class Textures(
    private val shader: RuntimeShader,
    private val params: DepthParams,
) {
    private val brush = ShaderBrush(shader)
    private val image = sample(params.image)
    private val depth = sample(params.map)

    private fun sample(bitmap: Bitmap): BitmapShader =
        BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            filterMode = BitmapShader.FILTER_MODE_LINEAR
        }

    fun draw(
        scope: DrawScope,
        effect: DepthParallax,
    ) {
        shader.setInputShader("image", image)
        shader.setInputBuffer("depthMap", depth)
        shader.setFloatUniform("imageSize", params.image.width.toFloat(), params.image.height.toFloat())
        shader.setFloatUniform("mapSize", params.map.width.toFloat(), params.map.height.toFloat())
        shader.setFloatUniform("size", scope.size.width, scope.size.height)
        shader.setFloatUniform("crop", if (params.surface == ImageSurface.WALLPAPER) ONE else ZERO)
        shader.setFloatUniform("shift", effect.x, effect.y)
        scope.drawRect(brush)
    }
}

internal const val SOURCE = "depth/parallax.agsl"
private const val CLEAR = 0
private const val ZERO = 0f
private const val ONE = 1f
private const val BOTH = 2f
