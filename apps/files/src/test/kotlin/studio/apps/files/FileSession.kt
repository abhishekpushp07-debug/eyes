package studio.apps.files

import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator
import kotlin.coroutines.ContinuationInterceptor

internal fun TitlePack.filesHost(session: TitleSession): SessionPhoneHost<AppRoute, SurfaceRequest, Unit> {
    val nav =
        object : PhoneNavigator<AppRoute, SurfaceRequest> {
            override fun open(
                app: AppId,
                route: AppRoute,
            ): Unit = error("Unexpected app switch")

            override fun push(route: AppRoute): Unit = error("Unexpected route")

            override fun back(): Unit = error("Unexpected back")

            override fun home(): Unit = error("Unexpected home")

            override fun showSurface(request: SurfaceRequest): Unit = error("Unexpected surface")
        }
    return SessionPhoneHost(session, this, nav, Unit) {}
}

internal fun TitlePack.playing(episode: EpisodePack): VirtualDirector<TitleSession, SessionState> =
    VirtualDirector(
        { scope, time ->
            val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
            TitleSession(scope, this, episode, time, dispatcher = dispatcher)
        },
        { it.state },
    ).also {
        it.director.intent(Intent.SetPace(Pace.INSTANT))
        it.director.intent(Intent.Unlock())
        it.advanceUntilIdle()
    }
