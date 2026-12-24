package studio.surfaces.clock

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import studio.kernel.StoryInstant
import studio.script.model.LexKeys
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
) {
    val question = action.question ?: return
    val rows = action.statements
    val points = action.points
    val first = action.first
    Column(modifier) {
        LazyColumn(Modifier.weight(FILL)) {
            item {
                BasicText(question.prompt, Modifier.padding(INSET.dp).semantics { heading() }, style.title)
            }
            itemsIndexed(rows) { number, statement ->
                statementRow(statement, number, action, style, first)
            }
            itemsIndexed(question.options) { index, row ->
                style.action.clockButton(row.label, enabled = !row.tried) { action.choose(index) }
            }
        }
        if (points.isNotEmpty()) clockAxis(points, first, action, style)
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
    val intervals = clock.intervals
    var first by mutableStateOf(clock.start)
        private set

    fun choose(index: Int) = clock.choose(index)

    fun rowAllowed(index: Int) = clock.rowAllowed(index)

    fun row(index: Int) = clock.row(index)

    private fun changed() {
        first = clock.start
    }

    fun begin(dot: ClockDot): Boolean = clock.selectStart(dot).also { if (it) changed() }

    fun end(dot: ClockDot): Boolean = clock.selectEnd(dot).also { if (it) changed() }

    fun tap(dot: ClockDot) {
        if (clock.tap(dot)) changed()
    }

    fun drag(
        from: ClockDot,
        to: ClockDot,
    ) {
        if (clock.drag(from, to)) changed()
    }
}

@Composable
private fun statementRow(
    row: ClockStatement,
    index: Int,
    action: ClockAction,
    style: ClockStyle,
    first: ClockDot?,
) {
    if (action.rowAllowed(index)) {
        style.action.clockButton(row.text) { action.row(index) }
    } else {
        BasicText(row.text, Modifier.padding(INSET.dp), style.body)
    }
    row.date?.let { BasicText(it.format(), Modifier.padding(horizontal = INSET.dp), style.body) }
    for (time in listOfNotNull(row.at, row.until).distinct()) {
        val point = ClockDot(index, time)
        if (action.intervals) {
            val text = time.stamp()
            val words = Studio.lexicon
            val controls =
                Modifier.semantics {
                    selected = first == point
                    customActions =
                        listOf(
                            CustomAccessibilityAction(words.text(LexKeys.CLOCK_START)) { action.begin(point) },
                            CustomAccessibilityAction(words.text(LexKeys.CLOCK_END)) { action.end(point) },
                        )
                }
            style.action.clockButton(text, controls, style.selectTime) {
                action.tap(point)
            }
        } else {
            BasicText(time.stamp(), Modifier.padding(horizontal = INSET.dp), style.body)
        }
    }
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

private const val FILL = 1f
private const val INSET = 12
private const val MIN_TOUCH = 48
