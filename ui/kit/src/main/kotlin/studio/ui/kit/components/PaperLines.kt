package studio.ui.kit.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.ui.kit.Studio

/** The bracket needs this much room beside the lines. */
public val PaperMargin: Dp get() = MARGIN_DP.dp

/** The spaces between the lines of a paper, while somebody asks for one. Space 0 lies between the first two lines. */
@Immutable
public class PaperGaps(
    public val marked: Int?,
    /** What a screen reader says. Null where two lines have nothing between them. */
    public val label: (Int) -> String?,
    public val mark: (Int) -> Unit,
)

/**
 * Lines on paper, each standing on its rule, behind a margin. With [gaps] the space between two of them can be pressed wherever it
 * is nearer than any other, 48 dp and more, and a bracket in the margin takes both lines. No space looks like a gap: that
 * is for the reader to see. [above] is for what stands over a line from edge to edge, such as the head of a page.
 */
@Composable
public fun PaperLines(
    count: Int,
    gaps: PaperGaps?,
    modifier: Modifier = Modifier,
    above: @Composable (Int) -> Unit = {},
    line: @Composable (Int) -> Unit,
) {
    val places = remember(count) { LinePlaces(count) }
    val bracket = rememberBracket(gaps?.marked) { places.writing[it] to places.writing[it.inc()] }
    val ink = Studio.colors.onPaper
    Layout(
        content = {
            repeat(count) { index ->
                val order = index.toFloat()
                Box(Modifier.semantics { traversalIndex = order - HEAD }) { above(index) }
                Box(Modifier.heightIn(min = TOUCH_DP.dp).semantics { traversalIndex = order }, Alignment.BottomStart) {
                    line(index)
                }
            }
            val spaces = if (gaps == null) NOTHING else count.dec()
            repeat(spaces) { index ->
                paperGap(index, checkNotNull(gaps)) { bracket.finger = it + places.middle[index] }
            }
        },
        modifier = modifier.semantics { isTraversalGroup = true }.drawBehind { paper(places, bracket, ink) },
        measurePolicy = { all, limits -> stand(all, limits, places) },
    )
}

private fun MeasureScope.stand(
    all: List<Measurable>,
    limits: Constraints,
    places: LinePlaces,
): MeasureResult {
    val margin = PaperMargin.roundToPx()
    val width = (limits.maxWidth - margin).coerceAtLeast(NOTHING)
    val written = places.tops.size
    val lines =
        all.take(written).mapIndexed { index, it ->
            val room = if (index.isLine()) width else limits.maxWidth
            it.measure(Constraints(minWidth = room, maxWidth = room))
        }
    val height = places.stand(lines.map { it.height })
    val rise = RISE_DP.dp.toPx()
    for (index in places.writing.indices) {
        // The bracket bites where the writing is. A line in several rows begins at its top.
        val base = lines[(index + index).inc()][FirstBaseline].takeIf { it != AlignmentLine.Unspecified }
        places.writing[index] = base?.let { places.tops[(index + index).inc()] + it - rise } ?: places.middle[index]
    }
    val spaces =
        all.drop(written).mapIndexed { index, space ->
            space.measure(Constraints.fixed(limits.maxWidth, places.between(index)))
        }
    return layout(limits.maxWidth, maxOf(height, limits.minHeight)) {
        lines.forEachIndexed { index, line -> line.place(if (index.isLine()) margin else NOTHING, places.tops[index]) }
        spaces.forEachIndexed { index, space -> space.place(NOTHING, places.middle[index].toInt()) }
    }
}

/**
 * A finger may press anywhere between the two lines. A screen reader finds the space at the edge of the paper, where the
 * bracket stands: it leaves out what lies wholly under something else, and that would be every line in the middle.
 */
@Composable
private fun paperGap(
    index: Int,
    gaps: PaperGaps,
    touch: (Float) -> Unit,
) {
    val label = gaps.label(index) ?: return Box(Modifier)
    val mark = rememberUpdatedState(gaps.mark)
    val press =
        Modifier.pointerInput(index) {
            detectTapGestures {
                touch(it.y)
                mark.value(index)
            }
        }
    Box(Modifier.fillMaxSize().then(press)) {
        Box(
            Modifier.width(TOUCH_DP.dp).fillMaxHeight().semantics {
                traversalIndex = index + HEAD
                contentDescription = label
                role = Role.Button
                selected = gaps.marked == index
                onClick {
                    mark.value(index)
                    true
                }
            },
        )
    }
}

/** Everything above a line comes before it. */
private fun Int.isLine() = this % PAIR != NOTHING

/** Where everything stands, from the top. Laid out before it is drawn, in the same frame. */
private class LinePlaces(
    private val count: Int,
) {
    /** What stands above a line, and the line, in turns. */
    val tops = IntArray(count + count)
    val middle = FloatArray(count)
    val rule = FloatArray(count)
    val writing = FloatArray(count)

    /** Returns the height of them all. */
    fun stand(heights: List<Int>): Int {
        var y = NOTHING
        heights.forEachIndexed { at, height ->
            tops[at] = y
            y += height
        }
        repeat(count) { index ->
            val at = (index + index).inc()
            rule[index] = (tops[at] + heights[at]).toFloat()
            middle[index] = tops[at] + heights[at] / HALF
        }
        return y
    }

    fun between(gap: Int): Int = (middle[gap.inc()] - middle[gap]).toInt()
}

private fun DrawScope.paper(
    places: LinePlaces,
    bracket: PaperBracket,
    ink: Color,
) {
    val margin = PaperMargin.toPx()
    for (y in places.rule) drawLine(ink.copy(RULE_ALPHA), Offset(margin, y), Offset(size.width, y), RULE_DP.dp.toPx())
    val gap = bracket.gap?.takeIf { it.inc() < places.middle.size } ?: return
    val from = places.writing[gap]
    val to = places.writing[gap.inc()]
    val now = bracket.span(from, to)
    val x = margin * BRACKET
    val thick = BRACKET_DP.dp.toPx()

    fun draw(
        start: Offset,
        end: Offset,
    ) = drawLine(ink, start, end, thick, StrokeCap.Round)
    draw(Offset(x, now.start), Offset(x, now.endInclusive))
    val bite = Offset(margin * BITE, Offset.Zero.y)
    if (now.start <= from) draw(Offset(x, from), Offset(x, from) + bite)
    if (now.endInclusive >= to) draw(Offset(x, to), Offset(x, to) + bite)
}

private const val NOTHING = 0
private const val HALF = 2f
private const val HEAD = 0.5f
private const val TOUCH_DP = 48
private const val MARGIN_DP = 32
private const val PAIR = 2
private const val RISE_DP = 5
private const val BRACKET = 0.4f
private const val BITE = 0.4f
private const val BRACKET_DP = 2.5f
private const val RULE_DP = 1
private const val RULE_ALPHA = 0.18f
