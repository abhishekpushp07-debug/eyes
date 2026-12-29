package studio.surfaces.leak

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import studio.kernel.ContactId
import studio.script.model.Contact
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.Avatar

/**
 * Everybody he knows, as the title lists them. The strip stays where it lies above, and nobody here wears a mark: not
 * those he told, not those who fit, not the one he has tried before. A face alone is no answer yet; the button is.
 */
@Composable
internal fun leakPeople(
    faces: ImmutableList<Contact>,
    limit: Dp,
    name: (ContactId) -> Unit,
) {
    val colors = Studio.colors
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth().background(colors.surface1).padding(GAP_DP.dp)) {
        BoxWithConstraints(Modifier.heightIn(max = limit).verticalScroll(rememberScrollState())) {
            val columns = (maxWidth / CELL_DP.dp).toInt().coerceIn(FEWEST, MOST)
            Column {
                for (row in faces.chunked(columns)) {
                    Row {
                        for (person in row) {
                            face(person, person.id.value == chosen, Modifier.weight(FILL)) { chosen = person.id.value }
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(FILL)) }
                    }
                }
            }
        }
        val person = faces.find { it.id.value == chosen }
        confirm(person, name)
    }
}

@Composable
private fun confirm(
    person: Contact?,
    name: (ContactId) -> Unit,
) {
    val colors = Studio.colors
    val ink = if (person == null) colors.onSurfaceMedium else colors.onAccent
    BasicText(
        Studio.lexicon.text(LexKeys.DECISION_CONFIRM),
        Modifier
            .fillMaxWidth()
            .padding(top = GAP_DP.dp)
            .clip(Studio.shapes.bubble)
            .background(if (person == null) colors.surface3 else colors.accent)
            .clickable(enabled = person != null, role = Role.Button) { person?.let { name(it.id) } }
            .heightIn(min = TOUCH_DP.dp)
            .padding(BUTTON_DP.dp),
        Studio.type.label.copy(color = ink, textAlign = TextAlign.Center),
    )
}

@Composable
private fun face(
    person: Contact,
    chosen: Boolean,
    modifier: Modifier,
    choose: () -> Unit,
) {
    val colors = Studio.colors
    Column(
        modifier
            .clip(Studio.shapes.card)
            .clickable(role = Role.RadioButton, onClick = choose)
            .semantics(mergeDescendants = true) { selected = chosen }
            .padding(GAP_DP.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val ring = if (chosen) colors.accent else Color.Transparent
        // The name stands under it and is said once.
        Box(Modifier.clearAndSetSemantics {}) {
            Avatar(person, FACE_DP.dp, Modifier.border(RING_DP.dp, ring, CircleShape).padding(RIM_DP.dp))
        }
        BasicText(
            person.name,
            style = Studio.type.label.copy(color = colors.onSurfaceHigh, textAlign = TextAlign.Center),
            maxLines = NAME_LINES,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private const val FILL = 1f
private const val CELL_DP = 88
private const val FEWEST = 3
private const val MOST = 6
private const val FACE_DP = 56
private const val RING_DP = 2
private const val GAP_DP = 8
private const val RIM_DP = 4
private const val TOUCH_DP = 48
private const val BUTTON_DP = 14
private const val NAME_LINES = 2
