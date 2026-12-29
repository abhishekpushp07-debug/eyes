package studio.render.fx

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.SamplingMode
import studio.render.fx.relief.ReliefParams
import studio.script.model.story.LampSpot
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.LocalDeviceTier
import java.io.File

/** The lamp's own shader file, run by Skia on the processor. Every other effect draws nothing here. */
private val relief =
    lazy {
        val root = generateSequence(File("").absoluteFile, File::getParentFile).first { File(it, "gradlew").exists() }
        RuntimeEffect.makeForShader(File(root, "render/fx/src/main/kotlin/studio/render/fx/relief/relief.agsl").readText())
    }

@Composable
public fun reliefRuns(): Boolean = LocalDeviceTier.current != DeviceTier.LOW

public fun Modifier.fx(id: String, params: FxParams): Modifier {
    if (params !is ReliefParams) return this
    return drawWithCache {
        val heights = params.heights.image.toComposeImageBitmap().asSkiaBitmap()
        val input = heights.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.LINEAR)
        onDrawWithContent {
            drawContent()
            val lamp = params.lamp.at()
            if (lamp == Offset.Zero) return@onDrawWithContent
            val shader =
                RuntimeShaderBuilder(relief.value).apply {
                    child("heights", input)
                    uniform("mapSize", heights.width.toFloat(), heights.height.toFloat())
                    uniform("size", size.width, size.height)
                    uniform("lamp", lamp.x, lamp.y)
                    uniform("shows", LampSpot.shows(lamp.getDistance()))
                }.makeShader()
            drawRect(ShaderBrush(shader), blendMode = BlendMode.Modulate)
        }
    }
}
