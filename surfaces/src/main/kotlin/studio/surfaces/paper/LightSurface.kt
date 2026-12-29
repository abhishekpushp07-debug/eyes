package studio.surfaces.paper

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import studio.kernel.Lexicon
import studio.render.fx.relief.Lamp
import studio.render.fx.relief.lampLight
import studio.render.fx.reliefRuns
import studio.script.model.story.LampSpot
import studio.script.model.story.PaperDent
import studio.script.model.story.PaperLight
import studio.script.model.story.PaperRelief
import studio.script.model.words.P59Words
import studio.ui.kit.Studio
import studio.ui.phone.paper.LampSheet
import studio.ui.phone.paper.LampState
import studio.ui.phone.paper.LampView
import studio.ui.phone.paper.LitSheet
import studio.ui.phone.paper.TouchPlace

/** A page and a lamp. Nothing here says that there is something to find: only the light can. */
@Composable
internal fun PaperDesk.lightSurface(
    lamp: LampState = rememberSaveable(key, saver = LampState.Saver) { LampState() },
    first: String? = null,
) {
    val relief = question.held.relief ?: return
    var chosen by rememberSaveable(key) { mutableStateOf(first) }
    val shown by remember(relief, lamp) { derivedStateOf { relief.shown(lamp.spot) } }
    val light = lampLight(remember(lamp) { Lamp { lamp.at } }) { image(relief.map.value) }
    val held = drawn(question.held)
    val lex = Studio.lexicon
    val sheet = remember(held, relief, lex) { LampSheet(held.title, question.held.size) { relief.says(it, lex) } }
    paperTable {
        LampView(lamp, sheet, Modifier.weight(FILL).fillMaxWidth(), free = reliefRuns()) {
            Box(Modifier.fillMaxSize()) {
                LitSheet(relief, lamp, light, image) { held.Face(image, it) }
                for (dent in shown) TouchPlace(dent.place, dent.says(lex), dent.id == chosen) { chosen = dent.id }
            }
        }
        val dent = shown.firstOrNull { it.id == chosen }
        answerWith(dent?.id, dent?.text)
    }
}

private fun PaperDent.says(lex: Lexicon) = lex.text(P59Words.PRESSED, "text" to text)

/** Overhead there is nothing to say about any page. */
private fun PaperRelief.says(
    light: PaperLight?,
    lex: Lexicon,
): String {
    val dents = shown(LampSpot.of(light ?: return ""))
    return if (dents.isEmpty()) lex.text(P59Words.SMOOTH) else dents.joinToString(". ") { it.says(lex) }
}

private const val FILL = 1f
