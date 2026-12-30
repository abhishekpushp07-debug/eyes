package studio.ui.phone.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.selectors
import studio.kernel.AssetId
import studio.script.model.StatusIndicator
import studio.script.model.ir.AssetRef
import studio.ui.kit.components.Icon
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.ImageServices
import studio.ui.phone.plugin.PhoneImage

/** Null condition means always visible. The only dynamic input is an evaluated Boolean. */
internal data class Indicator(
    val icon: AssetId,
    val label: String,
    val enabled: State<Boolean>? = null,
)

@Composable
internal fun indicators(
    items: ImmutableList<Indicator>,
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

private const val INDICATOR_DP = 16

@Composable
internal fun titleIndicators(
    installation: PhoneInstallation,
    source: () -> ImageServices?,
) {
    val images = source()
    val title = installation.title
    val owner = installation.owner
    val entries =
        title.manifest.phone.indicators.mapIndexed { index, item ->
            val choice = item.afterDialog
            val updates =
                remember(installation, item, index) {
                    choice?.let { owner.selectors.permissionIndicator(it) } ?: owner.indicator(index)
                }
            Indicator(item.icon, item.label, updates.collectAsState(item.condition == "always" && choice == null))
        }
    indicators(entries.toPersistentList()) { id ->
        val hash = title.assets[id.value]
        val symbol = INDICATOR_DP.dp
        val modifier = Modifier.size(symbol)
        if (id == StatusIndicator.microphone) {
            Icon(Icons.Mic, null, modifier)
        } else if (hash == null || images == null) {
            Icon(Icons.Pin, null, modifier)
        } else {
            val asset = remember(id, hash) { AssetRef(id.value, "image", false, hash = hash) }
            val px = with(LocalDensity.current) { symbol.roundToPx() }
            images.images.Image(PhoneImage(asset), IntSize(px, px), modifier, null)
        }
    }
}
