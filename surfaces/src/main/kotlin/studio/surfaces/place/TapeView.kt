package studio.surfaces.place

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.kernel.Lexicon
import studio.render.scene3d.api.PicturePoint
import studio.render.scene3d.api.PlaceSight
import studio.render.scene3d.api.ScenePoint
import studio.script.model.words.P54Words
import studio.script.model.words.P68Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.phone.plan.PlanLayout

private const val WHOLE = 1f
private const val EVEN = 0

/** Two ends with their names. What an old length says takes one more. */
private const val READING_LINES = 3

/** A row of buttons. */
private const val KEPT_HEIGHT = 48
private const val REST = 0f
private const val NO_TOUCH = 0
private const val SHAKE_MS = 240
private const val TO_THE_LEFT_MS = 60
private const val TO_THE_RIGHT_MS = 150
private const val WORD_MS = 1_500L

/** The old length over the new one, in the model, in a round and in a still. */
internal fun DrawScope.beam(
    old: Laid,
    ends: List<ScenePoint>,
    sight: PlaceSight,
    pen: MarkPen,
) {
    val (first, second) = ends
    val end = old.end(first, second)
    val lies = sight.line(first, if (old.over > EVEN) second else end)
    val hangs = if (old.over > EVEN) sight.line(second, end) else null
    beam(lies?.on(size), hangs?.on(size), pen)
}

/** The tape on the drawing of a floor. */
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

/**
 * What the tape says, and what can be done with it. Every deed is a button, so nothing here needs a steady hand. A length
 * stands here once: while he holds one that he has kept, its row waits. Without a place for one more he reads what to do.
 */
@Composable
internal fun TapeBar(
    tape: Tape,
    kept: List<KeptTape>,
    shelf: TapeShelf,
    onShelf: (TapeShelf) -> Unit,
    start: String = P68Words.TAPE_START,
) {
    val words = Studio.lexicon
    val gap = Arrangement.spacedBy(Studio.dimens.space8)
    Column(
        Modifier.fillMaxWidth().background(Studio.colors.surface1).padding(horizontal = Studio.dimens.space16),
        verticalArrangement = gap,
    ) {
        val before = before(tape)
        val name = (before ?: tape).evidence
        Row(inSight(tape.takeIf { it.ends.isNotEmpty() }), gap, Alignment.CenterVertically) {
            val lines = if (shelf.carried == null) READING_LINES else READING_LINES.inc()
            val said = listOfNotNull(tape, before).joinToString("\n") { it.said(words, start) }
            Steady(said, lines, Modifier.weight(WHOLE), heard = if (name in shelf.names) words.kept(said) else null)
            when {
                name == null || shelf.refuses(name) -> Unit
                name in shelf.names -> QuietButton(words.text(P68Words.DROP), { onShelf(shelf.drop(name)) })
                else -> QuietButton(words.text(P68Words.KEEP), { onShelf(shelf.keep(name)) })
            }
        }
        NoPlace(shelf.refuses(name))
        // One of them stands there whole and the next one shows its head, whatever the size of the letters is.
        val line =
            with(LocalDensity.current) {
                Studio.type.label.lineHeight
                    .toDp()
            }
        Column(Modifier.heightIn(max = KEPT_HEIGHT.dp + line * READING_LINES).then(scrolls())) {
            for (old in kept.filter { it.name != name }) {
                TapeRow(
                    old,
                    old.name == shelf.carried,
                    { onShelf(shelf.carry(old.name)) },
                    { onShelf(shelf.drop(old.name)) },
                )
            }
        }
    }
}

private fun Lexicon.kept(said: String) = "$said. ${text(P54Words.KEPT)}"

@Composable
private fun NoPlace(refuses: Boolean) {
    if (!refuses) return
    Text(Studio.lexicon.text(P68Words.FULL), Modifier.liveRegion(polite = true), Studio.type.label)
}

/**
 * A third cross begins a new length. The one he has just read stays in the line and can be kept until the new one is there.
 * What an old length said about it does not stay: that one can be taken off meanwhile.
 */
@Composable
private fun before(tape: Tape): Tape? {
    var last by remember { mutableStateOf<Tape?>(null) }
    SideEffect { if (tape.reading != null) last = tape.copy(laid = null) }
    return last.takeIf { tape.reading == null }
}

/** The words are always whole. The buttons go under them when there is no room beside them. */
@Composable
private fun TapeRow(
    old: KeptTape,
    lies: Boolean,
    onCarry: () -> Unit,
    onDrop: () -> Unit,
) {
    val words = Studio.lexicon
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(old.text, style = Studio.type.label)
        Row(horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space8)) {
            QuietButton(words.text(if (lies) P68Words.PUT_DOWN else P68Words.CARRY), onCarry)
            QuietButton(words.text(P68Words.DROP), onDrop)
        }
    }
}

/**
 * One word for a finger that found nothing. [misses] counts them, so that the second one is seen as well, and with none
 * the word goes at once.
 */
@Composable
internal fun NothingThere(
    misses: Int,
    modifier: Modifier = Modifier,
) {
    var shown by remember { mutableStateOf(false) }
    val aside = remember { Animatable(REST) }
    val calm = Studio.reduceMotion
    LaunchedEffect(misses) {
        shown = misses != NO_TOUCH
        if (!shown) return@LaunchedEffect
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
