package studio.apps.files.log

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.launch
import studio.apps.files.evidenceButton
import studio.apps.files.readerColumn
import studio.apps.files.record.recordScreen
import studio.apps.files.rememberAnswer
import studio.apps.files.withRowChoice
import studio.engine.query.Ledgers
import studio.kernel.AssetId
import studio.kernel.StoryClock
import studio.script.model.LexKeys
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target
import studio.script.model.story.RecordKind
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.LocalArgumentLinks

internal class LogAnswers(
    val row: ((Target) -> Unit)? = null,
    val gap: ((Target) -> Unit)? = null,
)

/** How a register opens: its headings, what it is a register of, and a row that is chosen already. */
@Immutable
internal class LogFace(
    val headers: ImmutableList<String>,
    val kind: RecordKind? = null,
    val initialRow: Int? = null,
)

private class RegisterSelection(
    viewer: LogViewer<Int>,
) {
    val first = viewer.first
    val second = viewer.second
}

/** Every choice is a new selection, so that a button of an earlier one cannot send this one. */
private class RegisterChoice(
    private val viewer: LogViewer<Int>,
) {
    var selection by mutableStateOf(RegisterSelection(viewer))
        private set

    fun gap(): Pair<StoryClock, StoryClock>? =
        viewer.gap()?.let { StoryClock(it.first.mod(DAY)) to StoryClock(it.second.mod(DAY)) }

    /** A row of the table. Two that follow each other are the time between them. */
    fun row(
        number: Int,
        gap: Boolean,
    ) {
        if (gap) viewer.select(NONE)
        viewer.select(number)
        if (gap) viewer.select(number.inc())
        selection = RegisterSelection(viewer)
    }

    /** A place in the drawing. It always means one row. */
    fun place(number: Int) {
        viewer.select(NONE)
        row(number, gap = false)
    }
}

@Composable
internal fun logScreen(
    file: AssetId,
    rows: ImmutableList<LogEntry>,
    face: LogFace,
    answers: LogAnswers = LogAnswers(),
) {
    val page = remember(rows, face.kind) { RegisterPage(rows, face.kind) }
    val choice = remember(file, rows, face.initialRow) { RegisterChoice(logView(rows, face.initialRow)) }
    val displayed = choice.selection
    val first = displayed.first
    readerColumn(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
        if (first != null) {
            val gap = choice.gap()
            val submit = if (gap == null) answers.row else answers.gap
            val target = gap?.let { Target.Time(it.first, it.second) } ?: LogRowTarget(file, first)
            selectionBar(target, rows[first.dec()], gap, submit) { choice.selection === displayed }
        }
        registerViewport(face.headers.size) { still -> registerList(page, face.headers, choice, still) }
    }
}

/** A finger on the drawing goes to the row under it, and the row says it in words. */
@Composable
private fun registerList(
    page: RegisterPage,
    headers: ImmutableList<String>,
    choice: RegisterChoice,
    still: Modifier,
) {
    val list = rememberLazyListState(page.start)
    val scope = rememberCoroutineScope()
    val gapLabel = Studio.lexicon.text(LexKeys.FILES_GAP)
    val selected = choice.selection
    val hours = page.hours
    LazyColumn(state = list) {
        if (hours != null) {
            item {
                Box(still) {
                    recordScreen(hours, listOfNotNull(selected.first, selected.second)) { number ->
                        choice.place(number)
                        scope.launch { page.show(number, list) }
                    }
                }
            }
        }
        stickyHeader(RegisterPage.HEADINGS) { logLine(headers, Modifier.background(Studio.colors.surface2)) }
        itemsIndexed(page.rows) { index, row ->
            val number = index.inc()
            val chosen = number == selected.first || number == selected.second
            val label = gapLabel.takeIf { number < page.rows.size }
            registerRow(row, chosen, row.matched && selected.first == null, label) { choice.row(number, it) }
        }
    }
}

/** Column headings and rows pan together. What has no columns stands still in the window meanwhile. */
@Composable
private fun registerViewport(
    columns: Int,
    table: @Composable (still: Modifier) -> Unit,
) {
    if (columns <= BASE_COLUMNS) {
        table(Modifier)
        return
    }
    val mono = Studio.type.mono.fontSize
    val cell = with(LocalDensity.current) { mono.toDp() * MINIMUM_EM }
    // The entry column has two shares. Each share also accounts for a gutter or outside inset.
    val minimum = (cell + Studio.dimens.space12) * columns.inc()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val pan = rememberScrollState()
        val wide = minimum > maxWidth
        val strip = if (wide) Modifier.horizontalScroll(pan).width(minimum) else Modifier
        val still = if (wide) Modifier.offset { IntOffset(pan.value, NONE) }.width(maxWidth) else Modifier
        Column(strip) { table(still) }
    }
}

internal fun List<LogEntry>.withMatch(line: Int?): ImmutableList<LogEntry> {
    val entries = toPersistentList()
    val index = line?.dec()?.takeIf { it in indices } ?: return entries
    return entries.replacingAt(index, entries[index].copy(matched = true))
}

@Composable
private fun registerRow(
    row: LogEntry,
    chosen: Boolean,
    matched: Boolean,
    gapLabel: String?,
    choose: (Boolean) -> Unit,
) {
    val marker = if (matched) Modifier.border(Studio.dimens.space2, Studio.colors.accent) else Modifier
    withRowChoice(choose) { pick ->
        val press = { pick(false) }
        val style =
            marker
                .background(if (chosen) Studio.colors.surface3 else Studio.colors.surface0)
                .semantics {
                    selected = chosen
                    onClick(action = press)
                    if (gapLabel != null) {
                        customActions =
                            listOf(
                                CustomAccessibilityAction(gapLabel) { pick(true) },
                            )
                    }
                }.clickable { if (!press()) return@clickable }
        logLine(row.fields(), style)
    }
}

private fun logView(
    rows: ImmutableList<LogEntry>,
    initialRow: Int?,
): LogViewer<Int> {
    val hours = rows.map { it.time }
    val minutes = hours.zip(Ledgers.nights(hours)) { hour, night -> hour.minuteOfDay + night * DAY }
    return LogViewer(minutes).apply {
        initialRow?.let {
            select(it)
            select(it.inc())
        }
    }
}

@Composable
private fun selectionBar(
    target: Target,
    entry: LogEntry,
    gap: Pair<StoryClock, StoryClock>?,
    submit: ((Target) -> Unit)?,
    current: () -> Boolean,
) {
    val value =
        gap?.let {
            Studio.lexicon.text(LexKeys.CLOCK_RANGE, "start" to it.first.format(), "end" to it.second.format())
        } ?: entry.time.format()
    Row(Modifier.fillMaxWidth().background(Studio.colors.surface2).padding(Studio.dimens.space12)) {
        Text(value, Modifier.weight(FILL), Studio.type.mono)
        val attach = if (gap == null) LocalArgumentLinks.current?.offer(target) else null
        evidenceButton(attach, rememberAnswer(target, submit), if (gap == null) entry.text else value, current)
    }
}

@Composable
private fun logLine(
    cells: ImmutableList<String>,
    modifier: Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(Studio.dimens.space12),
            horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space12),
        ) {
            cells.forEachIndexed { index, value ->
                Text(value, Modifier.weight(if (index == MAIN) DESCRIPTION else FILL), Studio.type.mono)
            }
        }
        Spacer(Modifier.fillMaxWidth().height(Studio.dimens.space2).background(Studio.colors.outline))
    }
}

private const val DAY = 1_440
private const val NONE = 0
private const val MAIN = 1
private const val FILL = 1f
private const val DESCRIPTION = 2f
private const val BASE_COLUMNS = 2
private const val MINIMUM_EM = 5
