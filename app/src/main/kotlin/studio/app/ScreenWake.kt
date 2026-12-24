package studio.app

import android.view.Window
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import studio.platform.SystemHooks

/** A stopped window has no state collector or pending timer. Opening the library releases the flag immediately. */
internal class ScreenWake(
    private val root: RootHost,
    window: Window,
) {
    private val hooks = SystemHooks(window, root.scope)
    private var observer: Job? = null

    fun start() {
        observer?.cancel()
        observer =
            root.scope.launch {
                root.state.collectLatest { route ->
                    val session = (route as? RootState.InTitle)?.session
                    if (session == null) {
                        hooks.update(true, null)
                    } else {
                        session.state.collect { hooks.update(true, it.director.mode) }
                    }
                }
            }
    }

    fun stop() {
        observer?.cancel()
        observer = null
        hooks.close()
    }
}
