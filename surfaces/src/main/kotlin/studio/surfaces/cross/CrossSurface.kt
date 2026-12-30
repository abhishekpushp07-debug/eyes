package studio.surfaces.cross

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.PersistentList
import studio.script.model.ir.ClaimId
import studio.surfaces.bench.goesOn
import studio.ui.kit.Studio

private const val BUTTON_DP = 48
private const val INSET_DP = 8
private const val FLEX = 1f

internal data class BoardClaims(
    val options: PersistentList<ClaimId>,
    val selected: ClaimId?,
    val label: (Int, ClaimId) -> String,
    val choose: (ClaimId) -> Unit,
)

internal data class BoardCommit(
    val label: String,
    val enabled: Boolean,
    val summary: String,
    val commit: () -> Unit,
)

/** Claims and evidence scroll each for itself, so that the commit action stays reachable however long they are. */
@Composable
internal fun crossSurface(
    claims: BoardClaims,
    action: BoardCommit,
    style: TextStyle,
    evidence: @Composable () -> Unit,
) {
    val colors = Studio.colors
    Column {
        if (claims.options.isNotEmpty()) {
            LazyColumn(modifier = Modifier.weight(FLEX, fill = false).selectableGroup()) {
                itemsIndexed(claims.options, key = { _, claim -> claim.value }) { index, claim ->
                    val selected = claim == claims.selected
                    BasicText(
                        text = claims.label(index.inc(), claim),
                        style = if (selected) style.copy(fontWeight = FontWeight.Bold) else style,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .sizeIn(minHeight = BUTTON_DP.dp)
                                .background(if (selected) colors.surface2 else colors.surface0)
                                .selectable(selected, role = Role.RadioButton) { claims.choose(claim) }
                                .padding(INSET_DP.dp),
                    )
                }
            }
        }
        val scroll = rememberScrollState()
        Box(Modifier.weight(FLEX, fill = false).goesOn(scroll).verticalScroll(scroll)) { evidence() }
        BasicText(
            text = action.label,
            style = style.copy(color = if (action.enabled) colors.onAccent else colors.onSurfaceMedium),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = BUTTON_DP.dp)
                    .background(if (action.enabled) colors.accent else colors.surface1)
                    .semantics { stateDescription = action.summary }
                    .clickable(enabled = action.enabled, role = Role.Button, onClick = action.commit)
                    .padding(INSET_DP.dp),
        )
    }
}
