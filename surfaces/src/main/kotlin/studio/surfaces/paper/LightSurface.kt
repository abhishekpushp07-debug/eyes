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
import androidx.compose.ui.geometry.Offset
import studio.render.fx.relief.Lamp
import studio.render.fx.relief.lampLight
import studio.render.fx.reliefRuns
import studio.script.model.words.P59Words
import studio.ui.kit.Studio
import studio.ui.phone.paper.LampSheet
import studio.ui.phone.paper.LampState
import studio.ui.phone.paper.LampView
import studio.ui.phone.paper.LitSheet
import studio.ui.phone.paper.TouchPlace
import studio.ui.phone.paper.pageHeard
import studio.ui.phone.paper.says

/** A page and a lamp. Nothing here says that there is something to find: only the light can. */
@Composable
internal fun PaperDesk.lightSurface(
    lamp: LampState = rememberSaveable(key, saver = LampState.Saver) { LampState() },
    first: String? = null,
) {
    val relief = question.held.relief ?: return
    var chosen by rememberSaveable(key) { mutableStateOf(first) }
    val shown by remember(relief, lamp) { derivedStateOf { relief.shown(lamp.spot) } }
    val start = if (pageHeard()) P59Words.START_LAMP else P59Words.START_LIGHT
    val overhead by remember(lamp) { derivedStateOf { lamp.at == Offset.Zero } }
    val light = lampLight(remember(lamp) { Lamp { lamp.at } }, relief.map.value, image)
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
        answerWith(dent?.id, dent?.text, start.takeIf { overhead })
    }
}

private const val FILL = 1f
