package studio.apps.evidence.picker

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import kotlinx.coroutines.isActive
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.BottomSheet
import studio.ui.phone.shell.PhonePreparedSheetHost

/** The host supplies only the current authorized interaction. Clear it on revoke, submit or playback change. */
@Composable
internal fun PickerLayer(
    owner: Picker?,
    open: Boolean,
    dismiss: () -> Unit,
    onOpened: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    owner.layerWithQuote(open, dismiss, {}, onOpened, content)
}

@Composable
internal fun Picker?.layerWithQuote(
    open: Boolean,
    dismiss: () -> Unit,
    quote: @Composable () -> Unit,
    onOpened: (() -> Unit)?,
    content: @Composable () -> Unit,
) {
    val owner = this
    val scope = rememberCoroutineScope()
    val viewport = remember { PickerViewport() }
    val active = rememberUpdatedState(owner.takeIf { open })
    val label = Studio.lexicon.text(LexKeys.EVIDENCE_PICKER_TITLE)
    val sheet =
        remember(owner, label, quote) {
            owner?.let { picker ->
                BottomSheet(label) {
                    quote()
                    key(picker) { picker.Body(viewport.grid) { scope.isActive && active.value === picker } }
                }
            }
        }
    Box(viewport.host) {
        PhonePreparedSheetHost(sheet, open, dismiss, onOpened = onOpened, content = content)
    }
}

/** Only the grid needs the host height. Pass it through measurement, keeping the sheet out of subcomposition. */
private class PickerViewport {
    private val height = mutableIntStateOf(Constraints.Infinity)

    val host =
        Modifier.layout { measurable, constraints ->
            height.intValue = constraints.maxHeight
            val child = measurable.measure(constraints)
            layout(child.width, child.height) { child.place(ORIGIN, ORIGIN) }
        }

    // The sheet scrolls vertically, so the grid's own incoming height is unbounded.
    val grid =
        Modifier.layout { measurable, constraints ->
            val available = height.intValue
            val limit =
                if (available == Constraints.Infinity) available else (available.toDp() * GRID_FRACTION).roundToPx()
            val child = measurable.measure(constraints.copy(maxHeight = constraints.constrainHeight(limit)))
            layout(child.width, child.height) { child.place(ORIGIN, ORIGIN) }
        }
}

private const val GRID_FRACTION = 0.5f
private const val ORIGIN = 0
