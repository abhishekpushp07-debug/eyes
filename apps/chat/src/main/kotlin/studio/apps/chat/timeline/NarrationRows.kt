package studio.apps.chat.timeline

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList

private const val AIR_DP = 12

/** Only beats already released by the director enter the card. A tap requests progress, never reveals locally. */
@Immutable
internal data class NarrationProgress(
    val revealed: PersistentList<String>,
    val hasNextBeat: Boolean,
    val history: Boolean,
) {
    constructor(
        revealed: List<String>,
        hasNextBeat: Boolean,
        history: Boolean,
    ) : this(revealed.toPersistentList(), hasNextBeat, history)

    val canHurry: Boolean get() = !history && hasNextBeat
}

@Composable
internal fun narrationRow(
    row: NarrationProgress,
    continueLabel: String,
    hurry: () -> Unit,
    modifier: Modifier = Modifier,
    card: @Composable (PersistentList<String>, Boolean) -> Unit,
) {
    val tap =
        if (row.canHurry) {
            Modifier.clickable(onClickLabel = continueLabel, role = Role.Button, onClick = hurry)
        } else {
            Modifier
        }
    Box(modifier.fillMaxWidth().padding(vertical = AIR_DP.dp).then(tap), propagateMinConstraints = true) {
        card(row.revealed, row.canHurry)
    }
}

@Composable
internal fun actionRow(
    text: String,
    modifier: Modifier = Modifier,
    line: @Composable (String) -> Unit,
) {
    Box(modifier.fillMaxWidth().padding(vertical = AIR_DP.dp), propagateMinConstraints = true) {
        line(text)
    }
}
