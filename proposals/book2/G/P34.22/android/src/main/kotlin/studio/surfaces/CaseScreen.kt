package studio.surfaces

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics

/** Keep slot numbers in the spoken label even when two exhibits have the same name. */
@Composable
internal fun CaseBoardScreen(
    reader: ForensicsA11y,
    generation: Long,
    slot: (Int, String) -> String,
    modifier: Modifier = Modifier,
    read: () -> CaseA11y.Board,
) = MountedReading(reader, generation, modifier, read) { page ->
    BasicText(page.asker, Modifier.semantics { heading() })
    BasicText(page.demand)
    page.exhibits.forEach { card ->
        val label = card.slot?.let { slot(it, card.name) } ?: card.name
        ReadingEntry(label, actions = card.actions)
    }
    page.commit?.let { ReadingEntry(it.label, it, Role.Button) }
}

@Composable
internal fun HearingScreen(
    reader: ForensicsA11y,
    generation: Long,
    modifier: Modifier = Modifier,
    read: () -> CaseA11y.Hearing,
) = MountedReading(reader, generation, modifier, read) { opening ->
    var page by remember(opening) { mutableStateOf(opening) }
    val latest by rememberUpdatedState(read)
    val note = page.note
    DisposableEffect(note) {
        note.redraw = { page = latest() }
        onDispose { note.redraw = null }
    }
    page.switch?.let { ReadingEntry(it.label, it, Role.Button) }
    page.document?.let { group ->
        Column(Modifier.selectableGroup().semantics { isTraversalGroup = true }) {
            BasicText(group.heading, Modifier.semantics { heading() })
            group.radios.forEach { ReadingEntry(it.text, it.choose, Role.RadioButton, it.selected) }
        }
    }
    Column(Modifier.semantics { isTraversalGroup = true }) {
        BasicText(page.note.heading, Modifier.semantics { heading() })
        page.note.control?.let { ReadingEntry(it.label, it, Role.Button) }
        page.note.sentences.forEachIndexed { index, text ->
            ReadingEntry(text, marked = index in page.note.highlighted)
        }
    }
    page.answer?.let { ReadingEntry(it.label, it, Role.Button) }
}
