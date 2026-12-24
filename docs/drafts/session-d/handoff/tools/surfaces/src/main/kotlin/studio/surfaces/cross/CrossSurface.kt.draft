package studio.surfaces.cross

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private const val BUTTON_DP = 48
private const val INSET_DP = 8
private const val FLEX = 1f

internal data class BoardClaims<C>(
    val options: List<C>,
    val selected: C?,
    val label: (Int, C) -> String,
    val choose: (C) -> Unit,
)

internal data class BoardCommit(
    val label: String,
    val enabled: Boolean,
    val commit: () -> Unit,
)

/** Claims scroll independently so that evidence and the commit action stay reachable. */
@Composable
internal fun <C> crossSurface(
    claims: BoardClaims<C>,
    action: BoardCommit,
    style: TextStyle,
    evidence: @Composable () -> Unit,
) {
    Column {
        if (claims.options.isNotEmpty()) {
            LazyColumn(modifier = Modifier.weight(FLEX, fill = false).selectableGroup()) {
                itemsIndexed(claims.options) { index, claim ->
                    val selected = claim == claims.selected
                    BasicText(
                        text = claims.label(index.inc(), claim),
                        style = if (selected) style.copy(fontWeight = FontWeight.Bold) else style,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .sizeIn(minHeight = BUTTON_DP.dp)
                                .selectable(selected, role = Role.RadioButton) { claims.choose(claim) }
                                .padding(INSET_DP.dp),
                    )
                }
            }
        }
        evidence()
        BasicText(
            text = action.label,
            style = style,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = BUTTON_DP.dp)
                    .clickable(enabled = action.enabled, role = Role.Button, onClick = action.commit)
                    .padding(INSET_DP.dp),
        )
    }
}
