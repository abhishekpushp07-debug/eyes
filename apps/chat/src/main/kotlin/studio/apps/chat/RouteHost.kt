package studio.apps.chat

import studio.apps.chat.list.GroupMentions
import studio.engine.query.Selectors
import studio.engine.session.Intent
import studio.kernel.AppId
import studio.script.model.pack.TitlePack
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator

internal typealias ChatHost = PhoneHost<Selectors, TitlePack, Intent, ChatRoute, *, *>

/** Thread navigation belongs to the shell. Info and media are sheets scoped to the current route. */
internal class RouteHost(
    private val source: AppPluginHost,
    private val app: AppId,
    private val sheet: (ChatRoute?) -> Unit,
) : PhoneHost<Selectors, TitlePack, Intent, ChatRoute, SurfaceRequest, Any?>,
    PhoneNavigator<ChatRoute, SurfaceRequest> {
    val mentions by lazy(LazyThreadSafetyMode.NONE) { GroupMentions(source) }
    override val title get() = source.title
    override val lex get() = source.lex
    override val session get() = source.session
    override val services get() = source.services
    override val nav get() = this

    override fun intent(intent: Intent) = source.intent(intent)

    override fun cue(id: String) = source.cue(id)

    override fun open(
        app: AppId,
        route: ChatRoute,
    ) {
        val destination = destination(app, route) ?: return
        source.nav.open(destination.app, destination)
    }

    override fun push(route: ChatRoute) {
        when (route) {
            is ChatRoute.Thread, ChatRoute.List -> {
                val destination = destination(app, route) ?: return
                sheet(null)
                if (destination.app ==
                    app
                ) {
                    source.nav.push(destination)
                } else {
                    source.nav.open(destination.app, destination)
                }
            }

            is ChatRoute.Info, is ChatRoute.Media -> {
                sheet(route)
            }
        }
    }

    override fun back() = source.nav.back()

    override fun home() = source.nav.home()

    override fun showSurface(request: SurfaceRequest) = source.nav.showSurface(request)

    private fun destination(
        host: AppId,
        route: ChatRoute,
    ): AppRoute? {
        if (route !is ChatRoute.Thread) return AppRoute(host, route.threadOrNull())
        val thread = title.cast.threads.singleOrNull { it.id == route.threadId } ?: return null
        val view =
            source
                .chatPlayback()
                ?.session
                ?.state
                ?.value
                ?.view
        return thread.chatLinks(view).route(thread.id, route.at)?.asRoute()
    }
}
