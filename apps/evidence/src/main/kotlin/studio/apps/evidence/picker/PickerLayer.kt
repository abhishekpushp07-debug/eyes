package studio.apps.evidence.picker

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.isActive
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.PreparedSheetHost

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
    BoxWithConstraints {
        val active = rememberUpdatedState(owner.takeIf { open })
        val height = maxHeight
        val label = Studio.lexicon.text(LexKeys.EVIDENCE_PICKER_TITLE)
        val sheet =
            remember(owner, label, height, quote) {
                owner?.let { picker ->
                    BottomSheet(label) {
                        quote()
                        key(picker) { picker.Body(height) { scope.isActive && active.value === picker } }
                    }
                }
            }
        PreparedSheetHost(sheet, open, dismiss, onOpened = onOpened, content = content)
    }
}
