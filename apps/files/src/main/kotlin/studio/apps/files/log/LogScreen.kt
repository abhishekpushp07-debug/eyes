package studio.apps.files.log

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import studio.kernel.AssetId
import studio.kernel.StoryClock
import studio.script.model.LexKeys
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text

internal data class LogEntry(
    val time: StoryClock,
    val text: String,
    val columns: ImmutableList<String> = persistentListOf(),
)

@Composable
internal fun logScreen(
    file: AssetId,
    rows: ImmutableList<LogEntry>,
    headers: ImmutableList<String>,
    initialRow: Int? = null,
    submit: ((Target) -> Unit)? = null,
) {
    val viewer = remember(file, rows, initialRow) { logView(rows, initialRow) }
    val gapLabel = Studio.lexicon.text(LexKeys.FILES_GAP)
    var selection by remember(viewer) { mutableStateOf(viewer.first to viewer.second) }
    val first = selection.first
    Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
        if (first != null) viewer.selectionBar(file, first, rows[first.dec()], submit)
        LazyColumn {
            stickyHeader { logLine(headers, Modifier.background(Studio.colors.surface2)) }
            itemsIndexed(rows) { index, row ->
                val number = index.inc()
                val chosen = number == first || number == selection.second
                val style =
                    Modifier
                        .background(if (chosen) Studio.colors.surface3 else Studio.colors.surface0)
                        .clickable {
                            viewer.select(number)
                            selection = viewer.first to viewer.second
                        }.semantics {
                            selected = chosen
                            if (number < rows.size) {
                                customActions =
                                    listOf(
                                        CustomAccessibilityAction(gapLabel) {
                                            viewer.select(NONE)
                                            viewer.select(number)
                                            viewer.select(number.inc())
                                            selection = viewer.first to viewer.second
                                            true
                                        },
                                    )
                            }
                        }
                logLine(listOf(row.time.format(), row.text) + row.columns, style)
            }
        }
    }
}

private fun logView(
    rows: ImmutableList<LogEntry>,
    initialRow: Int?,
): LogViewer<Int> =
    LogViewer(rows.map { it.time.minuteOfDay }).apply {
        initialRow?.let {
            select(it)
            select(it.inc())
        }
    }

@Composable
private fun LogViewer<Int>.selectionBar(
    file: AssetId,
    row: Int,
    entry: LogEntry,
    submit: ((Target) -> Unit)?,
) {
    val gap = gap()?.let { StoryClock(it.first) to StoryClock(it.second) }
    val target = gap?.let { Target.Time(it.first, it.second) } ?: LogRowTarget(file, row)
    val value =
        gap?.let {
            Studio.lexicon.text(LexKeys.CLOCK_RANGE, "start" to it.first.format(), "end" to it.second.format())
        } ?: entry.time.format()
    Row(Modifier.fillMaxWidth().background(Studio.colors.surface2).padding(Studio.dimens.space12)) {
        Text(value, Modifier.weight(FILL), Studio.type.mono)
        if (submit != null) QuietButton(Studio.lexicon.text(LexKeys.EVIDENCE_USE), { submit(target) })
    }
}

@Composable
private fun logLine(
    cells: List<String>,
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

private const val NONE = 0
private const val MAIN = 1
private const val FILL = 1f
private const val DESCRIPTION = 2f
