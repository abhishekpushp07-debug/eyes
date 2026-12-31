package studio.apps.casefile

import studio.engine.query.Selectors
import studio.engine.query.selectors
import studio.engine.session.Intent
import studio.kernel.AppId
import studio.kernel.Lexicon
import studio.script.model.pack.TitlePack
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator

/** The phone around the app. Nothing in the case file is an answer, and nothing but its way to a paper leads out of it. */
internal class StandingHost(
    season: PlayedSeason,
    override val lex: Lexicon,
) : PhoneHost<Selectors, TitlePack, Intent, AppRoute, SurfaceRequest, Unit>,
    PhoneNavigator<AppRoute, SurfaceRequest> {
    override val session = season.session.selectors
    override val title = season.title
    override val nav = this
    override val services = Unit
    val ways = mutableListOf<AppRoute>()

    override fun intent(intent: Intent): Unit = error("Nothing in here is an answer")

    override fun cue(id: String) = Unit

    override fun open(
        app: AppId,
        route: AppRoute,
    ): Unit = error("He stays")

    override fun push(route: AppRoute) {
        ways.add(route)
    }

    override fun back(): Unit = error("He stays")

    override fun home(): Unit = error("He stays")

    override fun showSurface(request: SurfaceRequest): Unit = error("He stays")
}
