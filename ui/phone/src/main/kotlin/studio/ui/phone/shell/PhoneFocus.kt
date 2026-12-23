package studio.ui.phone.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.world.Ctx
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext

/** Apps translate a route to a thread. Only the shell reports focus to the session. */
internal fun <R> phoneFocusReporter(
    thread: (AppId, R) -> ThreadId?,
    send: (Ctx?) -> Unit,
): FocusReporter<R, Ctx> =
    FocusReporter(
        route = { app, route -> thread(app, route)?.let { OpContext.InThread(it) } ?: OpContext.InApp(app) },
        scene = { OpContext.InScene },
        send = send,
    )

/** Install once above the predictive-back layers. An outgoing page must never take focus. */
@Composable
internal fun <R> reportPhoneFocus(
    reporter: FocusReporter<R, Ctx>,
    phone: () -> PhoneUiState<R>?,
    opening: () -> Float = { OPEN },
) {
    val owner = LocalLifecycleOwner.current
    val state by rememberUpdatedState(phone)
    val progress by rememberUpdatedState(opening)
    LaunchedEffect(owner, reporter) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            try {
                snapshotFlow { reporter.visibleContext(state(), progress()) }.collect(reporter::publish)
            } finally {
                reporter.publish(null)
            }
        }
    }
}

private const val OPEN = 1f

internal fun <R> TitleSession.phoneFocusReporter(thread: (AppId, R) -> ThreadId?): FocusReporter<R, Ctx> =
    phoneFocusReporter(thread) { intent(Intent.Focus(it)) }
