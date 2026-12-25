package studio.ui.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.world.Ctx
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.shell.PhoneRoute
import studio.ui.phone.shell.PhoneSession
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.SessionNavigation
import studio.ui.phone.shell.ShellController
import studio.ui.phone.shell.ShellNavigator
import studio.ui.phone.shell.bindNavigation
import studio.ui.phone.shell.homePill

/** Mount once after playback starts. No direct focus intents or direct unlocking. */
internal class OpeningRoutes(
    private val session: TitleSession,
    title: TitlePack,
) : AutoCloseable {
    private val apps = title.cast.threads.associate { it.id to it.host }
    private val controller = ShellController(PhoneUiState<Ctx>(), {}, {}, {})
    private val navigator = ShellNavigator<Ctx, String>(controller::dispatch, { controller.back() }, {})
    private val host = SessionPhoneHost(session, title, navigator, Unit) {}
    private val navigation =
        SessionNavigation(controller, session) { context ->
            when (context) {
                is OpContext.InThread -> PhoneRoute.App(apps.getValue(context.id), context)
                is OpContext.InApp -> PhoneRoute.App(context.id, context)
                OpContext.InScene -> null
            }
        }

    init {
        check(session.state.value.status == SessionStatus.PLAYING)
        check(host.attachedTo(session))
    }

    @Composable
    fun content() {
        bindNavigation(PhoneSession(session), controller, navigation, { _, ctx -> (ctx as? OpContext.InThread)?.id }, {
            SETTLED
        })
        val current = controller.state
        if (!current.locked && current.scene == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                homePill("opening-home", Color.Black, home = host.nav::home)
            }
        }
    }

    fun open(context: Ctx) = navigation.open(context)

    fun home() = navigation.home()

    fun intent(intent: Intent) = host.intent(intent)

    fun visible(): Ctx? {
        val current = controller.state
        if (current.locked || current.modal?.coversContext == true) return null
        if (current.scene != null) return OpContext.InScene
        return (current.current as? PhoneRoute.App)?.route
    }

    override fun close() = host.close()
}

private const val SETTLED = 1f
