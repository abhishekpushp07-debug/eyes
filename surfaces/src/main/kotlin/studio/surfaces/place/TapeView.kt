package studio.surfaces.place

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import studio.render.scene3d.api.PicturePoint
import studio.render.scene3d.api.PlaceSight
import studio.script.model.scene.PlaceRef
import studio.script.model.words.P68Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.phone.plan.PlanLayout

private const val WHOLE = 1f
private const val EVEN = 0
private const val REST = 0f
private const val NO_TOUCH = 0
private const val SHAKE_MS = 240
private const val TO_THE_LEFT_MS = 60
private const val TO_THE_RIGHT_MS = 150
private const val WORD_MS = 1_500L

/** The old length over the new one, in the model, in a round and in a still. */
internal fun DrawScope.laid(
    place: PlaceRef,
    tape: Tape,
    sight: PlaceSight,
    pen: MarkPen,
) {
    val old = tape.laid ?: return
    val (first, second) = tape.ends.map { place.point(it.at) }
    val end = old.end(first, second)
    val lies = sight.line(first, if (old.over > EVEN) second else end)
    val hangs = if (old.over > EVEN) sight.line(second, end) else null
    beam(lies?.on(size), hangs?.on(size), pen)
}

/** The same tape on the drawing of a floor. */
internal fun DrawScope.tape(
    tape: Tape,
    layout: PlanLayout,
    number: String,
    pen: MarkPen,
) {
    val ends = tape.ends.map { layout.toPicture(it.at.at) }
    if (tape.reading == null) return ends.forEach { dot(it, pen) }
    val (first, second) = ends
    line(first, second, pen)
    tape.laid?.let { old ->
        val end = old.end(first, second)
        val hangs = second to end
        beam(first to if (old.over > EVEN) second else end, hangs.takeIf { old.over > EVEN }, pen)
    }
    ends.forEach { dot(it, pen) }
    reading(number, first, second, pen)
}

private fun Pair<PicturePoint, PicturePoint>.on(size: Size) = first.on(size) to second.on(size)

private fun PicturePoint.on(size: Size) = Offset((x * size.width).toFloat(), (y * size.height).toFloat())

/**
 * The old length is a beam that lies on the new line. What [hangs] over the edge has the colour of what does not fit, and
 * a beam that is too short leaves the line bare. Nobody has to read to see it.
 */
private fun DrawScope.beam(
    lies: Pair<Offset, Offset>?,
    hangs: Pair<Offset, Offset>?,
    pen: MarkPen,
) {
    val parts = listOf(lies to pen.colors.pin, hangs to pen.colors.danger)
    for ((part, _) in parts) part?.let { (from, to) -> drawLine(pen.colors.surface0, from, to, pen.beam + pen.halo) }
    for ((part, color) in parts) part?.let { (from, to) -> drawLine(color, from, to, pen.beam) }
    lies?.let { (from, to) -> drawLine(pen.colors.link, from, to, pen.halo) }
}

/** What the tape says, and what can be done with it. Every deed is a button, so nothing here needs a steady hand. */
@Composable
internal fun TapeBar(
    tape: Tape,
    kept: List<KeptTape>,
    shelf: TapeShelf,
    onShelf: (TapeShelf) -> Unit,
    modifier: Modifier = Modifier,
) {
    val words = Studio.lexicon
    val side = Studio.dimens.space16
    Column(modifier.fillMaxWidth().background(Studio.colors.surface1).padding(side, Studio.dimens.space8)) {
        val name = tape.evidence
        TapeRow(tape.said(words), Modifier.liveRegion(polite = true)) {
            if (name != null && name !in shelf.names) {
                QuietButton(words.text(P68Words.KEEP), { onShelf(shelf.keep(name)) })
            }
        }
        for (old in kept) {
            TapeRow(old.text) {
                val deed = if (old.name == shelf.carried) P68Words.PUT_DOWN else P68Words.CARRY
                QuietButton(words.text(deed), { onShelf(shelf.carry(old.name)) })
                QuietButton(words.text(P68Words.DROP), { onShelf(shelf.drop(old.name)) })
            }
        }
    }
}

@Composable
private fun TapeRow(
    text: String,
    modifier: Modifier = Modifier,
    deeds: @Composable () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, modifier.weight(WHOLE), style = Studio.type.label)
        deeds()
    }
}

/** One word for a finger that found nothing. [misses] counts them, so that the second one is seen as well. */
@Composable
internal fun NothingThere(
    misses: Int,
    modifier: Modifier = Modifier,
) {
    var shown by remember { mutableStateOf(false) }
    val aside = remember { Animatable(REST) }
    val calm = Studio.reduceMotion
    LaunchedEffect(misses) {
        if (misses == NO_TOUCH) return@LaunchedEffect
        shown = true
        if (!calm) aside.animateTo(REST, shake)
        delay(WORD_MS)
        shown = false
    }
    if (!shown) return
    val far = Studio.dimens.space8
    Text(
        Studio.lexicon.text(P68Words.NOTHING),
        modifier
            .liveRegion(polite = true)
            .graphicsLayer { translationX = aside.value * far.toPx() }
            .background(Studio.colors.surface0, Studio.shapes.pill)
            .padding(horizontal = Studio.dimens.space12, vertical = Studio.dimens.space4),
        style = Studio.type.label,
    )
}

private val shake =
    keyframes {
        durationMillis = SHAKE_MS
        -WHOLE at TO_THE_LEFT_MS
        WHOLE at TO_THE_RIGHT_MS
    }
