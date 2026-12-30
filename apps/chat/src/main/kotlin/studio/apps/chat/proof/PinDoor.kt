package studio.apps.chat.proof

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import studio.kernel.PinId
import studio.ui.phone.plugin.SurfaceRequest

/** What lies behind the card of a pin in the chat. For most cards that is nothing, and they stay the pictures they are. */
@Stable
public fun interface PinDoor {
    /** Draws [card] once. [show] brings an open question back that he has laid aside. */
    @Composable
    public fun Around(
        pin: PinId,
        show: (SurfaceRequest) -> Unit,
        card: @Composable () -> Unit,
    )
}

public val LocalPinDoor: ProvidableCompositionLocal<PinDoor> =
    staticCompositionLocalOf { PinDoor { _, _, card -> card() } }
