package studio.ui.phone.shell

import androidx.compose.runtime.Immutable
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

/** Session-local identity. A retry can reuse both the request key and the displayed content. */
internal class OverlayOwner

@Immutable
internal data class Overlay(
    val key: String,
    val required: Boolean,
    val coversContext: Boolean,
    val pinned: Boolean = false,
    val owner: OverlayOwner? = null,
)

internal data class PhoneUiState<R>(
    val locked: Boolean = true,
    val stack: PersistentList<PhoneRoute<R>> = persistentListOf(PhoneRoute.Home),
    val overlay: Overlay? = null,
    val scene: PlaceId? = null,
    /** He has left the room of a scene to look for something in his phone. */
    val away: Boolean = false,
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
        /** Another app that opens over this one. Null: a page of the same app. */
        val app: AppId? = null,
    ) : PhoneAction<R> {
        fun over(top: PhoneRoute.App<R>) = PhoneRoute.App(app ?: top.app, route)
    }

    data class ShowOverlay(
        val overlay: Overlay,
    ) : PhoneAction<Nothing>

    data class HideOverlay(
        val key: String,
        val owner: OverlayOwner? = null,
    ) : PhoneAction<Nothing> {
        fun matches(overlay: Overlay?): Boolean = overlay?.key == key && overlay.owner === owner
    }

    data class EnterScene(
        val place: PlaceId,
    ) : PhoneAction<Nothing>

    data object LeaveScene : PhoneAction<Nothing>

    data class StepOut(
        val away: Boolean,
    ) : PhoneAction<Nothing>
}

internal enum class BackTarget { DismissOverlay, Pulse, Pop, LeaveTitle, Blocked }
