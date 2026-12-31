package studio.surfaces.clock

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import studio.kernel.StoryInstant
import studio.script.model.LexKeys
import studio.script.model.ir.VisibleInfo
import studio.ui.kit.Studio

/** Theme roles and the accessible action label come from the owner of this presentation. */
@Immutable
internal data class ClockStyle(
    val title: TextStyle,
    val body: TextStyle,
    val action: TextStyle,
    val selectTime: String,
    val minutes: String,
)

/** Recompose on the current session and directory projections. The axis stays outside the scrolling rows. */
@Composable
internal fun clockPanel(
    action: ClockAction,
    style: ClockStyle,
    modifier: Modifier = Modifier,
    renderInfo: (@Composable (VisibleInfo) -> Unit)? = null,
) {
    val question = action.question ?: return
    val rows = action.statements
    val points = action.points
    val group = action.groupPage()
    val list = rememberLazyListState()
    val selected = action.first?.takeUnless { action.intervals }
    val embedded = group != null && renderInfo != null
    list.followSelection(selected, embedded)
    Column(modifier) {
        LazyColumn(Modifier.weight(FILL), state = list) {
            item(contentType = "question") {
                BasicText(question.prompt, Modifier.padding(INSET.dp).semantics { heading() }, style.title)
            }
            if (group != null && renderInfo != null) {
                item(contentType = "info") { renderInfo(group) }
            } else {
                itemsIndexed(rows, contentType = { _, _ -> "statement" }) { number, statement ->
                    statementRow(statement, number, action, style)
                }
            }
            itemsIndexed(question.options, contentType = { _, _ -> "answer" }) { index, row ->
                style.action.clockButton(row.label, enabled = !row.tried) { action.choose(index) }
            }
        }
        if (embedded && selected != null) clockPreview(rows[selected.statement].text, selected, style)
        if (points.isNotEmpty()) clockAxis(points, action, style)
    }
}

@Composable
private fun LazyListState.followSelection(
    selected: ClockDot?,
    embedded: Boolean,
) {
    LaunchedEffect(selected, embedded) {
        if (selected != null && !embedded) {
            val index = selected.statement.inc()
            if (layoutInfo.visibleItemsInfo.none { it.index == index }) scrollToItem(index)
        }
    }
}

/** A read-only group page keeps its own layout. Mirror the selected row next to the fixed axis. */
@Composable
private fun clockPreview(
    text: String,
    point: ClockDot,
    style: ClockStyle,
) {
    Column(Modifier.fillMaxWidth().background(Studio.colors.surface2).padding(INSET.dp)) {
        BasicText(point.at.stamp(), style = style.body)
        BasicText(text, style = style.body, overflow = TextOverflow.Ellipsis, maxLines = PREVIEW_LINES)
    }
}

/** The plugin replaces this model at every reveal boundary. Selection alone changes within it. */
@Stable
internal class ClockAction(
    private val clock: ClockQuestion,
) {
    val question = clock.question
    val statements = clock.statements
    val points = clock.dots
    private val events = points.groupBy(ClockDot::statement)
    val intervals = clock.intervals
    var first by mutableStateOf(clock.start)
        private set

    var last by mutableStateOf<ClockDot?>(null)
        private set

    fun groupPage() = clock.groupPage()

    fun times(index: Int) = events[index].orEmpty()

    fun choose(index: Int) = clock.choose(index)

    fun rowAllowed(index: Int) = clock.rowAllowed(index)

    fun row(index: Int) = clock.row(index)

    fun begin(dot: ClockDot): Boolean =
        clock.selectStart(dot).also { accepted ->
            if (accepted) select(clock.start)
        }

    fun end(dot: ClockDot): Boolean =
        clock.selectEnd(dot).also { accepted ->
            if (accepted) select(first, dot)
        }

    /** A statement marker never chooses an answer in row or deduction mode. */
    fun previewStatement(dot: ClockDot) {
        if (!intervals && dot in clock.dots) select(dot.takeUnless { first == dot })
    }

    fun tap(dot: ClockDot) {
        val start = clock.start
        if (!clock.tap(dot)) return
        if (start != null && dot != start && clock.start == null) select(start, dot) else select(clock.start)
    }

    fun drag(
        from: ClockDot,
        to: ClockDot,
    ) {
        if (clock.drag(from, to)) select(from, to)
    }

    private fun select(
        from: ClockDot?,
        to: ClockDot? = null,
    ) {
        first = from
        last = to
    }
}

@Composable
private fun statementRow(
    row: ClockStatement,
    index: Int,
    action: ClockAction,
    style: ClockStyle,
) {
    val marked = action.first?.statement == index || action.last?.statement == index
    val fill = if (marked) Studio.colors.surface2 else Studio.colors.surface1
    val line = Modifier.fillMaxWidth().padding(vertical = Studio.dimens.space4).background(fill)
    val point = action.times(index).firstOrNull()
    val mark =
        if (!action.intervals && point != null) {
            line.semantics { selected = marked }.clickable(
                onClickLabel = style.selectTime,
            ) { action.previewStatement(point) }
        } else {
            line
        }
    Column(mark) {
        if (action.rowAllowed(index)) {
            style.action.clockButton(row.text) { action.row(index) }
        } else {
            BasicText(row.text, Modifier.padding(INSET.dp), style.body)
        }
        val inset = Modifier.padding(horizontal = INSET.dp).padding(bottom = Studio.dimens.space8)
        row.date?.let { BasicText(it.format(), inset, style.body) }
        action.statementTimes(index, style, inset)
    }
}

@Composable
private fun ClockAction.statementTimes(
    index: Int,
    style: ClockStyle,
    inset: Modifier,
) {
    val points = times(index)
    if (points.isEmpty()) return
    val day = points.first().at.date
    val sameDay = points.last().at.date == day
    if (intervals) {
        if (sameDay) BasicText(day.format(), Modifier.padding(horizontal = INSET.dp), style.body)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            points.forEachIndexed { position, point ->
                if (position != FIRST) BasicText("–", style = style.body)
                endpoint(point, this@statementTimes, style, sameDay, Modifier.weight(FILL))
            }
        }
    } else {
        val start = points.first().at.stamp()
        val end = points.last().at
        val stamp = if (sameDay) end.clock.format() else end.stamp()
        val range = Studio.lexicon.text(LexKeys.CLOCK_RANGE, "start" to start, "end" to stamp)
        BasicText(if (points.size == SINGLE) start else range, inset, style.body)
    }
}

@Composable
private fun endpoint(
    point: ClockDot,
    action: ClockAction,
    style: ClockStyle,
    sameDay: Boolean,
    modifier: Modifier,
) {
    val words = Studio.lexicon
    val selectedPoint = point == action.first || point == action.last
    val fill = if (selectedPoint) Studio.colors.surface3 else Studio.colors.surface1
    val controls =
        modifier.background(fill).semantics {
            selected = selectedPoint
            customActions =
                listOf(
                    CustomAccessibilityAction(words.text(LexKeys.CLOCK_START)) { action.begin(point) },
                    CustomAccessibilityAction(words.text(LexKeys.CLOCK_END)) { action.end(point) },
                )
        }
    val text = if (sameDay) point.at.clock.format() else point.at.stamp()
    style.action.clockButton(text, controls, style.selectTime) { action.tap(point) }
}

private fun StoryInstant.stamp() = date.format() + "  " + clock.format()

@Composable
private fun TextStyle.clockButton(
    text: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    enabled: Boolean = true,
    action: () -> Unit,
) {
    val button =
        modifier
            .fillMaxWidth()
            .sizeIn(minHeight = MIN_TOUCH.dp)
            .clickable(enabled, onClickLabel = label, role = Role.Button, onClick = action)
            .padding(INSET.dp)
    BasicText(text, button, style = this)
}

private const val PREVIEW_LINES = 2
private const val FIRST = 0
private const val SINGLE = 1
private const val FILL = 1f
private const val INSET = 12
private const val MIN_TOUCH = 48
