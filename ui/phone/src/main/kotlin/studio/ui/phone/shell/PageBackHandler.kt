package studio.ui.phone.shell

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import studio.ui.phone.call.LocalCallPlace

/** Let a nested page consume back before the phone leaves its app. */
@Composable
public fun PageBackHandler(close: () -> Unit) {
    PageBackHandler(enabled = true, close)
}

/** The same for a page that may stand aside for a while. */
@Composable
public fun PageBackHandler(
    enabled: Boolean,
    close: () -> Unit,
) {
    BackHandler(enabled && !underACall(), close)
}

/**
 * Back belongs to the call while it lies over the phone. Who came last is asked first, and on a phone that starts anew in a
 * call the pages under it come after it.
 */
@Composable
internal fun underACall(): Boolean = LocalCallPlace.current?.open == true
