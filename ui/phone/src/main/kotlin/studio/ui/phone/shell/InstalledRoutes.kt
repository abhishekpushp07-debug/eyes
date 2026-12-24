package studio.ui.phone.shell

import kotlinx.collections.immutable.persistentListOf
import studio.engine.session.Intent
import studio.engine.session.ViewState
import studio.engine.world.Ctx
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import studio.ui.phone.plugin.AppRoute

private const val APP = "app/"
private const val DIRECT = "direct/"
private const val DIRECT_DEPTH = 2
private const val HOME = "home"

/** Only routes registered for this title can be restored or opened by a notice. */
internal class InstalledRoutes(
    private val installed: Set<AppId>,
    private val hosts: Map<ThreadId, AppId>,
) {
    fun destination(context: Ctx): PhoneRoute.App<AppRoute>? {
        val target =
            when (context) {
                is OpContext.InApp -> AppRoute(context.id)
                is OpContext.InThread -> AppRoute(hosts[context.id] ?: return null, context.id)
                else -> return null
            }
        return PhoneRoute.App(target.app, target).takeIf { target.app in installed }
    }

    fun restore(
        view: ViewState,
        locked: Boolean,
        pendingSend: Ctx? = null,
    ): PhoneUiState<AppRoute> {
        val home = PhoneUiState<AppRoute>(locked)
        // A failed automatic send can precede the first saved route. Keep the draft in focus on retry.
        if (!locked && view.route == HOME && pendingSend is OpContext.InThread) {
            val open = destination(pendingSend) ?: return home
            return home.copy(stack = persistentListOf(PhoneRoute.Home, open))
        }
        val direct = view.route.startsWith(DIRECT)
        if (!direct && !view.route.startsWith(APP)) return home
        val id = AppId(view.route.substringAfter('/'))
        if (id !in installed) return home
        val thread = view.openThread
        if (thread != null && hosts[thread] != id) return home
        val root = PhoneRoute.App(id, AppRoute(id))
        val child = PhoneRoute.App(id, AppRoute(id, thread))
        val stack =
            when {
                thread == null -> persistentListOf(PhoneRoute.Home, root)
                direct -> persistentListOf(PhoneRoute.Home, child)
                else -> persistentListOf(PhoneRoute.Home, root, child)
            }
        return home.copy(stack = stack)
    }
}

/** Preserve back-to-home for a deep link, and back-to-list for an ordinary drill-down. */
internal fun SavedPhone<AppRoute>.route(playback: Long): Intent.Route {
    val top = routes.lastOrNull() as? PhoneRoute.App ?: return Intent.Route(HOME, null, playback)
    val thread = top.route.thread
    val prefix = if (thread != null && routes.size == DIRECT_DEPTH) DIRECT else APP
    return Intent.Route(prefix + top.app.value, thread, playback)
}
