package studio.ui.phone.shell

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import studio.kernel.AppId
import studio.kernel.PlaceId

/** R is the plugin route. The shell stores it without interpreting its arguments. */
internal sealed interface PhoneRoute<out R> {
    data object Home : PhoneRoute<Nothing>

    data class App<R>(
        val app: AppId,
        val route: R,
    ) : PhoneRoute<R>
}

internal data class Overlay(
    val key: String,
    val required: Boolean,
    val coversContext: Boolean,
    val pinned: Boolean = false,
)

internal data class PhoneUiState<R>(
    val locked: Boolean = true,
    val stack: PersistentList<PhoneRoute<R>> = persistentListOf(PhoneRoute.Home),
    val overlay: Overlay? = null,
    val scene: PlaceId? = null,
) {
    val current: PhoneRoute<R> get() = stack.lastOrNull() ?: PhoneRoute.Home
    val modal: Overlay? get() = overlay?.takeUnless { it.pinned }
}

internal sealed interface PhoneAction<out R> {
    data object Lock : PhoneAction<Nothing>

    data object Unlock : PhoneAction<Nothing>

    data object Home : PhoneAction<Nothing>

    data object Back : PhoneAction<Nothing>

    data class OpenApp<R>(
        val app: AppId,
        val route: R,
    ) : PhoneAction<R>

    data class Push<R>(
        val route: R,
    ) : PhoneAction<R>

    data class ShowOverlay(
        val overlay: Overlay,
    ) : PhoneAction<Nothing>

    data class HideOverlay(
        val key: String,
    ) : PhoneAction<Nothing>

    data class EnterScene(
        val place: PlaceId,
    ) : PhoneAction<Nothing>

    data object LeaveScene : PhoneAction<Nothing>
}

internal enum class BackTarget { DismissOverlay, Pulse, Pop, LeaveTitle, Blocked }
