package studio.ui.phone.plan

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.PlanPoint
import studio.ui.kit.Studio

/** Where a finger touched, and the names within 24 dp of it, nearest first. */
public data class PlanTouch(
    val at: PlanPoint,
    val names: List<String>,
)

/**
 * One floor from above: walls, openings, things, signs, the north and a ruler, drawn once for each size.
 * [over] draws on top in the pixels of the layout it is given. What it reads there redraws nothing but itself.
 * The name of the whole plan is said by the caller; every pin is an action of its own for a screen reader.
 */
@Composable
public fun PlanDrawing(
    plan: FloorPlan,
    modifier: Modifier = Modifier,
    pins: PlanPins = PlanPins.None,
    onTouch: ((PlanTouch) -> Unit)? = null,
    over: DrawScope.(PlanLayout) -> Unit = {},
) {
    val sheet = rememberSheet(plan, pins.all)
    Box(if (onTouch == null) modifier else modifier.touches(sheet, pins.all, onTouch)) {
        // Its own layer keeps the drawn plan while something moves above it.
        Spacer(
            Modifier.matchParentSize().graphicsLayer(clip = true).drawWithCache {
                val signs = sheet.at(size)
                val paths = PlanPaths(plan, signs.layout, sheet.pen.pane)
                val from = signs.pins.find { it.pin.id == pins.from }
                onDrawBehind {
                    drawPath(paths.floor, sheet.pen.colors.surface1)
                    if (from != null) light(from, paths, sheet.pen)
                    plan(plan, signs, paths, sheet.pen)
                }
            },
        )
        Spacer(
            Modifier.matchParentSize().drawBehind {
                val signs = sheet.at(size)
                pins.chosen.forEach { ring(it, signs, sheet.pen) }
                over(signs.layout)
            },
        )
    }
}

/** The walls of the floors [under] this one, hardly to be seen, for beneath its drawing: a loft does not hang in the air. */
@Composable
public fun PlanShadow(
    plan: FloorPlan,
    under: List<FloorPlan>,
    modifier: Modifier = Modifier,
) {
    val pen = rememberPen()
    Spacer(
        modifier.drawWithCache {
            val layout = PlanLayout(plan.frame, size, pen.sizes.band)
            val walls = under.map { PlanPaths(it, layout, pen.pane).walls }
            onDrawBehind { walls.forEach { drawPath(it, pen.colors.outline, style = Stroke(pen.fine)) } }
        },
    )
}

@Composable
private fun rememberSheet(
    plan: FloorPlan,
    pins: List<PlanPin>,
): PlanSheet {
    val pen = rememberPen()
    return remember(plan, pins, pen) { PlanSheet(plan, pins, pen) }
}

@Composable
private fun rememberPen(): PlanPen {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer(NAMES)
    val colors = Studio.colors
    val style = Studio.type.meta
    return remember(density, measurer, colors, style) {
        PlanPen(density, measurer, colors, style.copy(color = colors.onSurfaceMedium, textAlign = TextAlign.Center))
    }
}

/** The signs of the last size. Drawing and touching ask on the same thread. */
internal class PlanSheet(
    private val plan: FloorPlan,
    private val pins: List<PlanPin>,
    val pen: PlanPen,
) {
    private var last: PlanSigns? = null

    fun at(size: Size): PlanSigns =
        last?.takeIf { it.layout.size == size } ?: PlanSigns(plan, pins, pen.sizes, size).also { last = it }
}

@Composable
private fun Modifier.touches(
    sheet: PlanSheet,
    pins: List<PlanPin>,
    onTouch: (PlanTouch) -> Unit,
): Modifier {
    val touched by rememberUpdatedState(onTouch)
    return pointerInput(sheet) {
        detectTapGestures { finger ->
            val signs = sheet.at(size.toSize())
            touched(PlanTouch(signs.layout.toPlan(finger), signs.namesAt(finger)))
        }
    }.semantics {
        customActions =
            pins.map { pin ->
                CustomAccessibilityAction(pin.label) {
                    touched(PlanTouch(pin.at, listOf(pin.id)))
                    true
                }
            }
    }
}

private const val NAMES = 64
