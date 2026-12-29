package studio.apps.files.calls

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import studio.apps.files.withRowChoice
import studio.script.model.words.P67Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons

@Composable
internal fun smallPrint(): TextStyle {
    val type = Studio.type
    return remember(type) { type.mono.copy(fontSize = type.meta.fontSize, lineHeight = type.meta.lineHeight) }
}

@Composable
internal fun RowScope.cell(
    value: String,
    letters: Int,
    modifier: Modifier = Modifier,
    ink: Color = faded(),
) {
    val inside = Modifier.padding(horizontal = Studio.dimens.space4)
    Text(value, modifier.weight(columnWidth(letters).value).then(inside), smallPrint(), ink)
}

/** What a column needs: its letters and half a gutter on each side, which the marker fills. */
@Composable
internal fun columnWidth(letters: Int): Dp {
    val letter = with(LocalDensity.current) { smallPrint().fontSize.toDp() } * LETTER
    return letter * letters + Studio.dimens.space8
}

/** What the form itself prints, paler than what was typed into it. */
@Composable
internal fun faded(): Color = Studio.colors.onPaper.copy(alpha = FADED)

/** One line of the paper. For a screen reader it is one thing with all its acts, for a finger every word is one. */
@Composable
internal fun LazyItemScope.callRow(
    paper: FoldedPaper,
    row: CallRow,
    state: CallState,
    perform: (CallAct) -> Unit,
) {
    val record = paper.record
    val words = Studio.lexicon
    val acts = remember(record, row, state) { record.acts(row, state) }
    val keep = acts.firstOrNull { it.second is CallAct.Keep }
    val kept = state.kept?.contains(row.number)
    withRowChoice(untouched) { open ->
        val act = { wanted: CallAct -> open(false).also { if (it) perform(wanted) } }
        val touch: (CallAct) -> Unit = { if (open(false)) perform(it) }
        Row(
            (if (Studio.motion.reduced) Modifier else Modifier.animateItem())
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .crease(row.folded > NONE)
                .then(
                    if (row.number ==
                        paper.found
                    ) {
                        Modifier.border(Studio.dimens.space2, Studio.colors.onPaper)
                    } else {
                        Modifier
                    },
                ).clearAndSetSemantics {
                    contentDescription = record.heard(row)
                    if (kept == true) stateDescription = words.text(P67Words.KEPT)
                    keep?.let { (name, wanted) -> onClick(name) { act(wanted) } }
                    customActions = acts.map { (name, wanted) -> CustomAccessibilityAction(name) { act(wanted) } }
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            mark(kept.takeIf { keep != null }) { keep?.let { touch(it.second) } }
            print(record, row, state, touch)
        }
    }
}

/** The margin of the paper: a pin where a row is kept, its outline where it can be. */
@Composable
private fun mark(
    kept: Boolean?,
    press: () -> Unit,
) {
    val touch = if (kept == null) Modifier else Modifier.clickable(onClick = press)
    Box(Modifier.size(Studio.dimens.minTouchTarget).then(touch), contentAlignment = Alignment.Center) {
        if (kept != null) {
            val ink = if (kept) Studio.colors.onPaper else faded()
            Icon(if (kept) Icons.PinFilled else Icons.Pin, null, Modifier.size(Studio.dimens.space16), ink)
        }
    }
}

@Composable
private fun RowScope.print(
    record: CallRecord,
    row: CallRow,
    state: CallState,
    act: (CallAct) -> Unit,
) {
    val air = Studio.dimens.space4
    val high =
        Modifier
            .heightIn(min = Studio.dimens.minTouchTarget)
            .fillMaxHeight()
            .padding(top = if (row.folded > NONE) air + air else air, bottom = air)
            .wrapContentHeight()
    val time = if (state.asked) Modifier.clickable { act(CallAct.Hold(row.number)) } else Modifier
    cell("${row.number}", record.digits, high)
    cell(row.time.format(), CLOCK, time.then(high), Studio.colors.onPaper)
    val marker = Studio.colors.accent.copy(alpha = MARKER)
    for (column in row.cells.indices) {
        val marked = if (state.touched.any { it.column == column }) Modifier.background(marker) else Modifier
        val fold = CallAct.Fold(Cell(row.number, column))
        val touch = if (row.says(column)) Modifier.clickable { act(fold) } else Modifier
        cell(row.shown(column, LINE), record.widths[column], touch.then(marked).then(high), Studio.colors.onPaper)
    }
}

/** One hairline between neighbours, two where rows lie folded away. */
@Composable
internal fun Modifier.crease(folded: Boolean): Modifier {
    val ink = Studio.colors.onPaper.copy(alpha = RULE)
    val gap = Studio.dimens.space4
    return drawBehind {
        drawLine(ink, Offset.Zero, Offset(size.width, Offset.Zero.y))
        if (folded) drawLine(ink, Offset(Offset.Zero.x, gap.toPx()), Offset(size.width, gap.toPx()))
    }
}

private val untouched: (Boolean) -> Unit = {}
private const val NONE = 0
internal const val CLOCK = 5
private const val FADED = .7f
private const val MARKER = .35f
private const val RULE = .2f

/** A little more than the letter itself, or a number of two digits breaks in the middle. */
private const val LETTER = 0.64f
