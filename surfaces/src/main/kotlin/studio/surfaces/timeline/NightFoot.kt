package studio.surfaces.timeline

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import studio.script.model.words.P67Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.QuietButton

/** What a thumb needs without spreading two fingers. The button at the right waits for something in his hand. */
@Composable
internal fun nightFoot(
    view: NightView,
    glide: NightGlide,
    asList: Boolean,
    change: () -> Unit,
    deeds: NightDeeds,
) {
    val words = Studio.lexicon
    // Long words or large letters put what he hands in under the rest, and nothing is pushed off the screen.
    FlowRow(
        Modifier.fillMaxWidth().padding(Studio.dimens.space8).heightIn(min = HIGH.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val name = words.text(if (asList) P67Words.AS_LINE else P67Words.AS_LIST)
            QuietButton(name, change, Modifier.weight(REST, fill = false))
            if (!asList) {
                step(view, glide, nearer = false)
                step(view, glide, nearer = true)
            }
        }
        deeds.of(view.marks.handed, view.marks.holding.things)?.let {
            PrimaryButton(words.text(it.word), it.act, enabled = view.turns.turning == null)
        }
    }
}

/** The arrows go the way of the two fingers. */
@Composable
private fun step(
    view: NightView,
    glide: NightGlide,
    nearer: Boolean,
) {
    val more by remember(view, nearer) { derivedStateOf { view.axis?.steps(nearer) == true } }
    val ink = Studio.colors.onSurfaceMedium
    val says = Studio.lexicon.text(if (nearer) P67Words.CLOSER else P67Words.FURTHER)
    Pressable({ glide.step(nearer) }, enabled = more, description = says) {
        Canvas(Modifier.padding(Studio.dimens.space12).size(Studio.dimens.space24)) {
            arrow(ink, up = true, tip = if (nearer) FAR else NEAR)
            arrow(ink, up = false, tip = if (nearer) FAR else NEAR)
        }
    }
}

/** An arrow head in the upper or the lower half. Its [tip] lies that far from the middle. */
private fun DrawScope.arrow(
    ink: Color,
    up: Boolean,
    tip: Float,
) {
    val way = if (up) UP else DOWN
    val wing = if (tip == FAR) FAR - WING else NEAR + WING
    val point = center + Offset(MIDDLE, (tip * way).dp.toPx())
    for (side in listOf(-WING, WING)) {
        drawLine(ink, point, center + Offset(side.dp.toPx(), (wing * way).dp.toPx()), THIN.dp.toPx(), StrokeCap.Round)
    }
}

private const val HIGH = 48
private const val REST = 1f
private const val UP = -1
private const val DOWN = 1
private const val MIDDLE = 0f
private const val FAR = 9f
private const val NEAR = 2.5f
private const val WING = 4.5f
private const val THIN = 1.5f
