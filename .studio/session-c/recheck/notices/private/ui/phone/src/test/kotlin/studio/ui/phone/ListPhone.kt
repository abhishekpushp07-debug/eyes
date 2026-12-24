package studio.ui.phone

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import kotlinx.coroutines.CoroutineScope
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.kernel.WallClock
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.SessionNotices
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.PhoneRoute
import studio.ui.phone.shell.SessionNavigation
import studio.ui.phone.shell.ShadeContent
import studio.ui.phone.shell.ShellController
import studio.ui.phone.shell.ShellNavigator
import studio.ui.phone.shell.bindNavigation
import studio.ui.phone.shell.shadePanel

/** Only the actual shell handles the back stack, and only bindNavigation publishes focus. */
public class ListPhone<R : Any>(
    private val owner: TitleSession,
    title: TitlePack,
    clock: WallClock,
    scope: CoroutineScope,
) : AutoCloseable {
    private val controller = ShellController(PhoneUiState<R>(), {}, {}, {})
    private val nav = ShellNavigator<R, String>(controller::dispatch, { controller.back() }, {})
    public val host = SessionPhoneHost(owner, title, nav, Unit) {}
    private val notices = SessionNotices(owner, title, clock, scope)
    private val navigation = SessionNavigation(controller, owner) { null }
    public val current: R? get() = (controller.state.current as? PhoneRoute.App)?.route
    public val activeApp: AppId? get() = (controller.state.current as? PhoneRoute.App)?.app
    public fun unread(thread: ThreadId): Int = notices.state.value.center.badges.threads[thread] ?: 0

    @Composable
    public fun bind(resolve: (R) -> ThreadId?) {
        bindNavigation(owner, controller, navigation, { _, route -> resolve(route) }, { 1f })
    }

    @Composable
    public fun shade(open: (ThreadId) -> Unit) {
        val frame by notices.state.collectAsState()
        val shade = ShadeContent("Date", "Empty", frame.shade, Color.White, TextStyle.Default)
        shadePanel(shade, { 1f }, { it.seq }, { row ->
            notices.tap(frame.playback, row.context) { ctx ->
                open((ctx as OpContext.InThread).id)
            }
        }) { row ->
            val destination = (row.context as NoticeTarget.Open).context as OpContext.InThread
            BasicText("open-" + destination.id.value)
        }
    }

    override fun close() = host.close()
}
