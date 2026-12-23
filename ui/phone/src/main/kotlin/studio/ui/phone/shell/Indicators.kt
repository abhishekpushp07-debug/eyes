package studio.ui.phone.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import studio.kernel.AssetId

/** Null condition means always visible. The only dynamic input is an evaluated Boolean. */
internal data class Indicator(
    val icon: AssetId,
    val label: String,
    val enabled: State<Boolean>? = null,
)

@Composable
internal fun indicators(
    items: List<Indicator>,
    draw: @Composable (AssetId) -> Unit,
) {
    items.forEach { item ->
        key(item.icon, item.label) {
            if (item.enabled?.value != false) {
                Box(Modifier.clearAndSetSemantics { contentDescription = item.label }) {
                    draw(item.icon)
                }
            }
        }
    }
}
