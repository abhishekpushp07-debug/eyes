package studio.surfaces.paper

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import studio.script.model.story.PaperBox
import studio.ui.kit.tokens.MotionTokens
import studio.ui.phone.paper.Cut
import kotlin.math.PI
import kotlin.math.sin

/**
 * A cut on its way out of the page. One that [stays] lies down on the strip; one that does not hold there rises, and lies
 * down in its page again. Places are pixels of the screen.
 */
@Stable
internal class Flight(
    val cut: Cut<String>,
    val place: PaperBox,
    val from: Rect,
    val stays: Boolean,
) {
    val way = Animatable(START)

    /** Known as soon as the strip has laid the cut out. */
    var to = from

    fun pose(
        layer: GraphicsLayerScope,
        table: Offset,
    ) = with(layer) {
        val part = way.value
        val rise = sin(part * PI.toFloat())
        val size = lerp(END, to.height / from.height, part) * (END + rise * if (stays) GROWS else RISES)
        scaleX = size
        scaleY = size
        translationX = lerp(from.center.x, to.center.x, part) - from.width * HALF - table.x
        translationY = lerp(from.center.y, to.center.y, part) - from.height * HALF - table.y
        shadowElevation = rise * SHADOW.dp.toPx()
    }
}

@Stable
internal class Flights {
    var now by mutableStateOf<Flight?>(null)

    /** The corner of the table on the screen. */
    var table = Offset.Zero
}

@Composable
internal fun PaperDesk.flying(
    paper: DrawnPaper,
    flight: Flight,
    flights: Flights,
) {
    LaunchedEffect(flight) {
        flight.way.animateTo(END, MotionTokens.timed(if (flight.stays) FLY_MS else BACK_MS))
        if (flights.now === flight) flights.now = null
    }
    val height = with(LocalDensity.current) { flight.from.height.toDp() }
    inkCut(paper, flight.place, Modifier.graphicsLayer { flight.pose(this, flights.table) }.height(height))
}

/** The place on the strip where this cut will lie. It stays empty until the cut has come. */
internal fun Modifier.landing(
    flights: Flights,
    cut: Cut<String>,
): Modifier =
    graphicsLayer { alpha = if (flights.now?.let { it.stays && it.cut == cut } == true) START else END }
        .onGloballyPositioned { place ->
            flights.now?.takeIf { it.stays && it.cut == cut }?.to = Rect(place.positionInRoot(), place.size.toSize())
        }

private const val START = 0f
private const val HALF = 0.5f
private const val END = 1f
private const val GROWS = 0.35f
private const val RISES = 0.8f
private const val SHADOW = 8
private const val FLY_MS = 420
private const val BACK_MS = 360
