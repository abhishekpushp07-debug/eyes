package studio.surfaces

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import studio.ui.kit.Studio
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.StudioLazyColumn
import studio.ui.kit.components.Text

/** Any-year result slot. Native heading semantics supply speech once, without a focus announcement. */
@Composable
internal fun NotebookDayResults(days: NotebookDays<*>, live: () -> Boolean = { true }) {
    val panel = days.panel
    DisposableEffect(panel) { onDispose { days.withdraw(panel) } }
    // Only positions within this publication are stable. Distinct fields may have identical labels and text.
    key(panel) {
        StudioLazyColumn(
            panel.size,
            key = { it.toString() },
            contentType = { if (panel[it] is NotebookPanel.Heading) "year" else "field" },
        ) { index ->
            when (val item = if (live()) panel[index] else null) {
                is NotebookPanel.Heading -> Text(
                    item.text,
                    Modifier.padding(Studio.dimens.space12).semantics { heading() },
                    Studio.type.label,
                )
                is NotebookPanel.Result -> Column(
                    Modifier.padding(Studio.dimens.space12).semantics { isTraversalGroup = true },
                ) {
                    Text(item.row.label, style = Studio.type.label)
                    item.row.value?.let { Text(it, style = Studio.type.body) }
                    for (action in item.row.actions) {
                        QuietButton(action.label, { if (live() && !action.perform()) days.withdraw(panel) })
                    }
                }
                null -> Unit
            }
        }
    }
}
