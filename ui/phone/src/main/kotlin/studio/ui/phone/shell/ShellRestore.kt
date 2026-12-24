package studio.ui.phone.shell

import kotlinx.collections.immutable.toPersistentList
import studio.kernel.AppId

/** Snapshot only the navigation state. The session replays active surfaces and scenes separately. */
internal data class SavedPhone<R>(
    val locked: Boolean,
    val routes: List<PhoneRoute<R>>,
)

internal fun <R> PhoneUiState<R>.snapshot(): SavedPhone<R> = SavedPhone(locked, stack)

internal fun <R> SavedPhone<R>.restore(valid: (AppId, R) -> Boolean): PhoneUiState<R> {
    val home = PhoneUiState<R>(locked)
    if (routes.firstOrNull() != PhoneRoute.Home) return home
    var owner: AppId? = null
    for (entry in routes.drop(ROOT_COUNT)) {
        if (entry !is PhoneRoute.App) return home
        if (owner != null && entry.app != owner) return home
        if (!valid(entry.app, entry.route)) return home
        owner = entry.app
    }
    return home.copy(stack = routes.toPersistentList())
}

private const val ROOT_COUNT = 1
