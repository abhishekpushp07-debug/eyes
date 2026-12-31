package studio.surfaces.paper

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import studio.script.model.words.P59Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.a11y.say
import studio.ui.phone.paper.BackLamp
import studio.ui.phone.paper.BackLampSlider
import studio.ui.phone.paper.HeldSheet
import studio.ui.phone.paper.TouchPlace
import studio.ui.phone.paper.says

/** A page held before a lamp. How strong the lamp has to be tells a mark of the mill from a line that somebody took out. */
@Composable
internal fun PaperDesk.layerSurface(
    strength: Int = BackLamp.DARK,
    first: String? = null,
    pose: SheetPose = rememberSaveable(key, saver = SheetPose.Saver) { SheetPose() },
) {
    val layers = question.held.layers ?: return
    val lamp = rememberSaveable(key, saver = BackLamp.saver(layers)) { BackLamp(layers).apply { set(strength) } }
    val dark by remember(lamp) { derivedStateOf { lamp.strength == BackLamp.DARK } }
    var chosen by rememberSaveable(key) { mutableStateOf(first) }
    val held = drawn(question.held)
    val lex = Studio.lexicon
    val size = question.held.size
    paperTable {
        // The hands have all the room around the page, and the page takes it when they make it larger.
        Box(
            Modifier
                .weight(FILL)
                .fillMaxWidth()
                .clipToBounds()
                .sheetHands(pose) { pose.corner },
            Alignment.Center,
        ) {
            Box(
                Modifier
                    .aspectRatio(size.width.toFloat() / size.height)
                    .onSizeChanged { pose.lie(it.toSize(), it.width.toFloat() / it.height.coerceAtLeast(ONE)) }
                    .onPlaced { pose.corner = it.positionInParent() }
                    .semantics { contentDescription = held.says },
            ) {
                HeldSheet(lamp, image) { held.Face(image, Modifier.brought(pose).then(it)) }
                for (layer in lamp.shown) {
                    TouchPlace(layer.place, layer.says(lex), layer.id == chosen, { Rect(pose.at, it * pose.scale) }) {
                        chosen = layer.id
                    }
                }
            }
            Box(Modifier.say(lamp.risen.says(lex)).liveRegion(polite = true).size(DOT.dp))
        }
        BackLampSlider(lamp, Modifier.fillMaxWidth())
        val layer = lamp.shown.firstOrNull { it.id == chosen }
        answerWith(layer?.id, layer?.text, P59Words.START_LAYERS.takeIf { dark })
    }
}

private const val FILL = 1f
private const val DOT = 4
private const val ONE = 1
