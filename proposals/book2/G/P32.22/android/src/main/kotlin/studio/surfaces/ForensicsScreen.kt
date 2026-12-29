package studio.surfaces

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import studio.surfaces.ForensicsA11y.Board
import studio.surfaces.ForensicsA11y.Instrument
import studio.surfaces.ForensicsA11y.Picture
import studio.surfaces.ForensicsA11y.Timeline
import studio.surfaces.ReadingSemantics.Action

/** Change generation on external replacement or return. Keep it stable across ordinary redraws. */
@Composable
internal fun ForensicsScreen(
    reader: ForensicsA11y,
    generation: Long,
    modifier: Modifier = Modifier,
    read: () -> Instrument,
) = MountedReading(reader, generation, modifier, read) { page ->
    when (page) {
        is Timeline -> page.statements.forEach {
            ReadingEntry("${it.source}\n${it.time}\n${it.text}", marked = it.selected, actions = it.actions)
        }
        is Board -> {
            page.groups.forEach { group ->
                Column(Modifier.selectableGroup()) {
                    BasicText(group.heading, Modifier.semantics { heading() })
                    group.radios.forEach { ReadingEntry(it.text, it.choose, Role.RadioButton, it.selected) }
                }
            }
            page.tieSelected?.let { ReadingEntry(it.label, it, Role.Button) }
            page.ties.forEach {
                ReadingEntry(it.summary, it.choose, marked = it.active, actions = listOfNotNull(it.untie))
            }
        }
        is Picture -> {
            BasicText(page.earlier)
            BasicText(page.later)
            page.places.forEach { ReadingEntry(it.label, it, Role.Button) }
        }
    }
    page.answer?.let { ReadingEntry(it.label, it, Role.Button) }
}

/** Commit one reading at a time. Disposal retires the page, never the question's writer. */
@Composable
internal fun <T : Any> MountedReading(
    reader: ForensicsA11y,
    generation: Long,
    modifier: Modifier,
    read: () -> T,
    content: @Composable (T) -> Unit,
) {
    var shown by remember(reader, generation) { mutableStateOf<T?>(null) }
    val latest by rememberUpdatedState(read)
    DisposableEffect(reader, generation) {
        val mount = reader.Mount({ latest() }) { shown = it }
        onDispose { mount.dismiss() }
    }
    val page = shown ?: return
    val scroll = remember(reader, generation) { ScrollState(0) }
    Column(modifier.verticalScroll(scroll)) {
        content(page)
    }
}

@Composable
internal fun ReadingEntry(
    label: String,
    choose: Action? = null,
    kind: Role? = null,
    marked: Boolean? = null,
    actions: List<Action> = emptyList(),
) {
    val touch = if (choose == null) Modifier else Modifier.clickable {
        if (!choose.perform()) return@clickable
    }
    val row = Modifier.fillMaxWidth().heightIn(min = 48.dp).clearAndSetSemantics {
        contentDescription = label
        if (kind != null) role = kind
        if (marked != null) selected = marked
        if (kind == Role.RadioButton && choose == null) disabled()
        if (choose != null) onClick(action = choose.perform)
        if (actions.isNotEmpty()) customActions = actions.map { CustomAccessibilityAction(it.label, it.perform) }
    }
    BasicText(label, row.then(touch).padding(8.dp))
}
