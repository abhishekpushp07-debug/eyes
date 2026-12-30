package studio.ui.phone.shell

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.rememberNavigationEventDispatcherOwner

/** Let a nested page consume back before the phone leaves its app. */
@Composable
public fun PageBackHandler(close: () -> Unit) {
    BackHandler(onBack = close)
}

/** The same for a page that may stand aside for a while. */
@Composable
public fun PageBackHandler(
    enabled: Boolean,
    close: () -> Unit,
) {
    BackHandler(enabled, close)
}

/**
 * Back belongs to what lies in front. Who came last is asked first, and on a phone that starts anew in a call that would be
 * a page under it. So nothing in here is asked while it is [covered], neither a page nor a sheet.
 */
@Composable
internal fun BackStandsAside(
    covered: Boolean,
    page: @Composable () -> Unit,
) {
    val aside = rememberNavigationEventDispatcherOwner(!covered, LocalNavigationEventDispatcherOwner.current)
    CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides aside, page)
}
