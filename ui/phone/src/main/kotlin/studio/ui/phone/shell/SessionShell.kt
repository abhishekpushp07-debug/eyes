package studio.ui.phone.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.world.Ctx
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.script.model.pack.TitlePack
import studio.ui.phone.plugin.SessionPhoneHost

/** The graph provides title-owned slots and navigation hooks once for each playback. */
internal class PhoneMount<R, Request, Services>(
    val controller: ShellController<R>,
    val host: SessionPhoneHost<R, Request, Services>,
    val navigation: SessionNavigation<R>,
    val thread: (AppId, R) -> ThreadId?,
) : RememberObserver {
    override fun onRemembered() = Unit

    override fun onForgotten() = host.close()

    override fun onAbandoned() = host.close()
}

internal class PluginRoutes<R, Request>(
    val destination: (Ctx) -> PhoneRoute.App<R>?,
    val thread: (AppId, R) -> ThreadId?,
    val present: (Request) -> Unit,
    val notice: (Ctx) -> PhoneRoute.App<R>? = destination,
)

internal fun <R, Request, Services> ShellController<R>.mount(
    owner: TitleSession,
    title: TitlePack,
    routes: PluginRoutes<R, Request>,
    services: Services,
    cue: (String) -> Unit,
): PhoneMount<R, Request, Services> {
    thread = routes.thread
    val navigator = ShellNavigator<R, Request>(::dispatch, { back() }, routes.present)
    val host = SessionPhoneHost(owner, title, navigator, services, cue)
    val navigation = SessionNavigation(this, owner, routes.notice, routes.destination)
    return PhoneMount(this, host, navigation, routes.thread)
}

private fun SessionState.visibleRun(): Long? =
    playback.takeIf { status == SessionStatus.PLAYING || status == SessionStatus.EPISODE_ENDED }

/** A restart creates a fresh stack and disposes the old bindings even if all route IDs repeat. */
@Composable
internal fun <R, Request, Services> sessionShell(
    binding: PhoneSession,
    create: (SessionState) -> PhoneMount<R, Request, Services>,
    opening: () -> Float,
    slots: @Composable (PhoneMount<R, Request, Services>) -> ShellSlots<R>,
) {
    val owner = binding.owner
    // What lies on a page of an app is found under this too, also when the phone has ended the app since.
    key(Steady(owner)) {
        val changes = remember { owner.state.map { it.visibleRun() }.distinctUntilChanged() }
        val playback by changes.collectAsState(owner.state.value.visibleRun())
        val run = playback
        if (run != null) {
            key(run) {
                val mount =
                    remember {
                        owner.state.value
                            .takeIf { it.visibleRun() == run }
                            ?.let(create)
                    }
                if (mount != null) {
                    bindNavigation(binding, mount.controller, mount.navigation, mount.thread, opening)
                    questionFrame(binding) {
                        shellLayers(mount.controller::state, slots(mount), mount.controller::back)
                    }
                }
            }
        }
    }
}
