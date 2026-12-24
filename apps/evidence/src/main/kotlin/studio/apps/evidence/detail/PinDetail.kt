package studio.apps.evidence.detail

import androidx.compose.runtime.Immutable
import studio.apps.evidence.board.HeldPin
import studio.apps.evidence.board.PinSource
import java.util.Collections

@Immutable
internal class PinDetail(
    val pin: HeldPin,
    val savedAt: String,
    shownTo: List<String>,
    val modelKey: String?,
) {
    val shownTo: List<String> = Collections.unmodifiableList(shownTo.toList())
    val removable: Boolean get() = pin.player

    fun showSource(navigate: (PinSource) -> Unit) = navigate(pin.source)

    fun remove(drop: (String) -> Unit) {
        if (removable) drop(pin.key)
    }
}
