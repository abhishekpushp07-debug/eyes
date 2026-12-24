package studio.apps.ledger.page

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.PersistentList

@Immutable
internal data class PageInk(
    val paper: Color,
    val rule: Color,
    val selection: Color,
    val prose: TextStyle,
    val handwriting: TextStyle,
)

internal class PageActions(
    val selection: Int?,
    val announce: (Int, Int, String?) -> String,
    val activate: (Int) -> Unit,
    val targets: SnapshotStateMap<Int, Rect>,
)

/** A null action owner makes signed and archived pages read-only. */
@Composable
internal fun renderDayPage(
    page: LedgerPage,
    words: PersistentList<String?>,
    ink: PageInk,
    actions: PageActions?,
    modifier: Modifier = Modifier,
) {
    require(words.size == page.blanks)
    val minimum = with(LocalDensity.current) { TOUCH_DP.dp.roundToPx() }
    val metrics = pageMetrics(page, ink, minimum)
    Column(modifier.background(ink.paper)) {
        BasicText(page.date, style = ink.prose)
        Layout(
            content = { renderPageRuns(page, words, ink, actions) },
            modifier =
                Modifier.fillMaxWidth().drawBehind {
                    val step = TOUCH_DP.dp.toPx()
                    var y = step
                    val tint = ink.prose.color.copy(alpha = RULE_ALPHA)
                    while (y <= size.height) {
                        drawLine(tint, Offset(EMPTY.toFloat(), y), Offset(size.width, y))
                        y += step
                    }
                },
        ) { children, constraints ->
            val boxes = metrics.boxes(constraints.maxWidth)
            val runs =
                children.mapIndexed { index, child ->
                    child.measure(Constraints.fixedWidth(boxes[index].widthPx))
                }
            val height = (runs.maxOfOrNull { it.height } ?: minimum).coerceAtLeast(minimum)
            val lines = boxes.lastOrNull()?.line?.inc() ?: EMPTY
            layout(constraints.maxWidth, height * lines) {
                runs.forEachIndexed { i, run ->
                    val box = boxes[i]
                    run.placeRelative(box.offsetPx, box.line * height + (height - run.height) / HALF)
                }
            }
        }
    }
}

@Composable
private fun pageMetrics(
    page: LedgerPage,
    ink: PageInk,
    minimum: Int,
): PageLayout {
    val measurer = rememberTextMeasurer()
    return remember(page.runs, page.bank, ink, measurer, minimum) {
        PageLayout(
            runs = page.runs,
            bank = page.bank,
            measureText = { measurer.measure(it, ink.prose, softWrap = false).size.width },
            measureEntry = {
                val width = measurer.measure(it, ink.handwriting, softWrap = false).size.width
                width.coerceAtLeast(minimum)
            },
        )
    }
}

@Composable
private fun renderPageRuns(
    page: LedgerPage,
    words: PersistentList<String?>,
    ink: PageInk,
    actions: PageActions?,
) {
    for ((index, run) in page.runs.withIndex()) {
        when (run) {
            PageRun.LineBreak -> {
                continue
            }

            is PageRun.Text -> {
                BasicText(run.value, style = ink.prose, softWrap = false)
            }

            is PageRun.Blank -> {
                renderGap(
                    run.position,
                    words,
                    actions,
                    ink,
                    page.runs.getOrNull(index.inc()).closesWord(),
                )
            }
        }
    }
}

@Composable
private fun renderGap(
    index: Int,
    words: PersistentList<String?>,
    actions: PageActions?,
    ink: PageInk,
    beforePunctuation: Boolean,
) {
    val word = words.getOrNull(index)
    val active = actions?.selection == index
    val style =
        Modifier
            .heightIn(min = TOUCH_DP.dp)
            .background(if (active) ink.selection.copy(alpha = SELECT_ALPHA) else Color.Transparent)
            .drawBehind {
                drawLine(ink.rule, Offset(EMPTY.toFloat(), size.height), Offset(size.width, size.height))
            }
    val input =
        if (actions == null) {
            Modifier
        } else {
            editableGap(index, actions, actions.announce(index.inc(), words.size, word), active)
        }
    val alignment = if (beforePunctuation) Alignment.CenterEnd else Alignment.Center
    Box(style.then(input), contentAlignment = alignment) {
        handwrittenWord(word, actions != null, ink)
    }
}

@Composable
private fun editableGap(
    index: Int,
    actions: PageActions,
    description: String,
    active: Boolean,
): Modifier {
    DisposableEffect(index, actions.targets) {
        onDispose { actions.targets.remove(index) }
    }
    return Modifier
        .onGloballyPositioned { actions.targets[index] = it.boundsInRoot() }
        .clickable { actions.activate(index) }
        .clearAndSetSemantics {
            contentDescription = description
            selected = active
            role = Role.Button
            onClick {
                actions.activate(index)
                true
            }
        }
}

private const val TOUCH_DP = 48
private const val HALF = 2
private const val EMPTY = 0

private const val RULE_ALPHA = 0.13f
private const val SELECT_ALPHA = 0.36f
