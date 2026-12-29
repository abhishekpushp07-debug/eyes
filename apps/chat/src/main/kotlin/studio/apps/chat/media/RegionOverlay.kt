package studio.apps.chat.media

import android.content.pm.ApplicationInfo
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import kotlinx.collections.immutable.PersistentList
import studio.ui.phone.media.RegionShape
import studio.ui.phone.media.Regions
import kotlin.math.min

private const val NO_DEBUG = 0
private const val STROKE = 2f
private const val FIRST_VERTEX = 0

internal fun regionTapHandler(
    zoom: ZoomState,
    density: Float,
    regions: List<PictureRegion>,
    onRegionTap: ((String) -> Unit)?,
): (Offset) -> Unit {
    val mapping = Regions(zoom.geometry, density)
    return { point -> mapping.tap(ImagePoint(point.x, point.y), regions, onRegionTap) }
}

@Composable
internal fun regionOverlay(
    zoom: ZoomState,
    regions: PersistentList<PictureRegion>,
    enabled: Boolean,
) {
    if (!enabled) return
    if (LocalContext.current.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == NO_DEBUG) return
    val measure = rememberTextMeasurer()
    val textStyle = MediaTokens.label.copy(color = Color.Yellow)
    Canvas(Modifier.fillMaxSize()) {
        val mapping = Regions(zoom.geometry, density)
        val size = zoom.geometry.fitted * zoom.layer.scale
        for (region in regions) {
            val label = outline(region.shape, mapping, min(size.x, size.y)) ?: continue
            drawText(measure, region.id, topLeft = label, style = textStyle)
        }
    }
}

private fun DrawScope.outline(
    shape: RegionShape,
    mapping: Regions,
    shortSide: Float,
): Offset? {
    val stroke = Stroke(STROKE)
    return when (shape) {
        is RegionShape.Circle -> {
            val center = mapping.screen(shape.center)
            drawCircle(Color.Yellow, shortSide * shape.radius, center.offset(), style = stroke)
            center.offset()
        }

        is RegionShape.Rect -> {
            val start = mapping.screen(shape.start)
            val extent = mapping.screen(shape.end) - start
            drawRect(Color.Yellow, start.offset(), Size(extent.x, extent.y), style = stroke)
            start.offset()
        }

        is RegionShape.Polygon -> {
            val path = Path()
            for ((index, vertex) in shape.vertices.withIndex()) {
                val point = mapping.screen(vertex)
                if (index == FIRST_VERTEX) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
            }
            path.close()
            drawPath(path, Color.Yellow, style = stroke)
            shape.vertices.firstOrNull()?.let { mapping.screen(it).offset() }
        }
    }
}

private fun ImagePoint.offset(): Offset = Offset(x, y)
