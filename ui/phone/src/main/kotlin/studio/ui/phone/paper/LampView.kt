package studio.ui.phone.paper

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.launch
import studio.kernel.Lexicon
import studio.script.model.story.LampSpot
import studio.script.model.story.PaperLight
import studio.script.model.story.PaperSize
import studio.script.model.words.P59Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.a11y.say
import studio.ui.phone.media.ZoomState

/** What lies under the lamp, and in words what can be read there in each light. */
@Immutable
public class LampSheet(
    public val name: String,
    public val size: PaperSize,
    public val says: (PaperLight?) -> String,
)

/** How the phone is held while a sheet is in the hand. The app has the sensor; without it only the finger moves the lamp. */
public fun interface HandTilt {
    /** Tells [moved] how far the phone is tilted from its pose at this moment, to the right and down, until the answer is closed. */
    public fun follow(moved: (x: Float, y: Float) -> Unit): AutoCloseable
}

public val LocalHandTilt: ProvidableCompositionLocal<HandTilt?> = staticCompositionLocalOf { null }

/**
 * A sheet and the lamp over it. One finger anywhere drags the lamp, two fingers zoom and pan. [free] says that [page] draws
 * every place of the lamp alike; without it a finger leaves the lamp at one of its four stops.
 */
@Composable
public fun LampView(
    lamp: LampState,
    sheet: LampSheet,
    modifier: Modifier = Modifier,
    free: Boolean = true,
    page: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val motion = if (Studio.reduceMotion) null else Studio.motion.pinDrop.spec
    val lex = Studio.lexicon
    val near = rememberSaveable(lamp, saver = Nearness.Saver) { Nearness() }
    LaunchedEffect(lamp, free) {
        if (free == lamp.free) return@LaunchedEffect
        lamp.free = free
        lamp.press()
        lamp.release(motion)
    }
    // Whoever hears the page would hear another one at every turn of the wrist. For them the lamp goes where it is sent and stays.
    val steady = Studio.reduceMotion || pageHeard()
    tilted(lamp, LocalHandTilt.current.takeIf { !steady })

    fun go(stop: PaperLight?) {
        scope.launch { lamp.go(stop, motion) }
    }
    Column(modifier, Arrangement.spacedBy(GAP.dp)) {
        BoxWithConstraints(Modifier.weight(FILL).fillMaxWidth().clipToBounds()) {
            val ratio = sheet.size.width.toFloat() / sheet.size.height
            val width = minOf(maxWidth, maxHeight * ratio)
            val stage = IntSize(constraints.maxWidth, constraints.maxHeight)
            val zoom = remember(near, stage, ratio) { near.on(stage, ratio) }
            val said = listOf(lex.text(lamp.rest.word()), sheet.says(lamp.rest)).filter(String::isNotBlank)
            Box(Modifier.say(said.joinToString(". ")).liveRegion(polite = true).size(DOT.dp))
            Box(
                Modifier.fillMaxSize().lampHands(lamp, zoom) { scope.launch { lamp.release(motion) } },
                Alignment.Center,
            ) {
                Box(Modifier.size(width, width / ratio).zoomed(zoom).lampStops(sheet.name, lex, ::go)) { page() }
            }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(GAP.dp, Alignment.CenterHorizontally)) {
            for (stop in STOPS) lampButton(stop, stop == lamp.light) { go(stop) }
        }
    }
}

/** The pose is measured anew each time the sheet comes back to the front. */
@Composable
private fun tilted(
    lamp: LampState,
    hand: HandTilt?,
) = LifecycleResumeEffect(lamp, hand) {
    val held = hand?.follow(lamp::tilt)
    onPauseOrDispose {
        lamp.lift()
        held?.close()
    }
}

private fun Modifier.zoomed(zoom: ZoomState): Modifier =
    graphicsLayer {
        val layer = zoom.layer
        scaleX = layer.scale
        scaleY = layer.scale
        translationX = layer.offset.x
        translationY = layer.offset.y
    }

private fun Modifier.lampStops(
    name: String,
    lex: Lexicon,
    go: (PaperLight?) -> Unit,
): Modifier =
    semantics {
        contentDescription = name
        customActions =
            STOPS.map { stop ->
                CustomAccessibilityAction(lex.text(stop.word())) {
                    go(stop)
                    true
                }
            }
    }

/** A small sheet, and the lamp where this button puts it. */
@Composable
private fun lampButton(
    stop: PaperLight?,
    here: Boolean,
    go: () -> Unit,
) {
    val word = Studio.lexicon.text(stop.word())
    val colors = Studio.colors
    val line = if (here) colors.onSurfaceHigh else colors.onSurfaceMedium
    val spot = stop?.let(LampSpot::of) ?: LampSpot.OVERHEAD
    Box(
        Modifier
            .size(TOUCH.dp)
            .background(if (here) colors.surface3 else colors.surface1)
            .clickable(role = Role.Button, onClick = go)
            .semantics {
                contentDescription = word
                selected = here
            }.drawBehind {
                val sheet = Size(SHEET_WIDE.dp.toPx(), SHEET_HIGH.dp.toPx())
                val lamp = Offset(spot.x.toFloat(), spot.y.toFloat()) * BESIDE.dp.toPx()
                val middle = center - lamp * ASIDE
                drawRect(line, middle - Offset(sheet.width, sheet.height) * HALF, sheet, alpha = PALE)
                drawCircle(if (here) colors.accent else line, DOT.dp.toPx(), middle + lamp)
            },
    )
}

private fun PaperLight?.word(): String =
    when (this) {
        null -> P59Words.LAMP_OVERHEAD
        PaperLight.LEFT -> P59Words.LAMP_LEFT
        PaperLight.TOP -> P59Words.LAMP_ABOVE
        PaperLight.RIGHT -> P59Words.LAMP_RIGHT
    }

private val STOPS = listOf(null) + PaperLight.entries
private const val FILL = 1f
private const val HALF = 0.5f
private const val GAP = 8
private const val TOUCH = 48
private const val SHEET_WIDE = 18
private const val SHEET_HIGH = 24
private const val BESIDE = 17
private const val ASIDE = 0.35f
private const val DOT = 4
private const val PALE = 0.35f
