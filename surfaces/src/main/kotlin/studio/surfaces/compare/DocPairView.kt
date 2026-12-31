package studio.surfaces.compare

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.PersistentList
import studio.ui.kit.Studio

/** The caller supplies the files app's page renderer. The pair owns a single scale and scroll offset. */
@Composable
internal fun docPair(
    details: PersistentList<DetailRow>,
    detailsLabel: String,
    swapLabel: String,
    expanded: Boolean = false,
    drawPage: @Composable (right: Boolean) -> Unit,
) {
    val scroll = rememberScrollState()
    var open by remember(details) { mutableStateOf(expanded) }
    var swapped by remember(details) { mutableStateOf(false) }
    val body = Studio.type.bodySmall.copy(color = Studio.colors.onSurfaceHigh)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stacked = maxWidth < NARROW.dp
        Column(verticalArrangement = Arrangement.spacedBy(GAP.dp)) {
            if (stacked) {
                for (right in listOf(swapped, !swapped)) {
                    Box(Modifier.fillMaxWidth().weight(UNIT).verticalScroll(scroll)) { drawPage(right) }
                }
            } else {
                Row(
                    Modifier.weight(UNIT, fill = false).verticalScroll(scroll),
                    horizontalArrangement = Arrangement.spacedBy(GAP.dp),
                ) {
                    Box(Modifier.weight(UNIT)) { drawPage(false) }
                    Box(Modifier.weight(UNIT)) { drawPage(true) }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                BasicText(detailsLabel, control { open = !open }, body)
                if (stacked) BasicText(swapLabel, control { swapped = !swapped }, body)
            }
            // They lie under the pages and do not push them out. What finds no room, a finger brings.
            if (open) {
                Column(
                    Modifier
                        .heightIn(
                            max = this@BoxWithConstraints.maxHeight / SHARES,
                        ).verticalScroll(rememberScrollState()),
                    Arrangement.spacedBy(GAP.dp),
                ) {
                    for (line in details) detailRow(line, stacked && swapped, body)
                }
            }
        }
    }
}

@Composable
private fun detailRow(
    line: DetailRow,
    flip: Boolean,
    style: TextStyle,
) = Row(Modifier.fillMaxWidth()) {
    BasicText(line.field, Modifier.weight(UNIT), style)
    BasicText((if (flip) line.right else line.left).orEmpty(), Modifier.weight(UNIT), style)
    BasicText((if (flip) line.left else line.right).orEmpty(), Modifier.weight(UNIT), style)
}

@Composable
private fun control(tap: () -> Unit): Modifier =
    Modifier
        .heightIn(
            min = TOUCH.dp,
        ).background(Studio.colors.surface2)
        .clickable(role = Role.Button, onClick = tap)
        .padding(GAP.dp)

private const val NARROW = 480
private const val GAP = 8
private const val UNIT = 1f
private const val SHARES = 3
private const val TOUCH = 48
