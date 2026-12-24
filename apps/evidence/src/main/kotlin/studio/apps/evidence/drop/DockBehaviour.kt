package studio.apps.evidence.drop

import androidx.compose.runtime.Immutable

internal enum class PhoneLayer { Home, App, Lock, Scene }

internal enum class DockSide { Left, Right }

@Immutable
internal data class DockBehaviour(
    val side: DockSide,
    val tucked: Boolean,
    val count: Int,
) {
    companion object {
        fun visible(
            layer: PhoneLayer,
            side: DockSide,
            keyboard: Boolean,
            viewer: Boolean,
            count: Int,
        ): DockBehaviour? =
            when (layer) {
                PhoneLayer.Home, PhoneLayer.App -> DockBehaviour(side, keyboard || viewer, count)
                PhoneLayer.Lock, PhoneLayer.Scene -> null
            }
    }
}
